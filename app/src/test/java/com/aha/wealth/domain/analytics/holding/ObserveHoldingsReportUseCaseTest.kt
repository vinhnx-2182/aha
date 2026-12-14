package com.aha.wealth.domain.analytics.holding

import app.cash.turbine.test
import com.aha.wealth.domain.analytics.clockOn
import com.aha.wealth.domain.asset.AssetStatus
import com.aha.wealth.domain.portfolio.ObservePortfolioLedgerUseCase
import com.aha.wealth.domain.portfolio.PortfolioFixtureA
import com.aha.wealth.domain.transaction.TransactionType
import com.aha.wealth.domain.transaction.testTransaction
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

/** HP10: S-209's report, again whenever the data changes. */
class ObserveHoldingsReportUseCaseTest {
    private val fixture = PortfolioFixtureA
    private val seeded = fixture.seed()

    private fun TestScope.useCase(): ObserveHoldingsReportUseCase {
        val dispatcher = StandardTestDispatcher(testScheduler)
        return ObserveHoldingsReportUseCase(
            ObservePortfolioLedgerUseCase(
                seeded.categories,
                seeded.assets,
                seeded.transactions,
                seeded.quickUpdates,
                fixture.zone,
                dispatcher,
            ),
            clockOn(fixture.today, fixture.zone),
            fixture.zone,
            dispatcher,
        )
    }

    @Test
    fun sampleAReadsThreeOfSix() =
        runTest {
            useCase()().test {
                val report = awaitItem()
                assertEquals(3 to 6, report.withCost to report.tracked)
                assertEquals(BigDecimal("11500000"), report.unrealized)
                assertEquals(listOf("deposit", "fund", "stock"), report.groups.map { it.category.id })
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun stoppingAnAssetThatSoldMovesItToTheStoppedSection() =
        runTest {
            // 50 of 150 ABC shares sold for 5.000.000 against 12.750.000 × 50 ÷ 150 = 4.250.000 of cost: +750.000.
            val sale =
                testTransaction(
                    TransactionType.SELL,
                    "5000000",
                    id = "abc-sale",
                    assetId = "abc",
                    date = fixture.today,
                    quantity = "50",
                    costDelta = "-4250000",
                )

            useCase()().test {
                assertNull(awaitItem().stopped)

                seeded.transactions.record(sale, BigDecimal("8500000"))
                var report = awaitItem()
                while (report.realized == null) report = awaitItem()
                assertEquals(listOf("deposit", "fund", "stock"), report.groups.map { it.category.id })

                val stopped =
                    fixture.abc.copy(
                        costBasis = BigDecimal("8500000"),
                        status = AssetStatus.STOPPED,
                        stoppedAt = 2L,
                    )
                seeded.assets.update(stopped)
                while (report.stopped == null) report = awaitItem()
                assertEquals(listOf("deposit", "fund"), report.groups.map { it.category.id })
                assertEquals(listOf("abc"), report.stopped!!.assets.map { it.assetId })
                assertEquals(BigDecimal("750000"), report.stopped!!.realized)
                assertEquals(BigDecimal("750000"), report.realized)
                assertEquals(2 to 5, report.withCost to report.tracked)
                cancelAndIgnoreRemainingEvents()
            }
        }
}
