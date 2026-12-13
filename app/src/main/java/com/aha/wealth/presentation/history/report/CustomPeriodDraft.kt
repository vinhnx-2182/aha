package com.aha.wealth.presentation.history.report

import com.aha.wealth.domain.analytics.PeriodResolution
import java.time.LocalDate

/**
 * S-204 while it is open: the two days picked, the latest day that can be picked ([today]) and what the two days
 * would resolve to, which is the preview or the error.
 */
data class CustomPeriodDraft(
    val from: LocalDate,
    val to: LocalDate,
    val today: LocalDate,
    val resolution: PeriodResolution,
)
