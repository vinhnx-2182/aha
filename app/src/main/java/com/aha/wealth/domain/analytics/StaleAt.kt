package com.aha.wealth.domain.analytics

import com.aha.wealth.domain.portfolio.LedgerAsset
import java.math.BigDecimal
import java.time.LocalDate

/** One portfolio asset whose valuation on [valuationDate] was older than [thresholdDays] on the day measured (DS2). */
data class StaleAsset(
    val asset: LedgerAsset,
    val valuationDate: LocalDate,
    val ageDays: Int,
    val thresholdDays: Int,
    val value: BigDecimal,
)

/** DS2: the stale assets of the portfolio on [day], largest value first, and their [percent] of its value (PS3(day)). */
data class StaleAt(
    val day: LocalDate,
    val assets: List<StaleAsset>,
    /** One decimal, half-up; null when the portfolio was worth nothing on [day]. */
    val percent: BigDecimal?,
)
