package com.aha.wealth.presentation.history.report

import androidx.lifecycle.SavedStateHandle
import com.aha.wealth.domain.analytics.GainResult
import com.aha.wealth.domain.analytics.ObserveGainUseCase
import com.aha.wealth.domain.analytics.ObserveUpdateDaysUseCase
import com.aha.wealth.domain.analytics.PeriodChoice
import com.aha.wealth.domain.analytics.PeriodGap
import com.aha.wealth.domain.analytics.PeriodResolution
import com.aha.wealth.domain.asset.ObserveAssetsUseCase
import com.aha.wealth.domain.asset.fixedAssetClock
import com.aha.wealth.domain.asset.testPlatform
import com.aha.wealth.domain.asset.testToday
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
            ObserveGainUseCase(ledger, fixedAssetClock, testZone, dispatcher),
            ObserveUpdateDaysUseCase(seeded.quickUpdates),
            ObserveCashFlowReportUseCase(ledger, fixedAssetClock, testZone, dispatcher),
            ObserveCostValueReportUseCase(observeAssets, dispatcher),
            fixedAssetClock,
            testZone,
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

    private fun date(text: String) = LocalDate.parse(text)

    private suspend fun ReportsViewModel.draft(matching: (CustomPeriodDraft) -> Boolean = { true }) =
        uiState.first { it.customPeriod?.let(matching) == true }.customPeriod!!

    @Test
    fun theCustomSheetOpensOnTheDaysOfThePeriodInUse() =
        runTest(mainDispatcherRule.dispatcher) {
            seeded.saveQuickUpdates()
            val viewModel = viewModel()
            viewModel.gainOf(PeriodChoice.LastUpdate)

            viewModel.openCustomPeriod()

            val draft = viewModel.draft()
            assertEquals(date("2026-11-10") to date("2026-12-10"), draft.from to draft.to)
            assertEquals(testToday, draft.today)
            assertEquals(2, (draft.resolution as PeriodResolution.Resolved).period.updateCount)
        }

    @Test
    fun twoDaysInTheSameUpdateAreErrorE2AndCannotBeApplied() =
        runTest(mainDispatcherRule.dispatcher) {
            seeded.saveQuickUpdates()
            val viewModel = viewModel()
            viewModel.gainOf(PeriodChoice.LastUpdate)
            viewModel.openCustomPeriod()

            viewModel.onCustomFromChange(date("2026-11-15"))
            viewModel.onCustomToChange(date("2026-12-05"))
            val draft = viewModel.draft { it.from == date("2026-11-15") && it.to == date("2026-12-05") }
            viewModel.applyCustomPeriod()

            assertEquals(PeriodResolution.Unresolved(PeriodGap.SingleUpdate(date("2026-11-10"))), draft.resolution)
            assertEquals(PeriodChoice.LastUpdate, viewModel.uiState.value.analysisPeriod)
            assertEquals(draft, viewModel.uiState.value.customPeriod)
        }

    @Test
    fun movingTheStartBackBeforeTheFirstUpdateShowsACutPreviewAndApplyingSetsTheCustomPeriod() =
        runTest(mainDispatcherRule.dispatcher) {
            seeded.saveQuickUpdates()
            val viewModel = viewModel()
            viewModel.gainOf(PeriodChoice.LastUpdate)
            viewModel.openCustomPeriod()
            viewModel.onCustomFromChange(date("2026-11-15"))
            viewModel.onCustomToChange(date("2026-12-05"))
            viewModel.draft { it.from == date("2026-11-15") && it.to == date("2026-12-05") }

            viewModel.onCustomFromChange(date("2026-10-01"))
            val preview =
                (
                    viewModel
                        .draft {
                            it.from ==
                                date(
                                    "2026-10-01",
                                )
                        }.resolution as PeriodResolution.Resolved
                ).period
            viewModel.applyCustomPeriod()

            assertEquals(
                listOf(date("2026-10-10"), date("2026-11-10"), 2, true),
                listOf(preview.start, preview.end, preview.updateCount, preview.truncated),
            )
            val custom = PeriodChoice.Custom(date("2026-10-01"), date("2026-12-05"))
            assertEquals(BigDecimal("3400000"), viewModel.gainOf(custom))
            assertEquals(null, viewModel.uiState.value.customPeriod)
        }

    @Test
    fun anEndBeforeTheFirstUpdateIsErrorE1() =
        runTest(mainDispatcherRule.dispatcher) {
            seeded.saveQuickUpdates()
            val viewModel = viewModel()
            viewModel.gainOf(PeriodChoice.LastUpdate)
            viewModel.openCustomPeriod()

            viewModel.onCustomToChange(date("2026-10-05"))

            val draft = viewModel.draft { it.to == date("2026-10-05") }
            assertEquals(PeriodResolution.Unresolved(PeriodGap.BeforeFirstUpdate(date("2026-10-05"))), draft.resolution)
        }

    @Test
    fun anEndBeforeTheStartDragsTheStartWithIt() =
        runTest(mainDispatcherRule.dispatcher) {
            seeded.saveQuickUpdates()
            val viewModel = viewModel()
            viewModel.gainOf(PeriodChoice.LastUpdate)
            viewModel.openCustomPeriod()

            viewModel.onCustomToChange(date("2026-11-01"))

            val draft = viewModel.draft { it.to == date("2026-11-01") }
            assertEquals(date("2026-11-01"), draft.from)
        }

    @Test
    fun cancelingTheSheetKeepsThePeriod() =
        runTest(mainDispatcherRule.dispatcher) {
            seeded.saveQuickUpdates()
            val viewModel = viewModel()
            viewModel.gainOf(PeriodChoice.LastUpdate)
            viewModel.openCustomPeriod()
            viewModel.draft()

            viewModel.dismissCustomPeriod()

            assertEquals(null, viewModel.uiState.first { it.customPeriod == null }.customPeriod)
            assertEquals(PeriodChoice.LastUpdate, viewModel.uiState.value.analysisPeriod)
        }

    @Test
    fun withoutAQuickUpdateTheSheetOpensOnTodayWithErrorE1() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = viewModel()
            viewModel.uiState.first { it.gain != null }

            viewModel.openCustomPeriod()

            val draft = viewModel.draft()
            assertEquals(testToday to testToday, draft.from to draft.to)
            assertEquals(PeriodResolution.Unresolved(PeriodGap.NoUpdates), draft.resolution)
        }
}
