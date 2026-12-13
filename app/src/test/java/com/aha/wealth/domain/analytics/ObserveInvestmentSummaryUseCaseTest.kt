package com.aha.wealth.domain.analytics

import app.cash.turbine.test
import com.aha.wealth.domain.asset.AssetStatus
import com.aha.wealth.domain.asset.DefaultAssetCategories
import com.aha.wealth.domain.portfolio.ObservePortfolioLedgerUseCase
import com.aha.wealth.domain.portfolio.PortfolioFixtureA
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

/** S-201's card: the gain of the last update, only while the portfolio has an asset being tracked. */
class ObserveInvestmentSummaryUseCaseTest {
    private val seeded = PortfolioFixtureA.seed()

    private fun TestScope.useCase(): ObserveInvestmentSummaryUseCase {
        val dispatcher = StandardTestDispatcher(testScheduler)
        return ObserveInvestmentSummaryUseCase(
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

    @Test
    fun theCardCarriesTheGainOfTheLastUpdate() =
        runTest {
            seeded.saveQuickUpdates()

            useCase()().test {
                val gain = awaitItem() as GainResult.Available
                assertEquals(PeriodChoice.LastUpdate, gain.period.choice)
                assertEquals(BigDecimal("5500000"), gain.gain)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun withoutAQuickUpdateTheCardSaysThereIsNoFigureYet() =
        runTest {
            useCase()().test {
                assertEquals(PeriodGap.NoUpdates, (awaitItem() as GainResult.Unavailable).gap)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun theCardIsGoneWhenNoGroupCountsAsAnInvestment() =
        runTest {
            seeded.saveQuickUpdates()
            useCase()().test {
                awaitItem()

                DefaultAssetCategories.all.forEach {
                    seeded.categories.update(seeded.categories.get(it.id)!!.copy(countsAsInvestment = false))
                }

                // Each group switched off emits again, until the last one leaves no investment asset.
                var card: GainResult? = awaitItem()
                while (card != null) card = awaitItem()
                assertNull(card)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun theCardIsGoneWhenEveryAssetIsStopped() =
        runTest {
            seeded.saveQuickUpdates()
            PortfolioFixtureA.assets.forEach {
                seeded.assets.update(it.copy(status = AssetStatus.STOPPED, stoppedAt = 1L))
            }

            useCase()().test {
                assertNull(awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }
}
