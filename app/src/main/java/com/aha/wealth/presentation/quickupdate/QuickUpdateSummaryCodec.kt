package com.aha.wealth.presentation.quickupdate

import androidx.lifecycle.SavedStateHandle
import com.aha.wealth.domain.asset.AssetUnit
import com.aha.wealth.domain.quickupdate.CashFlowPrompt
import com.aha.wealth.domain.quickupdate.QuantityPrompt
import com.aha.wealth.domain.quickupdate.QuickUpdateSummary
import com.aha.wealth.domain.quickupdate.ValuePrompt
import java.math.BigDecimal
import java.time.LocalDate

/**
 * QP13 of F-103: S-205's result, its questions included, in a [SavedStateHandle] as strings: the first line is the
 * summary, then one line per question, its valuation and transactions written by [PromptRecordCodec].
 */
internal object QuickUpdateSummaryCodec {
    const val KEY = "quickUpdate.summary"

    private const val FIELD = '\u001F'
    private const val VALUE = "V"

    fun save(
        handle: SavedStateHandle,
        summary: QuickUpdateSummary,
    ) {
        val head =
            with(
                summary,
            ) { PromptRecordCodec.join(FIELD, date.toEpochDay(), editedCount, unchangedCount, totalBefore, totalAfter) }
        handle[KEY] = arrayListOf(head) + summary.prompts.map(::encode)
    }

    fun restore(handle: SavedStateHandle): QuickUpdateSummary? {
        val lines = handle.get<ArrayList<String>>(KEY) ?: return null
        val head = lines.first().split(FIELD)
        return QuickUpdateSummary(
            date = LocalDate.ofEpochDay(head[0].toLong()),
            editedCount = head[1].toInt(),
            unchangedCount = head[2].toInt(),
            totalBefore = BigDecimal(head[3]),
            totalAfter = BigDecimal(head[4]),
            prompts = lines.drop(1).map(::decode),
        )
    }

    private fun encode(prompt: CashFlowPrompt): String =
        when (prompt) {
            is ValuePrompt -> {
                with(prompt) {
                    PromptRecordCodec.join(
                        FIELD,
                        VALUE,
                        assetId,
                        assetName,
                        PromptRecordCodec.encode(before),
                        after,
                        explained,
                        PromptRecordCodec.encode(explainedBy),
                        remaining,
                        percent,
                    )
                }
            }

            is QuantityPrompt -> {
                with(prompt) {
                    PromptRecordCodec.join(
                        FIELD,
                        "Q",
                        assetId,
                        assetName,
                        PromptRecordCodec.encode(before),
                        afterQuantity,
                        price,
                        explainedQuantity,
                        PromptRecordCodec.encode(explainedBy),
                        remainingQuantity,
                        unit?.name,
                    )
                }
            }
        }

    private fun decode(line: String): CashFlowPrompt {
        val f = line.split(FIELD)
        return if (f[0] == VALUE) {
            ValuePrompt(
                f[1],
                f[2],
                PromptRecordCodec.valuation(f[3]),
                BigDecimal(f[4]),
                BigDecimal(f[5]),
                PromptRecordCodec.transactions(f[6]),
                BigDecimal(f[7]),
                PromptRecordCodec.decimal(f[8]),
            )
        } else {
            QuantityPrompt(
                assetId = f[1],
                assetName = f[2],
                unit = f[9].ifEmpty { null }?.let(AssetUnit::valueOf),
                before = PromptRecordCodec.valuation(f[3]),
                afterQuantity = BigDecimal(f[4]),
                price = BigDecimal(f[5]),
                explainedQuantity = BigDecimal(f[6]),
                explainedBy = PromptRecordCodec.transactions(f[7]),
                remainingQuantity = BigDecimal(f[8]),
            )
        }
    }
}
