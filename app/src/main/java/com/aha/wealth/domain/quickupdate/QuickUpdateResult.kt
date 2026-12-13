package com.aha.wealth.domain.quickupdate

import com.aha.wealth.domain.asset.AssetError
import com.aha.wealth.domain.asset.ValuationRules
import java.math.BigDecimal
import java.time.LocalDate

/** S9: what one quick update wrote and how the total of tracked assets moved (U12). */
data class QuickUpdateSummary(
    val date: LocalDate,
    val editedCount: Int,
    val unchangedCount: Int,
    val totalBefore: BigDecimal,
    val totalAfter: BigDecimal,
    /** F-022: the rows S9 asks to record as a deposit or a withdrawal. */
    val swings: List<BigSwing> = emptyList(),
    /** F-103: the rows S-205 asks about, in the order of S8. */
    val prompts: List<CashFlowPrompt> = emptyList(),
) {
    val savedCount: Int get() = editedCount + unchangedCount
    val change: BigDecimal get() = ValuationRules.change(totalAfter, totalBefore)
    val changePercent: BigDecimal? get() = ValuationRules.changePercent(totalAfter, totalBefore)
}

sealed interface QuickUpdateResult {
    data class Saved(
        val summary: QuickUpdateSummary,
    ) : QuickUpdateResult

    /** U9: the errors of each row that has wrong numbers, by asset id; nothing was written. */
    data class Invalid(
        val errors: Map<String, Set<AssetError>>,
    ) : QuickUpdateResult

    /** U9: no row is edited or unchanged. */
    data object NothingToSave : QuickUpdateResult
}
