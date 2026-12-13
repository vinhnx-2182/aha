package com.aha.wealth.domain.portfolio

import com.aha.wealth.domain.asset.AssetStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

/** PS3 on sample data A: three quick update days and the edges of the valuation and stop days. */
class PortfolioValueTest {
    private val ledger = PortfolioFixtureA.ledger()

    private fun total(day: LocalDate) = PortfolioValue.on(ledger, day).total.toPlainString()

    private fun ids(day: LocalDate) = PortfolioValue.on(ledger, day).assets.map { it.asset.id }

    @Test
    fun theValueOfThePortfolioOnTheThreeQuickUpdateDays() {
        assertEquals("385600000", total(PortfolioFixtureA.q1))
        assertEquals("389000000", total(PortfolioFixtureA.q2))
        assertEquals("407500000", total(PortfolioFixtureA.q3))
    }

    @Test
    fun theApartmentAndTheBankAccountAreNeverInTheValue() {
        listOf(PortfolioFixtureA.q1, PortfolioFixtureA.q2, PortfolioFixtureA.q3).forEach {
            assertFalse(ids(it).contains("apartment"))
            assertFalse(ids(it).contains("vcb-cash"))
        }
    }

    @Test
    fun theStoppedSavingsBookIsInOnNovember10ButNotOnDecember10() {
        assertTrue(ids(PortfolioFixtureA.q2).contains("sav-b"))
        assertFalse(ids(PortfolioFixtureA.q3).contains("sav-b"))
    }

    @Test
    fun eachAssetComesWithTheValuationThatWasUsed() {
        val abc = PortfolioValue.on(ledger, LocalDate.of(2026, 12, 5)).assets.first { it.asset.id == "abc" }

        assertEquals(PortfolioFixtureA.q2, abc.valuation.date)
        assertEquals("100", abc.valuation.quantity.toString())
        assertEquals("90000", abc.valuation.unitPrice.toString())
    }

    @Test
    fun aValuationOnDayDIsIncludedAndOneAfterItIsLeftOut() {
        // The day before the Nov 10 valuations the Oct 10 values still stand.
        assertEquals("385600000", total(LocalDate.of(2026, 11, 9)))
        assertEquals("389000000", total(LocalDate.of(2026, 11, 10)))
    }

    @Test
    fun anAssetStoppedOnDayDIsOutOnDayDAndInOnTheDayBefore() {
        assertTrue(ids(LocalDate.of(2026, 11, 30)).contains("sav-b"))
        assertFalse(ids(PortfolioFixtureA.dec1).contains("sav-b"))
        assertFalse(ids(LocalDate.of(2026, 12, 2)).contains("sav-b"))
    }

    @Test
    fun anAssetThatHasNotStartedYetAddsNothing() {
        assertEquals(setOf("gold"), ids(LocalDate.of(2026, 10, 5)).toSet())
        assertEquals("60000000", total(LocalDate.of(2026, 10, 5)))
    }

    @Test
    fun anAssetReopenedAfterBeingStoppedIsCountedAsIfTrackedAllAlong() {
        val reopened = PortfolioFixtureA.savingsB.copy(status = AssetStatus.TRACKED, stoppedAt = null)
        val reopenedLedger =
            PortfolioFixtureA.ledger(assets = PortfolioFixtureA.assets.map { if (it.id == "sav-b") reopened else it })

        assertEquals(
            BigDecimal("457500000"),
            PortfolioValue.on(reopenedLedger, PortfolioFixtureA.q3).total,
        )
    }

    @Test
    fun anEmptyPortfolioIsWorthZero() {
        assertEquals(
            BigDecimal.ZERO,
            PortfolioValue
                .on(
                    PortfolioFixtureA.ledger(assets = emptyList(), valuations = emptyList()),
                    PortfolioFixtureA.q3,
                ).total,
        )
    }
}
