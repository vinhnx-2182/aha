package com.aha.wealth.domain.analytics

import app.cash.turbine.test
import com.aha.wealth.domain.asset.Valuation
import com.aha.wealth.domain.asset.ValuationSource
import com.aha.wealth.domain.portfolio.ObservePortfolioLedgerUseCase
import com.aha.wealth.domain.portfolio.PortfolioFixtureA
import com.aha.wealth.domain.transaction.TransactionStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

/** GS5: the gain follows the period and every change of the data behind it. */
class ObserveGainUseCaseTest {
    private val seeded = PortfolioFixtureA.seed()

    private fun TestScope.useCase() =
        ObserveGainUseCase(
            ObservePortfolioLedgerUseCase(
                seeded.categories,
                seeded.assets,
                seeded.transactions,
                seeded.quickUpdates,
                PortfolioFixtureA.zone,
                StandardTestDispatcher(testScheduler),
            ),
            clockOn(PortfolioFixtureA.today, PortfolioFixtureA.zone),
            PortfolioFixtureA.zone,
            StandardTestDispatcher(testScheduler),
        )

    private fun GainResult.gain() = (this as GainResult.Available).gain

    @Test
    fun theGainOfTheChosenPeriodIsEmitted() =
        runTest {
            seeded.saveQuickUpdates()

            useCase()(flowOf(PeriodChoice.LastUpdate)).test {
                assertEquals(BigDecimal("5500000"), awaitItem().gain())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun changingThePeriodEmitsTheGainOfTheNewOne() =
        runTest {
            seeded.saveQuickUpdates()
            val choice = MutableStateFlow<PeriodChoice>(PeriodChoice.LastUpdate)

            useCase()(choice).test {
                assertEquals(BigDecimal("5500000"), awaitItem().gain())

                choice.value = PeriodChoice.All

                assertEquals(BigDecimal("8900000"), awaitItem().gain())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun cancelingTheNovemberDepositEmitsTheGainAgain() =
        runTest {
            seeded.saveQuickUpdates()

            useCase()(flowOf(PeriodChoice.LastUpdate)).test {
                assertEquals(BigDecimal("5500000"), awaitItem().gain())

                seeded.transactions.update(
                    PortfolioFixtureA.transactions
                        .first { it.id == "tx-fund" }
                        .copy(status = TransactionStatus.CANCELED, canceledAt = 2L),
                    assetCostBasis = BigDecimal("45000000"),
                )

                val result = awaitItem() as GainResult.Available
                assertEquals(BigDecimal("8000000"), result.net)
                assertEquals(BigDecimal("10500000"), result.gain)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun switchingAGroupOutOfThePortfolioEmitsTheGainAgain() =
        runTest {
            seeded.saveQuickUpdates()

            useCase()(flowOf(PeriodChoice.LastUpdate)).test {
                assertEquals(BigDecimal("5500000"), awaitItem().gain())

                seeded.categories.update(seeded.categories.get("fund")!!.copy(countsAsInvestment = false))

                assertEquals(BigDecimal("2500000"), awaitItem().gain())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun aNewGoldValuationOnTheLastUpdateDayClearsTheStaleItem() =
        runTest {
            seeded.saveQuickUpdates()

            useCase()(flowOf(PeriodChoice.LastUpdate)).test {
                assertEquals(
                    1,
                    awaitItem()
                        .dataStatus.staleAtEnd!!
                        .assets.size,
                )

                seeded.assets.addValuation(
                    Valuation(
                        id = "gold-10-12",
                        assetId = "gold",
                        valuationDate = PortfolioFixtureA.q3,
                        quantity = BigDecimal("0.5"),
                        unitPrice = BigDecimal("122000000"),
                        value = BigDecimal("61000000"),
                        currency = "VND",
                        source = ValuationSource.MANUAL,
                        createdAt = 99L,
                        quickUpdateId = null,
                    ),
                    null,
                )

                assertNull(awaitItem().dataStatus.staleAtEnd)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun withoutQuickUpdatesOnlyTheCostBasisAndTheGroupsOutsideAreReported() =
        runTest {
            useCase()(flowOf(PeriodChoice.LastUpdate)).test {
                val status = awaitItem().dataStatus
                assertNull(status.staleAtEnd)
                assertEquals(PeriodGap.NoUpdates, status.gap)
                assertEquals(3, status.withoutCost.size)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun withoutQuickUpdatesTheGainIsUnavailable() =
        runTest {
            useCase()(flowOf(PeriodChoice.LastUpdate)).test {
                assertEquals(PeriodGap.NoUpdates, (awaitItem() as GainResult.Unavailable).gap)
                cancelAndIgnoreRemainingEvents()
            }
        }
}
