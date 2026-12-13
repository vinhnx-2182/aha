package com.aha.wealth.domain.analytics

import com.aha.wealth.domain.asset.DefaultAssetCategories
import com.aha.wealth.domain.portfolio.PortfolioFixtureA
import com.aha.wealth.domain.portfolio.PortfolioLedger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

/** DS1–DS6 on sample data A (today 15/12/2026). The expected figures are worked by hand in each test. */
class DataStatusRulesTest {
    private val fixture = PortfolioFixtureA
    private val ledger = fixture.ledger()

    private fun status(
        choice: PeriodChoice,
        from: PortfolioLedger = ledger,
    ) = GainBreakdown.of(from, choice, fixture.today).dataStatus

    private fun period(
        start: LocalDate,
        end: LocalDate,
    ) = AnalysisPeriod(start, end, PeriodChoice.LastUpdate, false, 2)

    private fun statusOf(
        start: LocalDate,
        end: LocalDate,
        from: PortfolioLedger = ledger,
    ) = DataStatus.of(from, period(start, end), null, fixture.today)

    private fun inPortfolio(vararg ids: String) =
        DefaultAssetCategories.all.map { if (it.id in ids) it.copy(countsAsInvestment = true) else it }

    // DS2

    @Test
    fun theGoldWithOneValuationOnThe2ndOfOctoberIsStaleOnBothEndsOfTheLastUpdate() {
        // Gold is valued once, on 02/10, and its group's threshold is 35 days. The age is counted to the day x, not to
        // today (74 days): 10/12 - 02/10 = 69 and 10/11 - 02/10 = 39, both above 35.
        // Shares: 60,000,000 / 407,500,000 = 14.72% and 60,000,000 / 389,000,000 = 15.42%.
        val result = status(PeriodChoice.LastUpdate)

        val end = result.staleAtEnd!!
        assertEquals(fixture.q3, end.day)
        assertEquals(listOf("Vàng miếng"), end.assets.map { it.asset.name })
        assertEquals(69, end.assets.single().ageDays)
        assertEquals(35, end.assets.single().thresholdDays)
        assertEquals(LocalDate.of(2026, 10, 2), end.assets.single().valuationDate)
        assertEquals(BigDecimal("60000000"), end.assets.single().value)
        assertEquals(BigDecimal("14.7"), end.percent)

        val start = result.staleAtStart!!
        assertEquals(fixture.q2, start.day)
        assertEquals(39, start.assets.single().ageDays)
        assertEquals(BigDecimal("15.4"), start.percent)
    }

    @Test
    fun theWholeHistoryStartsOnTheTenthOfOctoberWhenTheGoldIsOnlyEightDaysOld() {
        // At 10/10 the gold is 8 days old, within 35: nothing is stale at the start. The end is the same as above.
        val result = status(PeriodChoice.All)

        assertNull(result.staleAtStart)
        assertEquals(BigDecimal("14.7"), result.staleAtEnd!!.percent)
    }

    @Test
    fun anAgeEqualToTheThresholdIsNotStaleAndOneDayMoreIs() {
        // Gold, valued on 02/10, is 35 days old on 06/11 and 36 days old on 07/11.
        assertNull(statusOf(fixture.q1, LocalDate.of(2026, 11, 6)).staleAtEnd)

        val stale = statusOf(fixture.q1, LocalDate.of(2026, 11, 7)).staleAtEnd!!
        assertEquals(36, stale.assets.single().ageDays)
    }

    @Test
    fun theThresholdIsTheOneOfTheGroup() {
        // The apartment is valued once, on 10/10, so it is 61 days old on 10/12. Real estate's own threshold is 365.
        val yearly = fixture.ledger(categories = inPortfolio("real_estate"))
        assertEquals(
            listOf("Vàng miếng"),
            status(PeriodChoice.LastUpdate, yearly).staleAtEnd!!.assets.map { it.asset.name },
        )

        // With a threshold of 60 days it is stale at 61, and the larger value comes first.
        val strict =
            fixture.ledger(
                categories =
                    DefaultAssetCategories.all.map {
                        if (it.id == "real_estate") it.copy(countsAsInvestment = true, staleAfterDays = 60) else it
                    },
            )
        val end = status(PeriodChoice.LastUpdate, strict).staleAtEnd!!
        assertEquals(listOf("Căn hộ", "Vàng miếng"), end.assets.map { it.asset.name })
        assertEquals(60, end.assets.first().thresholdDays)
    }

    @Test
    fun noShareIsGivenWhenTheValueOfTheDayIsZero() {
        // Gold valued 0: it is stale but there is no share of nothing (PS3(x) = 0).
        val zero = fixture.valuations.first { it.assetId == "gold" }.copy(value = BigDecimal.ZERO)
        val onlyGold = fixture.ledger(valuations = listOf(zero), assets = listOf(fixture.gold))

        val end = statusOf(fixture.q2, fixture.q3, onlyGold).staleAtEnd!!

        assertEquals(listOf("Vàng miếng"), end.assets.map { it.asset.name })
        assertNull(end.percent)
    }

    // DS3

    @Test
    fun theNewSavingsBookAndTheStoppedOneAreCountedInTheLastUpdate() {
        val result = status(PeriodChoice.LastUpdate).startedOrStopped!!

        assertEquals(listOf("Sổ tiết kiệm D"), result.started.map { it.name })
        assertEquals(listOf("Sổ tiết kiệm B"), result.stopped.map { it.name })
    }

