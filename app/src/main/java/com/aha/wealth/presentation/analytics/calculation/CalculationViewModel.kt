package com.aha.wealth.presentation.analytics.calculation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aha.wealth.core.navigation.AnalyticsRoutes
import com.aha.wealth.domain.analytics.FlowLine
import com.aha.wealth.domain.analytics.GainResult
import com.aha.wealth.domain.analytics.ObserveFlowLinesUseCase
import com.aha.wealth.domain.analytics.ObserveGainUseCase
import com.aha.wealth.domain.analytics.PeriodChoice
import com.aha.wealth.domain.transaction.CancelTransactionUseCase
import com.aha.wealth.domain.transaction.ObserveTransactionRowUseCase
import com.aha.wealth.domain.transaction.TransactionResult
import com.aha.wealth.domain.transaction.TransactionRow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

private const val OPEN_TRANSACTION_KEY = "openTransaction"

/** S-203: the gain over the two update days in the route, worked out again whenever the data behind it changes. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CalculationViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    observeGain: ObserveGainUseCase,
    observeFlowLines: ObserveFlowLinesUseCase,
    private val observeTransactionRow: ObserveTransactionRowUseCase,
    private val cancelTransaction: CancelTransactionUseCase,
) : ViewModel() {
    private val start = LocalDate.ofEpochDay(checkNotNull(savedStateHandle[AnalyticsRoutes.ARG_START]))
    private val end = LocalDate.ofEpochDay(checkNotNull(savedStateHandle[AnalyticsRoutes.ARG_END]))

    /** Null while it is still being worked out. */
    val gain: StateFlow<GainResult?> =
        observeGain(flowOf(PeriodChoice.Custom(start, end)))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    /** The flows of the period with the names of their assets; null until they are read, so "empty" never shows early. */
    val flowLines: StateFlow<List<FlowLine>?> =
        gain
            .flatMapLatest { result ->
                (result as? GainResult.Available)?.let { observeFlowLines(it.flows) } ?: flowOf(null)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    /** The transaction whose sheet is open, kept current; null while none is. */
    val openTransaction: StateFlow<TransactionRow?> =
        savedStateHandle
            .getStateFlow<String?>(OPEN_TRANSACTION_KEY, null)
            .flatMapLatest { id -> id?.let(observeTransactionRow::invoke) ?: flowOf(null) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    fun onOpenTransaction(id: String) {
        savedStateHandle[OPEN_TRANSACTION_KEY] = id
    }

    fun onCloseTransaction() {
        savedStateHandle[OPEN_TRANSACTION_KEY] = null
    }

    private val _canceled = MutableStateFlow(false)

    /** True once a cancel went through, until the message "Đã huỷ giao dịch" was shown. */
    val canceled: StateFlow<Boolean> = _canceled.asStateFlow()

    /** The sheet closes first; the figures follow on their own once the cancel is stored (GS5). */
    fun onCancelTransaction(id: String) {
        onCloseTransaction()
        viewModelScope.launch { if (cancelTransaction(id) is TransactionResult.Saved) _canceled.value = true }
    }

    fun onCanceledShown() {
        _canceled.value = false
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
