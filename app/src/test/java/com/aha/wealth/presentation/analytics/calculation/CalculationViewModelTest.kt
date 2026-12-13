package com.aha.wealth.presentation.analytics.calculation

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.aha.wealth.core.navigation.AnalyticsRoutes
import com.aha.wealth.domain.analytics.GainResult
import com.aha.wealth.domain.analytics.ObserveFlowLinesUseCase
import com.aha.wealth.domain.analytics.ObserveGainUseCase
import com.aha.wealth.domain.analytics.PeriodGap
import com.aha.wealth.domain.asset.fixedAssetClock
import com.aha.wealth.domain.asset.testPlatform
import com.aha.wealth.domain.asset.testZone
import com.aha.wealth.domain.platform.InMemoryPlatformRepository
import com.aha.wealth.domain.portfolio.ObservePortfolioLedgerUseCase
import com.aha.wealth.domain.portfolio.PortfolioFixtureA
import com.aha.wealth.domain.transaction.CancelTransactionUseCase
import com.aha.wealth.domain.transaction.ObserveTransactionRowUseCase
import com.aha.wealth.domain.transaction.TransactionStatus
import com.aha.wealth.testing.MainDispatcherRule
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

/** S-203 reads the two days from the route and shows what the gain worked out over them, live. */
class CalculationViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val fixture = PortfolioFixtureA
    private val seeded = fixture.seed()

    private fun viewModel(
        start: LocalDate,
        end: LocalDate,
    ): CalculationViewModel {
        val dispatcher = mainDispatcherRule.dispatcher
        val ledger =
            ObservePortfolioLedgerUseCase(
                seeded.categories,
                seeded.assets,
                seeded.transactions,
                seeded.quickUpdates,
                fixture.zone,
                dispatcher,
            )
        val handle =
            SavedStateHandle(
                mapOf(AnalyticsRoutes.ARG_START to start.toEpochDay(), AnalyticsRoutes.ARG_END to end.toEpochDay()),
            )
        val platforms = InMemoryPlatformRepository(listOf(testPlatform()))
        return CalculationViewModel(
            handle,
            ObserveGainUseCase(ledger, fixedAssetClock, testZone, dispatcher),
            ObserveFlowLinesUseCase(seeded.assets, seeded.transactions, dispatcher),
            ObserveTransactionRowUseCase(seeded.transactions, seeded.assets, platforms, seeded.categories, dispatcher),
            CancelTransactionUseCase(seeded.assets, seeded.transactions, fixedAssetClock),
        )
    }

    @Test
    fun itIsLoadingUntilTheGainIsWorkedOut() =
        runTest {
            seeded.saveQuickUpdates()

            viewModel(fixture.q2, fixture.q3).gain.test {
                assertEquals(null, awaitItem())
                val gain = awaitItem() as GainResult.Available
                assertEquals(BigDecimal("5500000"), gain.gain)
                assertEquals(fixture.q2, gain.period.start)
                assertEquals(fixture.q3, gain.period.end)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun cancelingADepositWhileTheScreenIsOpenWorksTheGainOutAgain() =
        runTest {
            seeded.saveQuickUpdates()

            viewModel(fixture.q2, fixture.q3).gain.test {
                assertEquals(null, awaitItem())
                assertEquals(BigDecimal("5500000"), (awaitItem() as GainResult.Available).gain)

                seeded.transactions.update(
                    fixture.transactions
                        .first { it.id == "tx-fund" }
                        .copy(status = TransactionStatus.CANCELED, canceledAt = 2L),
                    assetCostBasis = BigDecimal("45000000"),
                )

                assertEquals(BigDecimal("10500000"), (awaitItem() as GainResult.Available).gain)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun withoutAnyQuickUpdateItIsUnavailable() =
        runTest {
            viewModel(fixture.q2, fixture.q3).gain.test {
                assertEquals(null, awaitItem())
                val gain = awaitItem() as GainResult.Unavailable
                assertTrue(gain.gap is PeriodGap)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun theFlowsOfThePeriodComeWithTheNamesOfTheirAssets() =
        runTest {
            seeded.saveQuickUpdates()

            viewModel(fixture.q2, fixture.q3).flowLines.test {
                assertEquals(null, awaitItem())
                assertEquals(
                    listOf("Quỹ mở C", "Sổ tiết kiệm B", "Sổ tiết kiệm D", "Sổ tiết kiệm A"),
                    awaitItem()?.map { it.assetName },
                )
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun aTransactionIsOpenedUntilItIsClosed() =
        runTest {
            seeded.saveQuickUpdates()
            val viewModel = viewModel(fixture.q2, fixture.q3)

            viewModel.openTransaction.test {
                assertEquals(null, awaitItem())

                viewModel.onOpenTransaction("tx-fund")
                assertEquals("Quỹ mở C", awaitItem()?.assetName)

                viewModel.onCloseTransaction()
                assertEquals(null, awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun cancelingTheOpenTransactionClosesItAndLowersWhatWasPutIn() =
        runTest {
            seeded.saveQuickUpdates()
            val viewModel = viewModel(fixture.q2, fixture.q3)

            viewModel.gain.test {
                assertEquals(null, awaitItem())
                assertEquals(BigDecimal("5500000"), (awaitItem() as GainResult.Available).gain)

                viewModel.onOpenTransaction("tx-fund")
                viewModel.onCancelTransaction("tx-fund")

                val gain = awaitItem() as GainResult.Available
                assertEquals(BigDecimal("8000000"), gain.net)
                assertEquals(BigDecimal("10500000"), gain.gain)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun cancelingTheOpenTransactionClosesItsSheet() =
        runTest {
            seeded.saveQuickUpdates()
            val viewModel = viewModel(fixture.q2, fixture.q3)

            viewModel.openTransaction.test {
                assertEquals(null, awaitItem())
                viewModel.onOpenTransaction("tx-fund")
                assertEquals("Quỹ mở C", awaitItem()?.assetName)

                viewModel.onCancelTransaction("tx-fund")

                assertEquals(null, awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun aCancelIsFlaggedUntilTheMessageWasShown() =
        runTest {
            seeded.saveQuickUpdates()
            val viewModel = viewModel(fixture.q2, fixture.q3)

            viewModel.canceled.test {
                assertEquals(false, awaitItem())

                viewModel.onCancelTransaction("tx-fund")
                assertEquals(true, awaitItem())

                viewModel.onCanceledShown()
                assertEquals(false, awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun aCancelThatDoesNotGoThroughIsNotFlagged() =
        runTest {
            seeded.saveQuickUpdates()
            val viewModel = viewModel(fixture.q2, fixture.q3)

            viewModel.canceled.test {
                assertEquals(false, awaitItem())

                viewModel.onCancelTransaction("no-such-transaction")

                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
        }
}
