package com.aha.wealth.presentation.dashboard

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aha.wealth.domain.analytics.GainResult
import com.aha.wealth.domain.analytics.ObserveInvestmentSummaryUseCase
import com.aha.wealth.domain.dashboard.Dashboard
import com.aha.wealth.domain.dashboard.ObserveDashboardUseCase
import com.aha.wealth.domain.goal.GoalShares
import com.aha.wealth.domain.goal.ObserveGoalSharesUseCase
import com.aha.wealth.domain.history.HistoryPeriod
import com.aha.wealth.domain.history.MonthlyPoint
import com.aha.wealth.domain.history.ObserveWealthHistoryUseCase
import com.aha.wealth.domain.settings.AppSettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface DashboardUiState {
    /** The first numbers have not come yet: S0 shows nothing, so the empty state never flashes. */
    data object Loading : DashboardUiState

    data class Empty(
        val stoppedOnly: Boolean,
    ) : DashboardUiState

    data class Content(
        val dashboard: Dashboard,
        val tab: AllocationTab = AllocationTab.CATEGORY,
        /** F-010: the monthly totals, and the period the history card shows. */
        val history: List<MonthlyPoint> = emptyList(),
        val period: HistoryPeriod = HistoryPeriod.DEFAULT,
        /** F-011: the "Mục tiêu" tab. */
        val goalShares: GoalShares? = null,
        /** F-102: the "Phần đầu tư" card's figure; null hides the card (no tracked portfolio asset). */
        val investment: GainResult? = null,
    ) : DashboardUiState
}

/** The tabs of the allocation card; the picked one survives leaving S0, not reopening the app. */
enum class AllocationTab { CATEGORY, PLATFORM, GOAL }

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    observeDashboard: ObserveDashboardUseCase,
    observeHistory: ObserveWealthHistoryUseCase,
    observeGoalShares: ObserveGoalSharesUseCase,
    observeInvestment: ObserveInvestmentSummaryUseCase,
    private val settings: AppSettingsRepository,
) : ViewModel() {
    val uiState: StateFlow<DashboardUiState> =
        combine(
            observeDashboard(),
            savedStateHandle.getStateFlow(TAB_KEY, AllocationTab.CATEGORY),
            observeHistory(),
            savedStateHandle.getStateFlow(PERIOD_KEY, HistoryPeriod.DEFAULT),
            combine(observeGoalShares(), observeInvestment(), ::Pair),
        ) { dashboard, tab, history, period, (goalShares, investment) ->
            if (dashboard.isEmpty) {
                DashboardUiState.Empty(dashboard.hasStoppedOnly)
            } else {
                DashboardUiState.Content(dashboard, tab, history, period, goalShares, investment)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardUiState.Loading)

    /** F-009: the eye button; every screen follows through the one setting (H1). */
    fun setHideAmounts(hide: Boolean) {
        viewModelScope.launch { settings.setHideAmounts(hide) }
    }

    fun selectTab(tab: AllocationTab) {
        savedStateHandle[TAB_KEY] = tab
    }

    /** F-010: kept while S0 is left and come back to, not when the app is reopened. */
    fun selectPeriod(period: HistoryPeriod) {
        savedStateHandle[PERIOD_KEY] = period
    }

    private companion object {
        const val TAB_KEY = "allocationTab"
        const val PERIOD_KEY = "historyPeriod"
    }
}
