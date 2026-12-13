package com.aha.wealth.domain.analytics

import com.aha.wealth.domain.asset.DefaultAssetCategories
import com.aha.wealth.domain.portfolio.PortfolioFixtureA
import com.aha.wealth.domain.portfolio.PortfolioLedger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

/** GS1–GS3 on sample data A. The expected figures are worked by hand in each test, not read from the code. */
class GainBreakdownTest {
    private val fixture = PortfolioFixtureA
    private val ledger = fixture.ledger()

    private fun available(
        choice: PeriodChoice,
        from: PortfolioLedger = ledger,
    ) = GainBreakdown.of(from, choice, fixture.today) as GainResult.Available

    private fun GainResult.Available.figures() =
        listOf(start.total, end.total, deposits, withdrawals, net, change, gain).map { it.toPlainString() }

    @Test
    fun lastUpdateSplitsTheChangeIntoMoneyPutInAndMoneyEarned() {
        // Start 389,000,000 and end 407,500,000 are the sums of each asset's latest value at 10/11 and 10/12.
        // Deposits 5M (fund C) + 50M (new D) + 8M (A) = 63M; withdrawal 50M (B stopped). Net 13M.
        // Change 18.5M - net 13M = 5.5M, which is 2M (A) + 3M (C) + 0.5M (ABC) by hand.
        val result = available(PeriodChoice.LastUpdate)

        assertEquals(
            listOf("389000000", "407500000", "63000000", "50000000", "13000000", "18500000", "5500000"),
            result.figures(),
        )
        assertEquals(fixture.q2, result.period.start)
        assertEquals(fixture.q3, result.period.end)
    }

    @Test
    fun allSplitsTheWholeHistory() {
        // Start 385,600,000 at 10/10. Same flows as above because nothing moved between 10/10 and 10/11.
        // Change 21.9M - net 13M = 8.9M.
        assertEquals(
            listOf("385600000", "407500000", "63000000", "50000000", "13000000", "21900000", "8900000"),
            available(PeriodChoice.All).figures(),
        )
    }

    @Test
    fun aCustomPeriodUsesTheUpdatesAtOrBeforeItsDays() {
        // 01/10 and 30/11 reach 10/10 and 10/11. No flow dated in (10/10, 10/11]. Change 3.4M, all earned.
        val result = available(PeriodChoice.Custom(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 11, 30)))

        assertEquals(
            listOf("385600000", "389000000", "0", "0", "0", "3400000", "3400000"),
            result.figures(),
        )
        assertTrue(result.flows.isEmpty())
    }

    @Test
    fun theResultKeepsTheFlowsWithTheirSourceAndTheAssetsBehindEachEnd() {
        val result = available(PeriodChoice.LastUpdate)

        assertEquals(
            listOf("fund-c", "sav-d", "sav-b", "sav-a"),
            result.flows.map { it.assetId },
        )
        assertEquals(6, result.start.assets.size)
        assertEquals(6, result.end.assets.size)
        assertEquals(
            fixture.q3,
            result.end.assets
                .first { it.asset.id == "sav-a" }
                .valuation.date,
        )
    }

    @Test
    fun aPortfolioWithNoAssetOnEitherEndIsUnavailableWithItsPeriod() {
        val none = DefaultAssetCategories.all.map { it.copy(countsAsInvestment = false) }

        val result = GainBreakdown.of(fixture.ledger(categories = none), PeriodChoice.LastUpdate, fixture.today)

        assertEquals(GainGap.EmptyPortfolio, (result as GainResult.Unavailable).gap)
        assertEquals(fixture.q2, result.period?.start)
    }

    @Test
    fun aPortfolioThatOnlyStartsInsideThePeriodStillHasAGain() {
        val onlyNewAsset =
            PortfolioLedger(
                ledger.categories,
                ledger.assets.filter { it.id == fixture.savingsD.id },
                emptyList(),
                ledger.updateDays,
            )

        val result = GainBreakdown.of(onlyNewAsset, PeriodChoice.LastUpdate, fixture.today) as GainResult.Available

        assertEquals(BigDecimal.ZERO, result.start.total)
        assertEquals(BigDecimal("50000000"), result.end.total)
        assertEquals(BigDecimal("50000000"), result.net)
        assertEquals(BigDecimal.ZERO, result.gain)
    }

    @Test
    fun withoutAnyQuickUpdateTheGainIsUnavailable() {
        val empty = PortfolioLedger(ledger.categories, ledger.assets, ledger.transactions, emptyList())

        val result = GainBreakdown.of(empty, PeriodChoice.LastUpdate, fixture.today)

        assertEquals(PeriodGap.NoUpdates, (result as GainResult.Unavailable).gap)
        assertNull(result.period)
    }

    @Test
    fun withASingleQuickUpdateTheGainIsUnavailableAndNamesThatDay() {
        val single = PortfolioLedger(ledger.categories, ledger.assets, ledger.transactions, listOf(fixture.q3))

        val result = GainBreakdown.of(single, PeriodChoice.All, fixture.today)

        assertEquals(PeriodGap.SingleUpdate(fixture.q3), (result as GainResult.Unavailable).gap)
        assertNull(result.period)
    }

    @Test
    fun aCanceledDepositMovesTheMoneyFromEarnedToPutIn() {
        // Without the 5M deposit to fund C: net 8M, so the same 18.5M change leaves 10.5M earned.
        val canceled =
            fixture.transactions.filter { it.id != "tx-fund" }

        val result = available(PeriodChoice.LastUpdate, fixture.ledger(transactions = canceled))

        assertEquals(BigDecimal("8000000"), result.net)
        assertEquals(BigDecimal("10500000"), result.gain)
    }

    @Test
    fun aGroupLeftOutOfThePortfolioTakesItsValuesAndFlowsOutOfBothEnds() {
        // Fund C: 50M at 10/11, 58M at 10/12, 5M deposited. Without it: 339M, 349.5M, net 8M, earned 2.5M.
        val withoutFunds =
            DefaultAssetCategories.all.map { if (it.id == "fund") it.copy(countsAsInvestment = false) else it }

        val result = available(PeriodChoice.LastUpdate, fixture.ledger(categories = withoutFunds))

        assertEquals(
            listOf("339000000", "349500000", "58000000", "50000000", "8000000", "10500000", "2500000"),
            result.figures(),
        )
    }
}
