package com.aha.wealth.domain.analytics

import com.aha.wealth.domain.portfolio.PortfolioFlows
import com.aha.wealth.domain.portfolio.PortfolioLedger
import com.aha.wealth.domain.portfolio.PortfolioValue

object GainBreakdown {
    /** GS1 and GS2: the gain of the period [choice] stands for, or why there is none. */
    fun of(
        ledger: PortfolioLedger,
        choice: PeriodChoice,
    ): GainResult =
        when (val resolution = PeriodResolver.resolve(ledger.updateDays, choice)) {
            is PeriodResolution.Unresolved -> GainResult.Unavailable(resolution.gap, null)
            is PeriodResolution.Resolved -> of(ledger, resolution.period)
        }

    private fun of(
        ledger: PortfolioLedger,
        period: AnalysisPeriod,
    ): GainResult {
        val start = PortfolioValue.on(ledger, period.start)
        val end = PortfolioValue.on(ledger, period.end)
        if (start.assets.isEmpty() && end.assets.isEmpty()) {
            return GainResult.Unavailable(GainGap.EmptyPortfolio, period)
        }
        val flows = PortfolioFlows.between(ledger, period.start, period.end)
        return GainResult.Available(period, start, end, flows.flows, flows.deposits, flows.withdrawals)
    }
}
