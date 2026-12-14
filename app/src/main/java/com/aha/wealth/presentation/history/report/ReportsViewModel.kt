package com.aha.wealth.presentation.history.report

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aha.wealth.core.common.Clock
import com.aha.wealth.domain.analytics.GainResult
import com.aha.wealth.domain.analytics.ObserveGainUseCase
import com.aha.wealth.domain.analytics.ObserveUpdateDaysUseCase
import com.aha.wealth.domain.analytics.PeriodChoice
import com.aha.wealth.domain.analytics.PeriodResolution
import com.aha.wealth.domain.analytics.PeriodResolver
import com.aha.wealth.domain.analytics.holding.HoldingsReport
import com.aha.wealth.domain.analytics.holding.ObserveHoldingsReportUseCase
import com.aha.wealth.domain.report.CashFlowReport
import com.aha.wealth.domain.report.ObserveCashFlowReportUseCase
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
import kotlinx.coroutines.flow.update
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

private const val ANALYSIS_PERIOD_KEY = "analysisPeriod"

/** H-S2; a null report or [gain] is still loading, and a null [customPeriod] means S-204 is closed. */
data class ReportsUiState(
    val cashFlow: CashFlowReport? = null,
    val holdings: HoldingsReport? = null,
    val analysisPeriod: PeriodChoice = PeriodChoice.LastUpdate,
    val gain: GainResult? = null,
    val customPeriod: CustomPeriodDraft? = null,
)

/** S-202 and S-204: the analysis period and what it earned, the cash flow of 6 or 12 months, and S-209 (F-106). */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ReportsViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    observeGain: ObserveGainUseCase,
    observeUpdateDays: ObserveUpdateDaysUseCase,
    private val observeCashFlow: ObserveCashFlowReportUseCase,
    private val observeHoldings: ObserveHoldingsReportUseCase,
    private val clock: Clock,
    private val zoneId: ZoneId,
) : ViewModel() {
    private val period = MutableStateFlow(ReportPeriod.SIX_MONTHS)

    private val analysisPeriod =
        savedStateHandle
            .getStateFlow(ANALYSIS_PERIOD_KEY, PeriodChoice.LastUpdate.encode())
            .map(::decodePeriodChoice)

    /** S-204's two days while the sheet is open; they are in memory only, so a recreated screen has it closed. */
    private val pickedDays = MutableStateFlow<Pair<LocalDate, LocalDate>?>(null)

    private val customPeriod =
        combine(pickedDays, observeUpdateDays()) { picked, updateDays ->
            picked?.let { (from, to) ->
                CustomPeriodDraft(from, to, today(), PeriodResolver.resolve(updateDays, PeriodChoice.Custom(from, to)))
            }
        }

    val uiState: StateFlow<ReportsUiState> =
        combine(
            combine(period.flatMapLatest { observeCashFlow(it) }, observeHoldings(), ::Pair),
            combine(analysisPeriod, observeGain(analysisPeriod), customPeriod, ::Triple),
        ) { (cashFlow, holdings), (choice, gain, custom) ->
            ReportsUiState(cashFlow, holdings, choice, gain, custom)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReportsUiState())

    fun onPeriodChange(period: ReportPeriod) {
        this.period.value = period
    }

    fun onAnalysisPeriodChange(choice: PeriodChoice) {
        savedStateHandle[ANALYSIS_PERIOD_KEY] = choice.encode()
    }

    /** PD7: every time S-202 opens from S-201 the period starts again on "Lần trước". */
    fun resetToLastUpdate() = onAnalysisPeriodChange(PeriodChoice.LastUpdate)

    /** S-204 opens on the two days of the period in use, or on today when there is none. */
    fun openCustomPeriod() {
        val shown = uiState.value.gain?.period
        pickedDays.value = (shown?.start ?: today()) to (shown?.end ?: today())
    }

    /** A start after the end drags the end with it, and the other way round, so the two stay in order (PD5). */
    fun onCustomFromChange(date: LocalDate) =
        pickedDays.update { picked ->
            picked?.let { (_, to) ->
                date to
                    maxOf(to, date)
            }
        }

    fun onCustomToChange(date: LocalDate) =
        pickedDays.update { picked ->
            picked?.let { (from, _) ->
                minOf(from, date) to
                    date
            }
        }

    /** "Áp dụng": a range that resolves becomes the period; one that does not (E1, E2) leaves the sheet as it was. */
    fun applyCustomPeriod() {
        val draft = uiState.value.customPeriod ?: return
        if (draft.resolution !is PeriodResolution.Resolved) return
        onAnalysisPeriodChange(PeriodChoice.Custom(draft.from, draft.to))
        pickedDays.value = null
    }

    fun dismissCustomPeriod() {
        pickedDays.value = null
    }

    private fun today(): LocalDate = Instant.ofEpochMilli(clock.nowMillis()).atZone(zoneId).toLocalDate()
}
