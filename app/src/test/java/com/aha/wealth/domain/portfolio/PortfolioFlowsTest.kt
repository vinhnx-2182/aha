package com.aha.wealth.domain.portfolio

import com.aha.wealth.domain.transaction.CashFlow
import com.aha.wealth.domain.transaction.TransactionStatus
import com.aha.wealth.domain.transaction.TransactionType
import com.aha.wealth.domain.transaction.testTransaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

/** PS4 and PS8 on sample data A and on the edges of the period. */
class PortfolioFlowsTest {
    private val ledger = PortfolioFixtureA.ledger()
    private val q1 = PortfolioFixtureA.q1
    private val q2 = PortfolioFixtureA.q2
    private val q3 = PortfolioFixtureA.q3

    private fun PortfolioFlow.summary() = listOf(date.toString(), amount.toPlainString(), direction.name, assetId)

    @Test
    fun theMonthBeforeTheLastQuickUpdateHasThreeDepositsAndOneWithdrawal() {
        val flows = PortfolioFlows.between(ledger, q2, q3)

        assertEquals(
            listOf(
                listOf("2026-11-15", "5000000", "IN", "fund-c"),
                listOf("2026-12-01", "50000000", "IN", "sav-d"),
                listOf("2026-12-01", "50000000", "OUT", "sav-b"),
                listOf("2026-12-10", "8000000", "IN", "sav-a"),
            ),
            flows.flows.map { it.summary() },
        )
        assertEquals(BigDecimal("63000000"), flows.deposits)
        assertEquals(BigDecimal("50000000"), flows.withdrawals)
    }

    @Test
    fun theFirstMonthHasNoFlowBecauseTheApartmentIsOutsideThePortfolio() {
        val flows = PortfolioFlows.between(ledger, q1, q2)

        assertTrue(flows.flows.isEmpty())
        assertEquals(BigDecimal.ZERO, flows.deposits)
        assertEquals(BigDecimal.ZERO, flows.withdrawals)
    }

    @Test
    fun theSourceOfAFlowTellsWhereItCameFrom() {
        val flows = PortfolioFlows.between(ledger, q2, q3).flows

        assertEquals(FlowSource.Transaction("tx-fund", TransactionType.DEPOSIT), flows[0].source)
        assertEquals(FlowSource.NewAsset(BigDecimal("50000000"), BigDecimal.ZERO), flows[1].source)
        assertEquals(FlowSource.StoppedAsset(BigDecimal("50000000"), BigDecimal.ZERO), flows[2].source)
    }

    @Test
    fun aTransactionOnTheStartDayBelongsToThePreviousPeriodAndOneOnTheEndDayToThisOne() {
        val onStart = testTransaction(TransactionType.DEPOSIT, "1000", id = "s", assetId = "fund-c", date = q2)
        val onEnd = testTransaction(TransactionType.DEPOSIT, "2000", id = "e", assetId = "fund-c", date = q3)
        val ledger = PortfolioFixtureA.ledger(transactions = listOf(onStart, onEnd))

        val flows = PortfolioFlows.between(ledger, q2, q3).flows.filter { it.source is FlowSource.Transaction }

        assertEquals(listOf("e"), flows.map { (it.source as FlowSource.Transaction).id })
        assertEquals(
            listOf("s"),
            PortfolioFlows.between(ledger, q1, q2).flows.map { (it.source as FlowSource.Transaction).id },
        )
    }

    @Test
    fun aCanceledTransactionBringsNoFlow() {
        val canceled =
            testTransaction(
                TransactionType.DEPOSIT,
                "5000000",
                id = "c",
                assetId = "fund-c",
                date = LocalDate.of(2026, 11, 15),
                status = TransactionStatus.CANCELED,
            )
        val ledger = PortfolioFixtureA.ledger(transactions = listOf(canceled))

        assertTrue(PortfolioFlows.transactionFlows(ledger).isEmpty())
    }

    @Test
    fun aBuyWithNewMoneyIsADepositAndASellWithMoneyTakenOutIsAWithdrawal() {
        val buy =
            testTransaction(TransactionType.BUY, "4750000", id = "b", assetId = "abc", date = q3, externalMoney = true)
        val sell =
            testTransaction(TransactionType.SELL, "9000000", id = "s", assetId = "abc", date = q3, externalMoney = true)
        val ledger = PortfolioFixtureA.ledger(transactions = listOf(buy, sell))

        assertEquals(
            listOf(CashFlow.IN to BigDecimal("4750000"), CashFlow.OUT to BigDecimal("9000000")),
            PortfolioFlows.transactionFlows(ledger).map { it.direction to it.amount },
        )
    }

    @Test
    fun aBuyOrSellInsideThePortfolioBringsNoFlow() {
        val buy = testTransaction(TransactionType.BUY, "4750000", id = "b", assetId = "abc", date = q3)
        val sell = testTransaction(TransactionType.SELL, "9000000", id = "s", assetId = "abc", date = q3)

        assertTrue(
            PortfolioFlows.transactionFlows(PortfolioFixtureA.ledger(transactions = listOf(buy, sell))).isEmpty(),
        )
    }

    @Test
    fun aTransferCountsOnlyWhenItCrossesTheBorderOfThePortfolio() {
        fun flowsOf(
            from: String,
            to: String,
        ) = PortfolioFlows
            .transactionFlows(
                PortfolioFixtureA.ledger(
                    transactions =
                        listOf(
                            testTransaction(
                                TransactionType.TRANSFER,
                                "7000000",
                                id = "t",
                                assetId = from,
                                counterAssetId = to,
                                date = q3,
                            ),
                        ),
                ),
            ).map { it.direction to it.assetId }

        assertEquals(listOf(CashFlow.IN to "sav-a"), flowsOf("vcb-cash", "sav-a"))
        assertEquals(listOf(CashFlow.OUT to "sav-a"), flowsOf("sav-a", "vcb-cash"))
        assertEquals(emptyList<Pair<CashFlow, String>>(), flowsOf("sav-a", "fund-c"))
        assertEquals(emptyList<Pair<CashFlow, String>>(), flowsOf("vcb-cash", "apartment"))
    }

    @Test
    fun aDepositIntoAnAssetOutsideThePortfolioBringsNoFlowButCountsOnceItsGroupIsTurnedOn() {
        val real =
            PortfolioFixtureA.ledger().categories.map {
                if (it.id ==
                    "real_estate"
                ) {
                    it.copy(countsAsInvestment = true)
                } else {
                    it
                }
            }
        val withApartment = PortfolioFixtureA.ledger(categories = real)

        assertTrue(PortfolioFlows.between(ledger, q1, q2).flows.isEmpty())
        assertEquals(
            listOf(listOf("2026-10-20", "100000000", "IN", "apartment")),
            PortfolioFlows.between(withApartment, q1, q2).flows.map { it.summary() },
        )
    }

    @Test
    fun flowsComeOldestFirstWhateverTheirKind() {
        val dates = PortfolioFlows.between(ledger, LocalDate.MIN, q3).flows.map { it.date }

        assertEquals(dates.sorted(), dates)
    }

    @Test
    fun everythingFromTheStartEqualsTheSumOfThePeriods() {
        assertEquals(
            PortfolioFlows.between(ledger, LocalDate.MIN, q3).deposits,
            PortfolioFlows.between(ledger, LocalDate.MIN, q1).deposits +
                PortfolioFlows.between(ledger, q1, q2).deposits +
                PortfolioFlows.between(ledger, q2, q3).deposits,
        )
    }
}
