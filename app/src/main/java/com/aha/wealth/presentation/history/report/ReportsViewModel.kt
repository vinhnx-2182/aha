package com.aha.wealth.presentation.history.report

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aha.wealth.domain.analytics.GainResult
import com.aha.wealth.domain.analytics.ObserveGainUseCase
import com.aha.wealth.domain.analytics.PeriodChoice
import com.aha.wealth.domain.report.CashFlowReport
import com.aha.wealth.domain.report.CostValueReport
import com.aha.wealth.domain.report.ObserveCashFlowReportUseCase
import com.aha.wealth.domain.report.ObserveCostValueReportUseCase
import com.aha.wealth.domain.report.ReportPeriod
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

private const val ANALYSIS_PERIOD_KEY = "analysisPeriod"

/** H-S2; a null report or [gain] is still loading. */
data class ReportsUiState(
    val cashFlow: CashFlowReport? = null,
    val costValue: CostValueReport? = null,
    val analysisPeriod: PeriodChoice = PeriodChoice.LastUpdate,
    val gain: GainResult? = null,
)

/** H-S2: the analysis period and what it earned, the cash flow of the chosen 6 or 12 months, and cost against value. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ReportsViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    observeGain: ObserveGainUseCase,
    private val observeCashFlow: ObserveCashFlowReportUseCase,
    private val observeCostValue: ObserveCostValueReportUseCase,
) : ViewModel() {
    private val period = MutableStateFlow(ReportPeriod.SIX_MONTHS)

    private val analysisPeriod =
        savedStateHandle
            .getStateFlow(ANALYSIS_PERIOD_KEY, PeriodChoice.LastUpdate.encode())
            .map(::decodePeriodChoice)

    val uiState: StateFlow<ReportsUiState> =
        combine(
            period.flatMapLatest { observeCashFlow(it) },
            observeCostValue(),
            analysisPeriod,
            observeGain(analysisPeriod),
        ) { cashFlow, costValue, choice, gain ->
            ReportsUiState(cashFlow, costValue, choice, gain)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReportsUiState())

    fun onPeriodChange(period: ReportPeriod) {
        this.period.value = period
    }

    fun onAnalysisPeriodChange(choice: PeriodChoice) {
        savedStateHandle[ANALYSIS_PERIOD_KEY] = choice.encode()
    }

    /** PD7: every time S-202 opens from S-201 the period starts again on "Lần trước". */
    fun resetToLastUpdate() = onAnalysisPeriodChange(PeriodChoice.LastUpdate)
}
