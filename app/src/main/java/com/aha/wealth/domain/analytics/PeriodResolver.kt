package com.aha.wealth.domain.analytics

import java.time.LocalDate

/** PD1–PD6: turns a [PeriodChoice] into the two update days it stands for. */
object PeriodResolver {
    /** [updateDays] is each quick update day once, oldest first (PD1). */
    fun resolve(
        updateDays: List<LocalDate>,
        choice: PeriodChoice,
    ): PeriodResolution {
        val first = updateDays.firstOrNull() ?: return gap(PeriodGap.NoUpdates)
        val latest = updateDays.last()
        if (choice is PeriodChoice.Custom && choice.to.isBefore(first)) {
            return gap(PeriodGap.BeforeFirstUpdate(choice.to))
        }
        val end = if (choice is PeriodChoice.Custom) markOn(updateDays, choice.to) else latest
        val (start, truncated) =
            when (choice) {
                PeriodChoice.LastUpdate -> (updateDays.getOrNull(updateDays.size - 2) ?: latest) to false
                PeriodChoice.All -> first to false
                is PeriodChoice.Months -> reachBack(updateDays, latest.minusMonths(choice.count.toLong()))
                PeriodChoice.YearToDate -> reachBack(updateDays, LocalDate.of(latest.year, 1, 1))
                is PeriodChoice.Custom -> reachBack(updateDays, choice.from)
            }
        if (!start.isBefore(end)) return gap(PeriodGap.SingleUpdate(end))
        val count = updateDays.count { !it.isBefore(start) && !it.isAfter(end) }
        return PeriodResolution.Resolved(AnalysisPeriod(start, end, choice, truncated, count))
    }

    /** PD2: the update at or before [day]; before the first update it is the first one, and the period is cut. */
    private fun reachBack(
        updateDays: List<LocalDate>,
        day: LocalDate,
    ): Pair<LocalDate, Boolean> = markOn(updateDays, day) to day.isBefore(updateDays.first())

    private fun markOn(
        updateDays: List<LocalDate>,
        day: LocalDate,
    ): LocalDate = updateDays.lastOrNull { !it.isAfter(day) } ?: updateDays.first()

    private fun gap(gap: PeriodGap) = PeriodResolution.Unresolved(gap)
}
