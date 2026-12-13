package com.aha.wealth.domain.analytics

import com.aha.wealth.domain.portfolio.PortfolioFixtureA
import com.aha.wealth.domain.portfolio.PortfolioLedger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** PD1–PD6 on sample data A (update days 10/10, 10/11, 10/12/2026) and on the edges of each period. */
class PeriodResolverTest {
    private val sampleDays = PortfolioFixtureA.updateDays

    private fun day(text: String) = LocalDate.parse(text)

    private fun resolved(
        days: List<LocalDate>,
        choice: PeriodChoice,
    ): AnalysisPeriod = (PeriodResolver.resolve(days, choice) as PeriodResolution.Resolved).period

    private fun gap(
        days: List<LocalDate>,
        choice: PeriodChoice,
    ): PeriodGap = (PeriodResolver.resolve(days, choice) as PeriodResolution.Unresolved).gap

    private fun AnalysisPeriod.summary() = listOf(start.toString(), end.toString(), updateCount, truncated)

    @Test
    fun lastUpdateRunsFromTheUpdateBeforeTheLatestToTheLatest() {
        val period = resolved(sampleDays, PeriodChoice.LastUpdate)

        assertEquals(listOf("2026-11-10", "2026-12-10", 2, false), period.summary())
        assertEquals(PeriodChoice.LastUpdate, period.choice)
    }

    @Test
    fun allRunsFromTheFirstUpdateToTheLatestWithoutBeingCut() {
        assertEquals(listOf("2026-10-10", "2026-12-10", 3, false), resolved(sampleDays, PeriodChoice.All).summary())
    }

    @Test
    fun threeMonthsSixMonthsYearToDateAndOneYearAreCutAtTheFirstUpdateWhenTheDataIsShorter() {
        listOf(PeriodChoice.Months(3), PeriodChoice.Months(6), PeriodChoice.YearToDate, PeriodChoice.Months(12))
            .forEach { choice ->
                assertEquals(
                    choice.toString(),
                    listOf("2026-10-10", "2026-12-10", 3, true),
                    resolved(sampleDays, choice).summary(),
                )
            }
    }

    @Test
    fun aFixedPeriodTakesTheLatestUpdateAtOrBeforeTheDayItReachesBackTo() {
        val monthly = (1..12).map { LocalDate.of(2026, it, 10) }
        val latest = LocalDate.of(2026, 12, 12).let { monthly + it }

        // 12/12 minus 3 months is 09/12; the update at or before it is 09/10.
        assertEquals(
            listOf("2026-09-10", "2026-12-12", 5, false),
            resolved(latest, PeriodChoice.Months(3)).summary(),
        )
        assertEquals(
            listOf("2026-12-10", "2026-12-12", 2, false),
            resolved(latest, PeriodChoice.LastUpdate).summary(),
        )
    }

    @Test
    fun aMonthEndLooksBackOneCalendarMonth() {
        val days = listOf(day("2026-02-27"), day("2026-03-31"))

        // 31/03 minus one month is 28/02, so 27/02 is the update at or before it.
        assertEquals(listOf("2026-02-27", "2026-03-31", 2, false), resolved(days, PeriodChoice.Months(1)).summary())
    }

    @Test
    fun oneYearAcrossALeapDayLooksBackToTheSameCalendarDay() {
        val days = listOf(day("2027-02-28"), day("2028-02-29"))

        // 29/02/2028 minus 12 months is 28/02/2027, an update day itself, so the period is not cut.
        assertEquals(listOf("2027-02-28", "2028-02-29", 2, false), resolved(days, PeriodChoice.Months(12)).summary())
    }

    @Test
    fun yearToDateStartsFromTheUpdateBeforeJanuaryFirstWhenTheNextOneCameLater() {
        val days = listOf(day("2025-12-20"), day("2026-01-05"), day("2026-06-10"))

        // 05/01 is not the start: the start is the last update at or before 01/01, which is in December.
        assertEquals(listOf("2025-12-20", "2026-06-10", 3, false), resolved(days, PeriodChoice.YearToDate).summary())
    }

    @Test
    fun aCustomPeriodTakesTheUpdateAtOrBeforeEachEnd() {
        val period = resolved(sampleDays, PeriodChoice.Custom(day("2026-10-20"), day("2026-12-05")))

        assertEquals(listOf("2026-10-10", "2026-11-10", 2, false), period.summary())
        assertEquals(PeriodChoice.Custom(day("2026-10-20"), day("2026-12-05")), period.choice)
    }

    @Test
    fun aCustomPeriodStartingBeforeTheFirstUpdateIsCut() {
        val period = resolved(sampleDays, PeriodChoice.Custom(day("2026-10-01"), day("2026-12-05")))

        assertEquals(listOf("2026-10-10", "2026-11-10", 2, true), period.summary())
    }

    @Test
    fun aCustomPeriodWhoseTwoDaysShareAnUpdateIsErrorE2() {
        val gap = gap(sampleDays, PeriodChoice.Custom(day("2026-11-15"), day("2026-12-05")))

        assertEquals(PeriodGap.SingleUpdate(day("2026-11-10")), gap)
    }

    @Test
    fun aCustomPeriodEndingBeforeTheFirstUpdateIsErrorE1() {
        val gap = gap(sampleDays, PeriodChoice.Custom(day("2026-09-01"), day("2026-10-05")))

        assertEquals(PeriodGap.BeforeFirstUpdate(day("2026-10-05")), gap)
    }

    @Test
    fun aCustomPeriodEndingOnTheFirstUpdateHasOnlyThatUpdate() {
        val gap = gap(sampleDays, PeriodChoice.Custom(day("2026-09-01"), day("2026-10-10")))

        assertEquals(PeriodGap.SingleUpdate(day("2026-10-10")), gap)
    }

    @Test
    fun withoutAnyUpdateEveryChoiceIsUnresolved() {
        listOf(
            PeriodChoice.LastUpdate,
            PeriodChoice.All,
            PeriodChoice.Months(3),
            PeriodChoice.YearToDate,
            PeriodChoice.Custom(day("2026-01-01"), day("2026-02-01")),
        ).forEach { choice ->
            assertEquals(choice.toString(), PeriodGap.NoUpdates, gap(emptyList(), choice))
        }
    }

    @Test
    fun withASingleUpdateEveryChoiceIsUnresolvedAndNamesThatDay() {
        val only = listOf(day("2026-12-10"))

        listOf(PeriodChoice.LastUpdate, PeriodChoice.All, PeriodChoice.Months(12), PeriodChoice.YearToDate)
            .forEach { choice ->
                assertEquals(choice.toString(), PeriodGap.SingleUpdate(day("2026-12-10")), gap(only, choice))
            }
    }

    @Test
    fun twoQuickUpdatesOnTheSameDayCountAsOneDay() {
        val ledger = PortfolioFixtureA.ledger()
        val doubled =
            PortfolioLedger(
                ledger.categories,
                ledger.assets,
                ledger.transactions,
                sampleDays + sampleDays.last(),
            )

        val period = resolved(doubled.updateDays, PeriodChoice.All)

        assertEquals(3, period.updateCount)
        assertTrue(period.start.isBefore(period.end))
    }
}
