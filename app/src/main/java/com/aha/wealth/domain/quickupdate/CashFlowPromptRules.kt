package com.aha.wealth.domain.quickupdate

import com.aha.wealth.domain.asset.AssetStatus
import com.aha.wealth.domain.asset.ValuationMethod
import com.aha.wealth.domain.asset.ValuationRules
import com.aha.wealth.domain.transaction.AssetTransaction
import com.aha.wealth.domain.transaction.TransactionStatus
import com.aha.wealth.domain.transaction.TransactionType
import java.math.BigDecimal
import java.time.LocalDate

/** QP1 to QP5 of F-103: whether an edited row is worth a question, and what is left to ask about. */
object CashFlowPromptRules {
    private val HUNDRED = BigDecimal(100)

    /**
     * The question for [row] after the quick update of [date], or null. [row] holds the valuation from before the
     * update (QP2); [transactions] are the asset's, as source or as the receiving end of a transfer; [inPortfolio]
     * is PS1 for the asset's group.
     */
    fun promptFor(
        row: QuickUpdateRow,
        entry: RowEntry,
        date: LocalDate,
        inPortfolio: Boolean,
        transactions: List<AssetTransaction>,
        thresholdPercent: BigDecimal,
    ): CashFlowPrompt? {
        if (entry !is RowEntry.Edited || !inPortfolio || row.asset.status != AssetStatus.TRACKED) return null
        val recorded = transactions.filter { isRecordedBetween(it, row, date) }
        return when (row.asset.valuationMethod) {
            ValuationMethod.TOTAL_VALUE -> valuePrompt(row, entry, recorded, thresholdPercent)
            ValuationMethod.QUANTITY_PRICE -> quantityPrompt(row, entry, recorded)
        }
    }

    /** QP4, QP5. */
    private fun valuePrompt(
        row: QuickUpdateRow,
        entry: RowEntry.Edited,
        recorded: List<AssetTransaction>,
        thresholdPercent: BigDecimal,
    ): ValuePrompt? {
        val after = QuickUpdateRules.newValue(row, entry) ?: return null
        val before = row.current
        val explainedBy = recorded.filter { valueEffect(it, row.asset.id).signum() != 0 }
        val explained = explainedBy.sumOf { valueEffect(it, row.asset.id) }
        val remaining = after - before.value - explained
        if (remaining.signum() == 0) return null
        val worthAsking =
            before.value.signum() == 0 || remaining.abs() * HUNDRED > thresholdPercent * before.value
        if (!worthAsking) return null
        return ValuePrompt(
            assetId = row.asset.id,
            assetName = row.asset.name,
            before = before,
            after = after,
            explained = explained,
            explainedBy = explainedBy,
            remaining = remaining,
            percent = ValuationRules.changePercent(after, before.value),
        )
    }

    /** QP4, QP5: a quantity × price row is asked whenever the quantity left over is not 0, with no threshold. */
    private fun quantityPrompt(
        row: QuickUpdateRow,
        entry: RowEntry.Edited,
        recorded: List<AssetTransaction>,
    ): QuantityPrompt? {
        val input = QuickUpdateRules.input(row, entry, row.current.valuationDate)
        if (ValuationRules.value(ValuationMethod.QUANTITY_PRICE, input) == null) return null
        val afterQuantity = ValuationRules.quantity(input)
        val before = row.current
        val explainedBy = recorded.filter { quantityEffect(it, row.asset.id).signum() != 0 }
        val explained = explainedBy.sumOf { quantityEffect(it, row.asset.id) }
        val remaining = afterQuantity - (before.quantity ?: BigDecimal.ZERO) - explained
        if (remaining.signum() == 0) return null
        return QuantityPrompt(
            assetId = row.asset.id,
            assetName = row.asset.name,
            unit = row.asset.unit,
            before = before,
            afterQuantity = afterQuantity,
            price = ValuationRules.unitPrice(input),
            explainedQuantity = explained,
            explainedBy = explainedBy,
            remainingQuantity = remaining,
        )
    }

    /** QP3: active, dated after the old valuation and no later than the update. */
    private fun isRecordedBetween(
        tx: AssetTransaction,
        row: QuickUpdateRow,
        date: LocalDate,
    ): Boolean =
        tx.status == TransactionStatus.ACTIVE &&
            tx.date.isAfter(row.current.valuationDate) &&
            !tx.date.isAfter(date)

    /** QP3, total value: deposits and transfers in add, withdrawals and transfers out take away; the rest is earnings. */
    private fun valueEffect(
        tx: AssetTransaction,
        assetId: String,
    ): BigDecimal {
        val isSource = tx.assetId == assetId
        return when (tx.type) {
            TransactionType.DEPOSIT -> {
                if (isSource) tx.amount else BigDecimal.ZERO
            }

            TransactionType.WITHDRAW -> {
                if (isSource) tx.amount.negate() else BigDecimal.ZERO
            }

            TransactionType.TRANSFER -> {
                when {
                    tx.counterAssetId == assetId -> tx.amount
                    isSource -> tx.amount.negate()
                    else -> BigDecimal.ZERO
                }
            }

            else -> {
                BigDecimal.ZERO
            }
        }
    }

    /** QP3, quantity × price: buys add and sells take away. */
    private fun quantityEffect(
        tx: AssetTransaction,
        assetId: String,
    ): BigDecimal {
        if (tx.assetId != assetId) return BigDecimal.ZERO
        val quantity = tx.quantity ?: return BigDecimal.ZERO
        return when (tx.type) {
            TransactionType.BUY -> quantity
            TransactionType.SELL -> quantity.negate()
            else -> BigDecimal.ZERO
        }
    }
}
