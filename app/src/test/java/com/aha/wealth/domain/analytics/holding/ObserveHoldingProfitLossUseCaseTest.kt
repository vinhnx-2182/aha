package com.aha.wealth.domain.analytics.holding

import app.cash.turbine.test
import com.aha.wealth.domain.analytics.clockOn
import com.aha.wealth.domain.portfolio.ObservePortfolioLedgerUseCase
import com.aha.wealth.domain.portfolio.PortfolioFixtureA
import com.aha.wealth.domain.transaction.TransactionStatus
import com.aha.wealth.domain.transaction.TransactionType
import com.aha.wealth.domain.transaction.testTransaction
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

/** HP1 and HP10: S-208's figures for one asset, only inside the portfolio, again whenever the data changes. */
class ObserveHoldingProfitLossUseCaseTest {
    private val seeded = PortfolioFixtureA.seed()

    private fun TestScope.useCase(): ObserveHoldingProfitLossUseCase {
        val dispatcher = StandardTestDispatcher(testScheduler)
        return ObserveHoldingProfitLossUseCase(
            ObservePortfolioLedgerUseCase(
                seeded.categories,
                seeded.assets,
                seeded.transactions,
                seeded.quickUpdates,
                PortfolioFixtureA.zone,
                dispatcher,
            ),
            clockOn(PortfolioFixtureA.today, PortfolioFixtureA.zone),
            PortfolioFixtureA.zone,
            dispatcher,
        )
    }

    private suspend fun TestScope.first(assetId: String): HoldingProfitLoss? {
        var item: HoldingProfitLoss? = null
        useCase()(assetId).test {
            item = awaitItem()
            cancelAndIgnoreRemainingEvents()
        }
        return item
    }

    @Test
    fun aPortfolioAssetCarriesItsFigures() =
        runTest {
            val abc = first("abc")!!

            assertEquals(BigDecimal("1500000"), abc.unrealized)
            assertEquals(BigDecimal("11.8"), abc.percent)
            assertEquals(BigDecimal("85000"), abc.averageCost)
        }

    @Test
    fun anAssetOutsideThePortfolioOrUnknownHasNone() =
        runTest {
            assertNull(first("vcb-cash"))
            assertNull(first("apartment"))
            assertNull(first("missing"))
        }

    @Test
    fun aStoppedPortfolioAssetStillHasItsSection() =
        runTest {
            val savingsB = first("sav-b")!!

            assertNull(savingsB.unrealized)
            assertEquals(Realized(null, 0, null, 0), savingsB.realized)
        }

    @Test
    fun cancellingASaleEmitsAgainWithoutTheRealizedProfit() =
        runTest {
            // 50 of 150 ABC shares sold for 5.000.000 against 12.750.000 × 50 ÷ 150 = 4.250.000 of cost.
            val sale =
                testTransaction(
                    TransactionType.SELL,
                    "5000000",
                    id = "abc-sale",
                    assetId = "abc",
                    date = PortfolioFixtureA.today,
                    quantity = "50",
                    costDelta = "-4250000",
                )

            useCase()("abc").test {
                assertNull(awaitItem()!!.realized.amount)

                seeded.transactions.record(sale, BigDecimal("8500000"))
                var item = awaitItem()!!
                while (item.realized.amount == null) item = awaitItem()!!
                assertEquals(BigDecimal("750000"), item.realized.amount)

                seeded.transactions.update(sale.copy(status = TransactionStatus.CANCELED), BigDecimal("12750000"))
                while (item.realized.amount != null) item = awaitItem()!!
                assertEquals(Realized(null, 0, null, 0), item.realized)
                assertEquals(BigDecimal("1500000"), item.unrealized)
                cancelAndIgnoreRemainingEvents()
            }
        }
}
