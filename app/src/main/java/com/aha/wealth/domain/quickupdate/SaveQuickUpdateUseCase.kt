package com.aha.wealth.domain.quickupdate

import com.aha.wealth.core.common.Clock
import com.aha.wealth.core.common.IdGenerator
import com.aha.wealth.domain.asset.AssetCategoryRepository
import com.aha.wealth.domain.asset.AssetRepository
import com.aha.wealth.domain.asset.AssetStatus
import com.aha.wealth.domain.asset.Valuation
import com.aha.wealth.domain.asset.ValuationMethod
import com.aha.wealth.domain.asset.ValuationSource
import com.aha.wealth.domain.asset.toValuation
import com.aha.wealth.domain.settings.AppSettingsRepository
import com.aha.wealth.domain.transaction.TransactionRepository
import kotlinx.coroutines.flow.first
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

/**
 * U9, U10, U12: checks the draft, writes one quick update and its valuations, and sums the totals. F-103 QP2: the
 * cash-flow questions are worked out from the state before the write.
 */
class SaveQuickUpdateUseCase @Inject constructor(
    private val assets: AssetRepository,
    private val quickUpdates: QuickUpdateRepository,
    private val categories: AssetCategoryRepository,
    private val transactions: TransactionRepository,
    private val settings: AppSettingsRepository,
    private val rowsOfS8: ObserveQuickUpdateRowsUseCase,
    private val idGenerator: IdGenerator,
    private val clock: Clock,
    private val zoneId: ZoneId,
) {
    suspend operator fun invoke(draft: QuickUpdateDraft): QuickUpdateResult {
        val now = clock.nowMillis()
        val today = Instant.ofEpochMilli(now).atZone(zoneId).toLocalDate()
        val rows = trackedRows()
        val worked = rows.map { it to draft.entryOf(it) }.filter { (_, entry) -> entry != RowEntry.Untouched }

        val errors =
            worked
                .mapNotNull { (row, entry) ->
                    (entry as? RowEntry.Edited)
                        ?.let { QuickUpdateRules.errors(row, it, draft.date, today) }
                        ?.takeIf { it.isNotEmpty() }
                        ?.let { row.asset.id to it }
                }.toMap()
        if (errors.isNotEmpty()) return QuickUpdateResult.Invalid(errors)
        if (worked.isEmpty()) return QuickUpdateResult.NothingToSave

        val quickUpdate =
            QuickUpdate(
                id = idGenerator.newId(),
                valuationDate = draft.date,
                savedAt = now,
                editedCount = worked.count { (_, entry) -> entry is RowEntry.Edited },
                unchangedCount = worked.count { (_, entry) -> entry == RowEntry.Unchanged },
            )
        val valuations =
            worked.map { (row, entry) ->
                valuationOf(row, entry, draft, now).copy(quickUpdateId = quickUpdate.id)
            }
        // V2: a row that is not locked has a valuation on the update date only when that one is its newest.
        val replacedIds = worked.map { (row, _) -> row.current }.filter { it.valuationDate == draft.date }.map { it.id }

        val totalBefore = rows.total()
        val swings = worked.mapNotNull { (row, entry) -> swingOf(row, entry) }
        val prompts = promptsOf(draft)
        quickUpdates.save(quickUpdate, valuations, replacedIds)
        return QuickUpdateResult.Saved(
            QuickUpdateSummary(
                date = draft.date,
                editedCount = quickUpdate.editedCount,
                unchangedCount = quickUpdate.unchangedCount,
                totalBefore = totalBefore,
                totalAfter = trackedRows().total(),
                swings = swings,
                prompts = prompts,
            ),
        )
    }

    /** T10: an edited total-value row of an invested group that U11 calls a big jump. */
    private suspend fun swingOf(
        row: QuickUpdateRow,
        entry: RowEntry,
    ): BigSwing? {
        if (entry !is RowEntry.Edited || row.asset.valuationMethod != ValuationMethod.TOTAL_VALUE) return null
        val change = QuickUpdateRules.change(row, entry)?.takeIf { it.isBigJump } ?: return null
        if (categories.get(row.asset.categoryId)?.countsAsInvestment == false) return null
        return BigSwing(
            assetId = row.asset.id,
            assetName = row.asset.name,
            before = row.current.value,
            after = row.current.value + change.amount,
            change = change.amount,
            // A big jump has a non-zero current value, so it always has a percent.
            percent = checkNotNull(change.percent),
        )
    }

    /** QP1 to QP5 for every row, in the order S8 shows them (QP13). */
    private suspend fun promptsOf(draft: QuickUpdateDraft): List<CashFlowPrompt> {
        val recorded = transactions.observeAll().first()
        val threshold = settings.observeCashFlowPromptPercent().first()
        return rowsOfS8().first().flatMap { it.rows }.mapNotNull { row ->
            val id = row.asset.id
            CashFlowPromptRules.promptFor(
                row = row,
                entry = draft.entryOf(row),
                date = draft.date,
                inPortfolio = categories.get(row.asset.categoryId)?.countsAsInvestment ?: true,
                transactions = recorded.filter { it.assetId == id || it.counterAssetId == id },
                thresholdPercent = threshold,
            )
        }
    }

    private suspend fun trackedRows(): List<QuickUpdateRow> =
        assets
            .observeAll()
            .first()
            .filter { it.asset.status == AssetStatus.TRACKED }
            .map { QuickUpdateRow(it.asset, it.current) }

    private fun List<QuickUpdateRow>.total(): BigDecimal = sumOf { it.current.value }

    /** U10: an edited row saves its numbers; an unchanged row copies the current quantity, price and value. */
    private fun valuationOf(
        row: QuickUpdateRow,
        entry: RowEntry,
        draft: QuickUpdateDraft,
        now: Long,
    ): Valuation =
        when (entry) {
            is RowEntry.Edited -> {
                QuickUpdateRules.input(row, entry, draft.date).toValuation(row.asset, idGenerator.newId(), now)
            }

            else -> {
                row.current.copy(
                    id = idGenerator.newId(),
                    valuationDate = draft.date,
                    source = ValuationSource.MANUAL,
                    createdAt = now,
                )
            }
        }
}