    @Test
    fun noAssetStartedOrStoppedBetweenTheFirstTwoUpdates() {
        assertNull(statusOf(fixture.q1, fixture.q2).startedOrStopped)
    }

    // DS4

    @Test
    fun threeTrackedPortfolioAssetsHaveNoCostBasis() {
        // Gold, savings D and the waiting money have none; cash and the apartment are outside the portfolio.
        val names = status(PeriodChoice.LastUpdate).withoutCost.map { it.name }

        assertEquals(setOf("Vàng miếng", "Sổ tiết kiệm D", "Tiền chờ đầu tư – Công ty CK B"), names.toSet())
        assertEquals(3, names.size)
    }

    @Test
    fun theCostBasisIsNotAboutThePeriod() {
        assertEquals(
            status(PeriodChoice.LastUpdate).withoutCost.map { it.id },
            status(PeriodChoice.All).withoutCost.map { it.id },
        )
    }

    @Test
    fun aStoppedAssetWithoutCostBasisIsNotListed() {
        val withoutCost = fixture.assets.map { if (it.id == "sav-b") it.copy(costBasis = null) else it }

        val names = status(PeriodChoice.LastUpdate, fixture.ledger(assets = withoutCost)).withoutCost.map { it.name }

        assertFalse("Sổ tiết kiệm B" in names)
    }

    // DS5

    @Test
    fun cashAndRealEstateAreTheGroupsOutsideThePortfolio() {
        // Vietcombank 40,000,000 and the apartment 2,500,000,000 at 10/12.
        val result = status(PeriodChoice.LastUpdate)

        assertEquals(listOf("cash", "real_estate"), result.excludedGroups.map { it.category.id })
        assertEquals(listOf(1, 1), result.excludedGroups.map { it.assetCount })
        assertEquals(BigDecimal("2540000000"), result.excludedTotal)
    }

    @Test
    fun aSwitchedOffGroupWithoutAnAssetCountedAtTheEndIsNotListed() {
        val noBonds =
            DefaultAssetCategories.all.map {
                if (it.id ==
                    "bond"
                ) {
                    it.copy(countsAsInvestment = false)
                } else {
                    it
                }
            }

        val result = status(PeriodChoice.LastUpdate, fixture.ledger(categories = noBonds))

        assertEquals(listOf("cash", "real_estate"), result.excludedGroups.map { it.category.id })
    }

    // DS6

    @Test
    fun withoutAPeriodOnlyTheCostBasisAndTheGroupsOutsideRemain() {
        val result = DataStatus.of(ledger, null, PeriodGap.NoUpdates, fixture.today)

        assertNull(result.staleAtEnd)
        assertNull(result.staleAtStart)
        assertNull(result.startedOrStopped)
        assertEquals(3, result.withoutCost.size)
        assertEquals(listOf("cash", "real_estate"), result.excludedGroups.map { it.category.id })
        assertEquals(PeriodGap.NoUpdates, result.gap)
    }

    @Test
    fun withoutAPeriodTheGroupsOutsideAreMeasuredToday() {
        // Vietcombank was valued 45,000,000 on 14/12, after the last update: today sees it, 10/12 does not.
        val later =
            fixture.valuations
                .first {
                    it.assetId == "vcb-cash"
                }.copy(id = "vcb-later", valuationDate = fixture.today.minusDays(1), value = BigDecimal("45000000"))
        val ledgerWithLater = fixture.ledger(valuations = fixture.valuations + later)

        assertEquals(
            BigDecimal("2545000000"),
            DataStatus.of(ledgerWithLater, null, PeriodGap.NoUpdates, fixture.today).excludedTotal,
        )
        assertEquals(BigDecimal("2540000000"), status(PeriodChoice.LastUpdate, ledgerWithLater).excludedTotal)
    }

    @Test
    fun anEmptyPortfolioKeepsTheEndOfItsPeriodButDropsThePeriodItems() {
        val none = DefaultAssetCategories.all.map { it.copy(countsAsInvestment = false) }
        val result = status(PeriodChoice.LastUpdate, fixture.ledger(categories = none))

        assertEquals(GainGap.EmptyPortfolio, result.gap)
        assertNull(result.staleAtEnd)
        assertNull(result.startedOrStopped)
        assertTrue(result.excludedGroups.isNotEmpty())
    }

    @Test
    fun aCompletePortfolioHasNothingToReport() {
        val costed =
            fixture.assets.filter { it.id != "gold" }.map {
                it.copy(
                    costBasis = it.costBasis ?: BigDecimal.ONE,
                )
            }
        val clean = fixture.ledger(assets = costed, categories = inPortfolio("cash", "real_estate"))

        assertTrue(statusOf(fixture.q1, fixture.q2, clean).isEmpty)
        assertFalse(status(PeriodChoice.LastUpdate).isEmpty)
    }

    // DS9

    @Test
    fun theAffectedFiguresAreTheOnesTheAppHas() {
        assertEquals(listOf(AffectedMetric.GAIN), DataStatusRules.staleAffects)
        assertEquals(listOf(AffectedMetric.GAIN), DataStatusRules.startedOrStoppedAffects)
        assertEquals(listOf(AffectedMetric.COST_TABLE), DataStatusRules.withoutCostAffects)
    }
}
