package com.aha.wealth.domain.portfolio

import com.aha.wealth.domain.transaction.CashFlow
import com.aha.wealth.domain.transaction.TransactionType
import java.math.BigDecimal
import java.time.LocalDate

/** One amount of money that went into ([direction] IN) or out of (OUT) the portfolio on [date]. */
data class PortfolioFlow(
    val date: LocalDate,
    val amount: BigDecimal,
    val direction: CashFlow,
    val assetId: String,
    val source: FlowSource,
)

/** Where a [PortfolioFlow] comes from (PS8); [explained] is what recorded transactions already account for. */
sealed interface FlowSource {
    data class Transaction(
        val id: String,
        val type: TransactionType,
    ) : FlowSource

    /** PS6: the asset began inside the period; [firstValue] is its first valuation. */
    data class NewAsset(
        val firstValue: BigDecimal,
        val explained: BigDecimal,
    ) : FlowSource

    /** PS7: the asset was stopped inside the period; [value] is its last valuation. */
    data class StoppedAsset(
        val value: BigDecimal,
        val explained: BigDecimal,
    ) : FlowSource
}
