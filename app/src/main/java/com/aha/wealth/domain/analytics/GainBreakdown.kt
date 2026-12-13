package com.aha.wealth.domain.analytics

import com.aha.wealth.domain.portfolio.PortfolioFlows
import com.aha.wealth.domain.portfolio.PortfolioLedger
import com.aha.wealth.domain.portfolio.PortfolioValue
import java.time.LocalDate

object GainBreakdown {
    /**
     * GS1 and GS2: the gain of the period [choice] stands for, or why there is none; DS1: with the data status of the
     * same ledger. [today] is where DS5 measures when no period resolved.
     */
    fun of(
        ledger: PortfolioLedger,
        choice: PeriodChoice,
        today: LocalDate,
    ): GainResult =
        when (val resolution = PeriodResolver.resolve(ledger.updateDays, choice)) {
            is PeriodResolution.Unresolved -> {
                GainResult.Unavailable(
                    resolution.gap,
                    null,
                    DataStatus.of(ledger, null, resolution.gap, today),
                )
            }

            is PeriodResolution.Resolved -> {
                of(ledger, resolution.period, today)
            }
        }

    private fun of(
        ledger: PortfolioLedger,
        period: AnalysisPeriod,
        today: LocalDate,
    ): GainResult {
        val start = PortfolioValue.on(ledger, period.start)
        val end = PortfolioValue.on(ledger, period.end)
        if (start.assets.isEmpty() && end.assets.isEmpty()) {
            val gap = GainGap.EmptyPortfolio
            return GainResult.Unavailable(gap, period, DataStatus.of(ledger, period, gap, today))
        }
        val flows = PortfolioFlows.between(ledger, period.start, period.end)
        val status = DataStatus.of(ledger, period, null, today)
        return GainResult.Available(period, start, end, flows.flows, flows.deposits, flows.withdrawals, status)
    }
}
