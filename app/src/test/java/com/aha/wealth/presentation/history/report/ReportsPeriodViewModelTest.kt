package com.aha.wealth.presentation.history.report

import androidx.lifecycle.SavedStateHandle
import com.aha.wealth.domain.analytics.GainResult
import com.aha.wealth.domain.analytics.ObserveGainUseCase
import com.aha.wealth.domain.analytics.PeriodChoice
import com.aha.wealth.domain.asset.ObserveAssetsUseCase
import com.aha.wealth.domain.asset.fixedAssetClock
import com.aha.wealth.domain.asset.testPlatform
import com.aha.wealth.domain.asset.testZone
import com.aha.wealth.domain.platform.InMemoryPlatformRepository
import com.aha.wealth.domain.portfolio.ObservePortfolioLedgerUseCase
import com.aha.wealth.domain.portfolio.PortfolioFixtureA
import com.aha.wealth.domain.report.ObserveCashFlowReportUseCase
import com.aha.wealth.domain.report.ObserveCostValueReportUseCase
import com.aha.wealth.testing.MainDispatcherRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

/** PD7 on sample data A: the period lives in the saved state, and "Lần trước" is where it starts. */
class ReportsPeriodViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val seeded = PortfolioFixtureA.seed()

    private fun viewModel(savedState: SavedStateHandle = SavedStateHandle()): ReportsViewModel {
        val dispatcher = mainDispatcherRule.dispatcher
        val ledger =
            ObservePortfolioLedgerUseCase(
                seeded.categories,
                seeded.assets,
                seeded.transactions,
                seeded.quickUpdates,
                PortfolioFixtureA.zone,
                dispatcher,
            )
        val observeAssets =
            ObserveAssetsUseCase(
                seeded.assets,
                InMemoryPlatformRepository(listOf(testPlatform())),
                seeded.categories,
                fixedAssetClock,
                testZone,
            )
        return ReportsViewModel(
            savedState,
            ObserveGainUseCase(ledger, dispatcher),
            ObserveCashFlowReportUseCase(ledger, fixedAssetClock, testZone, dispatcher),
            ObserveCostValueReportUseCase(observeAssets, dispatcher),
        )
    }

    private suspend fun ReportsViewModel.gainOf(choice: PeriodChoice): BigDecimal {
        // The chip moves at once; the figures follow when the ledger has been worked out for that period.
        val gain = uiState.first { (it.gain as? GainResult.Available)?.period?.choice == choice }.gain
        return (gain as GainResult.Available).gain
    }

    @Test
    fun itOpensOnTheLastUpdate() =
        runTest(mainDispatcherRule.dispatcher) {
            seeded.saveQuickUpdates()

            val viewModel = viewModel()

            assertEquals(BigDecimal("5500000"), viewModel.gainOf(PeriodChoice.LastUpdate))
        }

    @Test
    fun changingThePeriodChangesTheGain() =
        runTest(mainDispatcherRule.dispatcher) {
            seeded.saveQuickUpdates()
            val viewModel = viewModel()
            viewModel.gainOf(PeriodChoice.LastUpdate)

            viewModel.onAnalysisPeriodChange(PeriodChoice.All)

            assertEquals(BigDecimal("8900000"), viewModel.gainOf(PeriodChoice.All))
        }

    @Test
    fun thePeriodSurvivesRecreationThroughTheSavedState() =
        runTest(mainDispatcherRule.dispatcher) {
            seeded.saveQuickUpdates()
            val savedState = SavedStateHandle()
            val custom = PeriodChoice.Custom(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 11, 30))
            viewModel(savedState).onAnalysisPeriodChange(custom)

            val recreated = viewModel(savedState)

            assertEquals(BigDecimal("3400000"), recreated.gainOf(custom))
        }

    @Test
    fun resettingGoesBackToTheLastUpdate() =
        runTest(mainDispatcherRule.dispatcher) {
            seeded.saveQuickUpdates()
            val viewModel = viewModel()
            viewModel.onAnalysisPeriodChange(PeriodChoice.Months(6))
            viewModel.gainOf(PeriodChoice.Months(6))

            viewModel.resetToLastUpdate()

            assertEquals(BigDecimal("5500000"), viewModel.gainOf(PeriodChoice.LastUpdate))
        }

    @Test
    fun withoutAQuickUpdateTheGainHasNoFigure() =
        runTest(mainDispatcherRule.dispatcher) {
            val state = viewModel().uiState.first { it.gain != null }

            assertEquals(true, state.gain is GainResult.Unavailable)
        }
}
