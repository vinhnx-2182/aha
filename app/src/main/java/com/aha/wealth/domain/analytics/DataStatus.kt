package com.aha.wealth.domain.analytics

import com.aha.wealth.domain.asset.AssetCategory
import com.aha.wealth.domain.portfolio.LedgerAsset
import com.aha.wealth.domain.portfolio.PortfolioLedger
import java.math.BigDecimal
import java.time.LocalDate

/** DS3: the assets whose first value or stop fell inside the period; information, not an error. */
data class StartedStopped(
    val started: List<LedgerAsset>,
    val stopped: List<LedgerAsset>,
)

/** DS5: a group outside the portfolio with [assetCount] assets counted at the end of the period, worth [total]. */
data class ExcludedGroup(
    val category: AssetCategory,
    val assetCount: Int,
    val total: BigDecimal,
)

/**
 * DS1: what is wrong or missing in the data behind a figure, worked out apart from the money (PRD FR-11). [gap] is
 * DS6: why the period gave no figure; the items of the period (DS2, DS3) are then left out.
 */
data class DataStatus(
    val staleAtEnd: StaleAt?,
    val staleAtStart: StaleAt?,
    val startedOrStopped: StartedStopped?,
    val withoutCost: List<LedgerAsset>,
    val excludedGroups: List<ExcludedGroup>,
    val gap: GainGap?,
) {
    /** DS5: what all the groups in [excludedGroups] were worth. */
    val excludedTotal: BigDecimal = excludedGroups.fold(BigDecimal.ZERO) { sum, group -> sum + group.total }

    /** DS7: nothing to report. */
    val isEmpty: Boolean =
        staleAtEnd == null && staleAtStart == null && startedOrStopped == null &&
            withoutCost.isEmpty() && excludedGroups.isEmpty()

    companion object {
        /** [period] is null when none resolved; DS5 then measures at [today]. [gap] is why there is no figure, if so. */
        fun of(
            ledger: PortfolioLedger,
            period: AnalysisPeriod?,
            gap: GainGap?,
            today: LocalDate,
        ): DataStatus = DataStatusRules.of(ledger, period, gap, today)
    }
}
