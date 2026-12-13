package com.aha.wealth.presentation.analytics.calculation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aha.wealth.core.navigation.AnalyticsRoutes
import com.aha.wealth.domain.analytics.GainResult
import com.aha.wealth.domain.analytics.ObserveGainUseCase
import com.aha.wealth.domain.analytics.PeriodChoice
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import javax.inject.Inject

/** S-203: the gain over the two update days in the route, worked out again whenever the data behind it changes. */
@HiltViewModel
class CalculationViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    observeGain: ObserveGainUseCase,
) : ViewModel() {
    private val start = LocalDate.ofEpochDay(checkNotNull(savedStateHandle[AnalyticsRoutes.ARG_START]))
    private val end = LocalDate.ofEpochDay(checkNotNull(savedStateHandle[AnalyticsRoutes.ARG_END]))

    /** Null while it is still being worked out. */
    val gain: StateFlow<GainResult?> =
        observeGain(flowOf(PeriodChoice.Custom(start, end)))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
