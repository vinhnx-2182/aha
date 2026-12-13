package com.aha.wealth.domain.analytics

import com.aha.wealth.domain.portfolio.PortfolioFlow
import com.aha.wealth.domain.portfolio.PortfolioValueOn
import java.math.BigDecimal

/** GS3: what every screen of F-102 reads. Nothing is rounded here (GS1). */
sealed interface GainResult {
    /** The period the figures were worked out over; null when the period itself could not be resolved. */
    val period: AnalysisPeriod?

    /** DS1: what is stale or missing behind the figures, worked out in the same pass. */
    val dataStatus: DataStatus

    /** [flows] are the PS8 flows of the period; [deposits] and [withdrawals] are their sums by direction. */
    data class Available(
        override val period: AnalysisPeriod,
        val start: PortfolioValueOn,
        val end: PortfolioValueOn,
        val flows: List<PortfolioFlow>,
        val deposits: BigDecimal,
        val withdrawals: BigDecimal,
        override val dataStatus: DataStatus,
    ) : GainResult {
        /** "Bạn bỏ thêm": what went in less what came out. */
        val net: BigDecimal = deposits - withdrawals

        /** What the portfolio grew by, money put in included. */
        val change: BigDecimal = end.total - start.total

        /** "Đầu tư kiếm được": the change less what the owner put in. */
        val gain: BigDecimal = change - net
    }

    /** GS2: no figure at all. [period] is known only when the gap came after the period resolved. */
    data class Unavailable(
        val gap: GainGap,
        override val period: AnalysisPeriod?,
        override val dataStatus: DataStatus,
    ) : GainResult
}
