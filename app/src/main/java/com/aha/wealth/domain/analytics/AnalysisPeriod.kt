package com.aha.wealth.domain.analytics

import java.time.LocalDate

/**
 * A period of analysis (PD3): the figures cover (start, end], and both ends are quick update days. [truncated] means
 * the choice reached back before the first update, so the period starts there instead (PD2).
 */
data class AnalysisPeriod(
    val start: LocalDate,
    val end: LocalDate,
    val choice: PeriodChoice,
    val truncated: Boolean,
    /** PD6: the update days inside [start, end]. */
    val updateCount: Int,
)

/** Why a gain cannot be told (GS2); [PeriodGap] are the reasons found while resolving the period. */
sealed interface GainGap {
    /** GS2 c: no portfolio asset counted on either end of the period. */
    data object EmptyPortfolio : GainGap
}

sealed interface PeriodGap : GainGap {
    /** PD4 and GS2 a: no quick update yet. */
    data object NoUpdates : PeriodGap

    /** PD4, GS2 b and PD-E2: both ends fall on the same update [day]. */
    data class SingleUpdate(
        val day: LocalDate,
    ) : PeriodGap

    /** PD-E1: a custom period whose last day is before the first update; [day] is that last day. */
    data class BeforeFirstUpdate(
        val day: LocalDate,
    ) : PeriodGap
}

sealed interface PeriodResolution {
    data class Resolved(
        val period: AnalysisPeriod,
    ) : PeriodResolution

    data class Unresolved(
        val gap: PeriodGap,
    ) : PeriodResolution
}
