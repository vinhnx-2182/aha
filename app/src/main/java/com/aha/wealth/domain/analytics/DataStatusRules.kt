package com.aha.wealth.domain.analytics

import com.aha.wealth.domain.asset.AssetStatus
import com.aha.wealth.domain.asset.SharePercent
import com.aha.wealth.domain.portfolio.FlowSource
import com.aha.wealth.domain.portfolio.PortfolioFlows
import com.aha.wealth.domain.portfolio.PortfolioLedger
import com.aha.wealth.domain.portfolio.PortfolioValue
import com.aha.wealth.domain.portfolio.inPortfolio
import java.math.BigDecimal
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** DS2–DS6 as pure functions of the ledger. */
internal object DataStatusRules {
    /** DS9: the figures each kind of item touches, among the ones the app has. */
    val staleAffects = listOf(AffectedMetric.GAIN)
    val startedOrStoppedAffects = listOf(AffectedMetric.GAIN)
    val withoutCostAffects = listOf(AffectedMetric.COST_TABLE)

    fun of(
        ledger: PortfolioLedger,
        period: AnalysisPeriod?,
        gap: GainGap?,
        today: LocalDate,
    ): DataStatus {
        val measured = if (gap == null) period else null
        return DataStatus(
            staleAtEnd = measured?.let { staleAt(ledger, it.end) },
            staleAtStart = measured?.let { staleAt(ledger, it.start) },
            startedOrStopped = measured?.let { startedOrStopped(ledger, it) },
            withoutCost = withoutCost(ledger),
            excludedGroups = excludedGroups(ledger, period?.end ?: today),
            gap = gap,
        )
    }

    /**
     * DS2: the assets of PS3([day]) older than their group's threshold on [day] itself, not on today; the comparison
     * is S2 of F-008.
     */
    private fun staleAt(
        ledger: PortfolioLedger,
        day: LocalDate,
    ): StaleAt? {
        val value = PortfolioValue.on(ledger, day)
        val stale =
            value.assets
                .mapNotNull { held ->
                    val threshold = ledger.categories.firstOrNull { it.id == held.asset.categoryId }?.staleAfterDays
                    val age = ChronoUnit.DAYS.between(held.valuation.date, day).toInt()
                    if (threshold != null && age > threshold) {
                        StaleAsset(held.asset, held.valuation.date, age, threshold, held.valuation.value)
                    } else {
                        null
                    }
                }.sortedByDescending { it.value }
        if (stale.isEmpty()) return null
        return StaleAt(day, stale, SharePercent.of(stale.sumOf { it.value }, value.total))
    }

    /** DS3: the assets behind the PS6 and PS7 flows inside (start, end]. */
    private fun startedOrStopped(
        ledger: PortfolioLedger,
        period: AnalysisPeriod,
    ): StartedStopped? {
        val flows = PortfolioFlows.between(ledger, period.start, period.end).flows
        val started = flows.filter { it.source is FlowSource.NewAsset }.mapNotNull { ledger.asset(it.assetId) }
        val stopped = flows.filter { it.source is FlowSource.StoppedAsset }.mapNotNull { ledger.asset(it.assetId) }
        return if (started.isEmpty() && stopped.isEmpty()) null else StartedStopped(started, stopped)
    }

    /** DS4: tracked portfolio assets with no cost basis, as of now and whatever the period. */
    private fun withoutCost(ledger: PortfolioLedger) =
        ledger.assets.filter { it.status == AssetStatus.TRACKED && ledger.inPortfolio(it) && it.costBasis == null }

    /** DS5: the groups outside the portfolio with an asset counted on [day], by sort order, and what they held. */
    private fun excludedGroups(
        ledger: PortfolioLedger,
        day: LocalDate,
    ): List<ExcludedGroup> =
        ledger.categories
            .filter { !it.countsAsInvestment }
            .sortedBy { it.sortOrder }
            .mapNotNull { category ->
                val counted = ledger.assets.filter { it.categoryId == category.id && it.countsOn(day) }
                if (counted.isEmpty()) {
                    null
                } else {
                    ExcludedGroup(category, counted.size, counted.sumOf { it.valueOn(day) ?: BigDecimal.ZERO })
                }
            }
}
