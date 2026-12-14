package com.aha.wealth.presentation.quickupdate

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aha.wealth.domain.quickupdate.CashFlowPrompt
import com.aha.wealth.domain.quickupdate.PromptAnswer
import com.aha.wealth.domain.quickupdate.PromptAnswerResult
import com.aha.wealth.domain.quickupdate.RecordPromptAnswerUseCase
import com.aha.wealth.domain.transaction.CancelTransactionUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/** S-205's "Có tiền vào hoặc ra không?" (F-103): each question asked, edited, recorded, undone or dismissed. */
@HiltViewModel
class CashFlowPromptViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val recordAnswer: RecordPromptAnswerUseCase,
    private val cancelTransaction: CancelTransactionUseCase,
) : ViewModel() {
    private val _states = MutableStateFlow(PromptStateCodec.restore(savedStateHandle))

    /** By asset id; a question with no entry is in its [PromptState.initial] state. */
    val states: StateFlow<Map<String, PromptState>> = _states.asStateFlow()

    private val busy = mutableSetOf<String>()

    fun stateOf(
        prompt: CashFlowPrompt,
        date: LocalDate,
    ): PromptState = _states.value[prompt.assetId] ?: PromptState.initial(prompt, date)

    /** "Sửa số": the form, filled in with the whole remainder and the update day. */
    fun openForm(
        prompt: CashFlowPrompt,
        date: LocalDate,
    ) = set(prompt.assetId, PromptState.Editing(prompt.prefill(date)))

    /** What is typed; the errors of the last tap go until the next one. */
    fun onFormChange(
        assetId: String,
        answer: PromptAnswer,
    ) {
        val current = _states.value[assetId]
        if (current == null || current is PromptState.Editing) set(assetId, PromptState.Editing(answer))
    }

    /** "Huỷ": back to the question. */
    fun cancelForm(assetId: String) = set(assetId, null)

    /** QP11: nothing is recorded and the row goes. */
    fun dismiss(assetId: String) = set(assetId, PromptState.Dismissed)

    /** The one-tap button records the whole remainder; the form's button records what is typed. */
    fun record(
        date: LocalDate,
        prompt: CashFlowPrompt,
    ) {
        val answer =
            when (val state = stateOf(prompt, date)) {
                PromptState.Asking -> prompt.prefill(date)
                is PromptState.Editing -> state.answer
                else -> return
            }
        val assetId = prompt.assetId
        if (!busy.add(assetId)) return
        viewModelScope.launch {
            when (val result = recordAnswer(date, prompt, answer)) {
                is PromptAnswerResult.Saved -> set(assetId, PromptState.Recorded(result.transaction.id, answer))
                is PromptAnswerResult.Invalid -> set(assetId, PromptState.Editing(answer, result))
                PromptAnswerResult.NotFound -> Unit
            }
            busy.remove(assetId)
        }
    }

    /** QP12 "Hoàn tác": cancels the transaction (T9, without asking) and asks again with the first numbers. */
    fun undo(assetId: String) {
        val recorded = _states.value[assetId] as? PromptState.Recorded ?: return
        if (!busy.add(assetId)) return
        viewModelScope.launch {
            cancelTransaction(recorded.transactionId)
            set(assetId, null)
            busy.remove(assetId)
        }
    }

    private fun set(
        assetId: String,
        state: PromptState?,
    ) {
        val updated = _states.updateAndGet { if (state == null) it - assetId else it + (assetId to state) }
        PromptStateCodec.save(savedStateHandle, updated)
    }
}
