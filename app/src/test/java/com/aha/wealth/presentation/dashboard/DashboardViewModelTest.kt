package com.aha.wealth.presentation.dashboard

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.aha.wealth.domain.analytics.GainResult
import com.aha.wealth.domain.analytics.ObserveInvestmentSummaryUseCase
import com.aha.wealth.domain.analytics.PeriodGap
import com.aha.wealth.domain.asset.DefaultAssetCategories
import com.aha.wealth.domain.asset.InMemoryAssetCategoryRepository
import com.aha.wealth.domain.asset.InMemoryAssetRepository
import com.aha.wealth.domain.asset.ObserveAssetsUseCase
import com.aha.wealth.domain.asset.fixedAssetClock
import com.aha.wealth.domain.asset.testZone
import com.aha.wealth.domain.dashboard.DashboardSample
import com.aha.wealth.domain.dashboard.ObserveChangeBaselineUseCase
import com.aha.wealth.domain.dashboard.ObserveDashboardUseCase
import com.aha.wealth.domain.goal.GoalAllocation
import com.aha.wealth.domain.goal.InMemoryGoalRepository
import com.aha.wealth.domain.goal.ObserveGoalSharesUseCase
import com.aha.wealth.domain.goal.storedGoal
import com.aha.wealth.domain.history.HistoryPeriod
import com.aha.wealth.domain.history.MonthlyPoint
import com.aha.wealth.domain.history.ObserveWealthHistoryUseCase
import com.aha.wealth.domain.platform.InMemoryPlatformRepository
import com.aha.wealth.domain.portfolio.ObservePortfolioLedgerUseCase
import com.aha.wealth.domain.quickupdate.InMemoryQuickUpdateRepository
import com.aha.wealth.domain.settings.InMemoryAppSettingsRepository
import com.aha.wealth.domain.transaction.InMemoryTransactionRepository
import com.aha.wealth.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.math.BigDecimal
import java.time.YearMonth

class DashboardViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun viewModelOver(
        assets: InMemoryAssetRepository,
        handle: SavedStateHandle = SavedStateHandle(),
        settings: InMemoryAppSettingsRepository = InMemoryAppSettingsRepository(),
        goals: InMemoryGoalRepository = InMemoryGoalRepository(),
    ): DashboardViewModel {
        val platforms = InMemoryPlatformRepository(DashboardSample.platforms)
        val categories = InMemoryAssetCategoryRepository(DefaultAssetCategories.all)
        val observeAssets =
            ObserveAssetsUseCase(
                assets,
                platforms,
                categories,
                fixedAssetClock,
                testZone,
            )
        val quickUpdates = InMemoryQuickUpdateRepository(assets)
        val baseline = ObserveChangeBaselineUseCase(quickUpdates, assets, testZone)
        return DashboardViewModel(
            handle,
            ObserveDashboardUseCase(observeAssets, platforms, baseline, mainDispatcherRule.dispatcher),
            ObserveWealthHistoryUseCase(assets, fixedAssetClock, testZone, mainDispatcherRule.dispatcher),
            ObserveGoalSharesUseCase(goals, observeAssets, mainDispatcherRule.dispatcher),
            ObserveInvestmentSummaryUseCase(
                ObservePortfolioLedgerUseCase(
                    categories,
                    assets,
                    InMemoryTransactionRepository(assets),
                    quickUpdates,
                    testZone,
                    mainDispatcherRule.dispatcher,
                ),
                fixedAssetClock,
                testZone,
                mainDispatcherRule.dispatcher,
            ),
            settings,
        )
    }

    @Test
    fun theEyeButtonSavesTheHideSetting() =
        runTest {
            val settings = InMemoryAppSettingsRepository()
            val viewModel = viewModelOver(InMemoryAssetRepository(), settings = settings)

            viewModel.setHideAmounts(true)
            assertTrue(settings.hideAmounts.value)

            viewModel.setHideAmounts(false)
            assertFalse(settings.hideAmounts.value)
        }

    @Test
    fun loadsThenShowsTheTotalWithoutPassingThroughTheEmptyState() =
        runTest {
            val viewModel = viewModelOver(InMemoryAssetRepository(DashboardSample.assets, DashboardSample.valuations))

            assertEquals(DashboardUiState.Loading, viewModel.uiState.value)
            viewModel.uiState.test {
                val first = awaitItem()
                val content = if (first == DashboardUiState.Loading) awaitItem() else first

                assertEquals(BigDecimal("315000000"), (content as DashboardUiState.Content).dashboard.total)
            }
        }

    @Test
    fun noAssetIsEmptyAndTheFirstAddedAssetBringsTheTotal() =
        runTest {
            val assets = InMemoryAssetRepository()
            val viewModel = viewModelOver(assets)

            viewModel.uiState.test {
                assertEquals(DashboardUiState.Empty(stoppedOnly = false), awaitUntilLoaded())

                assets.create(DashboardSample.saving, DashboardSample.valuations.first())

                // The goal shares follow the same write, so the total may come in more than one emission.
                awaitContent { it.dashboard.total == BigDecimal("200000000") }
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun onlyStoppedAssetsSaySo() =
        runTest {
            val stopped = DashboardSample.stopped(DashboardSample.saving, 1L)
            val viewModel = viewModelOver(InMemoryAssetRepository(listOf(stopped), DashboardSample.valuations))

            viewModel.uiState.test {
                assertEquals(DashboardUiState.Empty(stoppedOnly = true), awaitUntilLoaded())
            }
        }

    @Test
    fun theGroupTabComesFirstAndAPickedTabOutlivesTheViewModel() =
        runTest {
            val handle = SavedStateHandle()
            val assets = InMemoryAssetRepository(DashboardSample.assets, DashboardSample.valuations)
            val viewModel = viewModelOver(assets, handle)

            viewModel.uiState.test {
                assertEquals(AllocationTab.CATEGORY, (awaitUntilLoaded() as DashboardUiState.Content).tab)

                viewModel.selectTab(AllocationTab.PLATFORM)

                assertEquals(AllocationTab.PLATFORM, (awaitItem() as DashboardUiState.Content).tab)
            }
            viewModelOver(assets, handle).uiState.test {
                assertEquals(AllocationTab.PLATFORM, (awaitUntilLoaded() as DashboardUiState.Content).tab)
            }
        }

    @Test
    fun oneYearComesFirstAndAPickedPeriodOutlivesTheViewModel() =
        runTest {
            val handle = SavedStateHandle()
            val assets = InMemoryAssetRepository(DashboardSample.assets, DashboardSample.valuations)
            val viewModel = viewModelOver(assets, handle)

            viewModel.uiState.test {
                assertEquals(HistoryPeriod.ONE_YEAR, (awaitUntilLoaded() as DashboardUiState.Content).period)

                viewModel.selectPeriod(HistoryPeriod.ALL)

                assertEquals(HistoryPeriod.ALL, (awaitItem() as DashboardUiState.Content).period)
            }
            viewModelOver(assets, handle).uiState.test {
                assertEquals(HistoryPeriod.ALL, (awaitUntilLoaded() as DashboardUiState.Content).period)
            }
        }

    @Test
    fun theHistoryEndsAtTheTotalAndFollowsANewValuation() =
        runTest {
            val assets = InMemoryAssetRepository(DashboardSample.assets, DashboardSample.valuations)
            val viewModel = viewModelOver(assets)

            viewModel.uiState.test {
                // F-010 W5: the last point is S0's total; the sample's valuations are all in December 2026.
                val first = awaitContent { it.history.isNotEmpty() }
                assertEquals(listOf(MonthlyPoint(YearMonth.of(2026, 12), BigDecimal("315000000"))), first.history)

                assets.addValuation(DashboardSample.valuation("e1-2", "e1", DashboardSample.day(6), "20000000"))

                val next =
                    awaitContent {
                        it.dashboard.total == BigDecimal("320000000") &&
                            it.history.last().value == it.dashboard.total
                    }
                assertEquals(BigDecimal("320000000"), next.history.single().value)
                cancelAndIgnoreRemainingEvents()
            }
        }

    private suspend fun app.cash.turbine.ReceiveTurbine<DashboardUiState>.awaitContent(
        done: (DashboardUiState.Content) -> Boolean,
    ): DashboardUiState.Content {
        var item = awaitItem()
        while (item !is DashboardUiState.Content || !done(item)) item = awaitItem()
        return item
    }

    private suspend fun app.cash.turbine.ReceiveTurbine<DashboardUiState>.awaitUntilLoaded(): DashboardUiState {
        var item = awaitItem()
        while (item == DashboardUiState.Loading) item = awaitItem()
        return item
    }

    @Test
    fun theGoalTabGetsEveryGoalHoldingSomethingAndTheRest() =
        runTest {
            val assets = InMemoryAssetRepository(DashboardSample.assets, DashboardSample.valuations)
            val goals = InMemoryGoalRepository(listOf(storedGoal()), listOf(GoalAllocation("emergency", "fpt", 100)))
            val viewModel = viewModelOver(assets, goals = goals)

            viewModel.uiState.test {
                val shares = checkNotNull((awaitUntilLoaded() as DashboardUiState.Content).goalShares)
                assertEquals(listOf("emergency"), shares.goals.map { it.goal.id })
                assertEquals(
                    BigDecimal("85000000"),
                    shares.goals
                        .single()
                        .progress.held,
                )
            }
        }

    @Test
    fun theInvestmentCardHasNoFigureWhileThereIsNoQuickUpdate() =
        runTest {
            val viewModel = viewModelOver(InMemoryAssetRepository(DashboardSample.assets, DashboardSample.valuations))

            viewModel.uiState.test {
                val content = awaitUntilLoaded() as DashboardUiState.Content

                assertEquals(PeriodGap.NoUpdates, (content.investment as GainResult.Unavailable).gap)
            }
        }
}
