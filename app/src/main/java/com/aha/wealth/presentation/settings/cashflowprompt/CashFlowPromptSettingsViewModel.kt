package com.aha.wealth.presentation.settings.cashflowprompt

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aha.wealth.domain.settings.AppSettingsRepository
import com.aha.wealth.domain.settings.CashFlowPromptPercent
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CashFlowPromptSettingsUiState(
    val isLoading: Boolean = true,
    val text: String = "",
    val initialText: String = "",
    /** QP6: checked on the first save, then on every edit. */
    val checked: Boolean = false,
    val showError: Boolean = false,
    val showDiscardDialog: Boolean = false,
    val saved: Boolean = false,
    val exitRequested: Boolean = false,
) {
    val hasChanges: Boolean get() = text != initialText
}

/** S-206 of F-103: the percent a total-value row must change by before quick update asks about it. */
@HiltViewModel
class CashFlowPromptSettingsViewModel @Inject constructor(
    private val settings: AppSettingsRepository,
) : ViewModel() {
    private val state = MutableStateFlow(CashFlowPromptSettingsUiState())
    val uiState: StateFlow<CashFlowPromptSettingsUiState> = state.asStateFlow()

    init {
        viewModelScope.launch {
            val text = CashFlowPromptPercent.format(settings.observeCashFlowPromptPercent().first())
            state.update { it.copy(isLoading = false, text = text, initialText = text) }
        }
    }

    fun onTextChange(text: String) =
        state.update { it.copy(text = text, showError = it.checked && CashFlowPromptPercent.parse(text) == null) }

    fun save() {
        val value = CashFlowPromptPercent.parse(state.value.text)
        state.update { it.copy(checked = true, showError = value == null) }
        if (value == null) return
        viewModelScope.launch {
            settings.setCashFlowPromptPercent(value)
            state.update { it.copy(saved = true) }
        }
    }

    fun requestExit() =
        state.update { if (it.hasChanges) it.copy(showDiscardDialog = true) else it.copy(exitRequested = true) }

    fun confirmDiscard() = state.update { it.copy(showDiscardDialog = false, exitRequested = true) }

    fun dismissDiscard() = state.update { it.copy(showDiscardDialog = false) }
}
