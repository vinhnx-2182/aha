package com.aha.wealth.presentation.quickupdate

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aha.wealth.core.common.Clock
import com.aha.wealth.domain.quickupdate.ObserveQuickUpdateRowsUseCase
import com.aha.wealth.domain.quickupdate.QuickUpdateDraft
import com.aha.wealth.domain.quickupdate.QuickUpdatePlatform
import com.aha.wealth.domain.quickupdate.QuickUpdateResult
import com.aha.wealth.domain.quickupdate.QuickUpdateRow
import com.aha.wealth.domain.quickupdate.QuickUpdateRules
import com.aha.wealth.domain.quickupdate.QuickUpdateSummary
import com.aha.wealth.domain.quickupdate.RowEntry
import com.aha.wealth.domain.quickupdate.SaveQuickUpdateUseCase
import com.aha.wealth.domain.reminder.ReminderNotifier
import com.aha.wealth.presentation.asset.detail.amountDigits
import com.aha.wealth.presentation.asset.detail.decimal
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/** S8: the rows of every tracked asset and what the owner typed in them. */
@HiltViewModel
class QuickUpdateViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    observeRows: ObserveQuickUpdateRowsUseCase,
    private val saveQuickUpdate: SaveQuickUpdateUseCase,
    private val reminder: ReminderNotifier,
    private val clock: Clock,
    private val zoneId: ZoneId,
) : ViewModel() {
    /** Brought back from [savedStateHandle] when Android stopped the process while S8 was open. */
    private val draft = MutableStateFlow(QuickUpdateDraftCodec.restore(savedStateHandle) ?: QuickUpdateDraft(today()))

    private val platforms: StateFlow<List<QuickUpdatePlatform>?> =
        observeRows().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** U9: errors show once saving was tried; the focus request goes up on each failed save. */
    private data class Flags(
        val attempted: Boolean = false,
        val errorFocusRequest: Int = 0,
        val askDiscard: Boolean = false,
    )

    private val flags = MutableStateFlow(Flags())

    /** S-205's result, kept in [savedStateHandle] with its questions until the screen is left (F-103 QP13). */
    private val saved = MutableStateFlow(QuickUpdateSummaryCodec.restore(savedStateHandle))
    private var saving = false

    val uiState: StateFlow<QuickUpdateUiState> =
        combine(platforms.filterNotNull(), draft, flags, saved) { platforms, draft, flags, saved ->
            if (saved != null) QuickUpdateUiState.Saved(saved) else stateOf(platforms, draft, flags)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), QuickUpdateUiState.Loading)

    private fun stateOf(
        platforms: List<QuickUpdatePlatform>,
        draft: QuickUpdateDraft,
        flags: Flags,
    ): QuickUpdateUiState {
        if (platforms.isEmpty()) return QuickUpdateUiState.Empty
        val cards =
            platforms.map { platform ->
                QuickUpdateCardState(
                    platformId = platform.platformId,
                    name = platform.name,
                    rows = platform.rows.map { rowState(it, draft, flags.attempted) },
                    progress = draft.progress(platform.rows),
                )
            }
        val rows = platforms.flatMap { it.rows }
        return QuickUpdateUiState.Editing(
            date = draft.date,
            cards = cards,
            progress = draft.progress(rows),
            canMarkRest = rows.any { !it.isLocked(draft.date) && draft.entryOf(it) == RowEntry.Untouched },
            today = today(),
            errorFocusRequest = flags.errorFocusRequest,
            askDiscard = flags.askDiscard,
        )
    }

    private fun rowState(
        row: QuickUpdateRow,
        draft: QuickUpdateDraft,
        attempted: Boolean,
    ): QuickUpdateRowState {
        val entry = draft.entryOf(row)
        val edited = entry is RowEntry.Edited
        return QuickUpdateRowState(
            row = row,
            entry = entry,
            locked = row.isLocked(draft.date),
            change = if (edited) QuickUpdateRules.change(row, entry) else null,
            newValue = if (edited) QuickUpdateRules.newValue(row, entry) else null,
            errors =
                if (attempted && entry is RowEntry.Edited) {
                    QuickUpdateRules.errors(row, entry, draft.date, today())
                } else {
                    emptySet()
                },
        )
    }

    fun onAmountChange(
        assetId: String,
        text: String,
    ) = editRow(assetId) { _, row -> type(row, text.amountDigits()) }

    fun onQuantityChange(
        assetId: String,
        text: String,
    ) = editRow(assetId) { typed, row -> type(row, text.decimal(), typed.second) }

    fun onPriceChange(
        assetId: String,
        text: String,
    ) = editRow(assetId) { typed, row -> type(row, typed.first, text.amountDigits()) }

    fun onToggleUnchanged(assetId: String) = editRow(assetId) { _, row -> toggleUnchanged(row) }

    /** U2, U3: a new update date; rows it locks lose their numbers. */
    fun onDateChange(date: LocalDate) = updateDraft { it.withDate(date, allRows()) }

    fun save() {
        if (saving) return
        saving = true
        viewModelScope.launch {
            when (val result = saveQuickUpdate(draft.value)) {
                is QuickUpdateResult.Saved -> {
                    QuickUpdateDraftCodec.clear(savedStateHandle)
                    QuickUpdateSummaryCodec.save(savedStateHandle, result.summary)
                    // R5 of F-019: the update the reminder asked for is done; the next count starts from now.
                    reminder.cancel()
                    saved.value = result.summary
                }

                is QuickUpdateResult.Invalid -> {
                    flags.update { it.copy(attempted = true, errorFocusRequest = it.errorFocusRequest + 1) }
                }

                QuickUpdateResult.NothingToSave -> {
                    Unit
                }
            }
            saving = false
        }
    }

    fun onAskDiscard() = flags.update { it.copy(askDiscard = true) }

    fun onDismissDiscard() = flags.update { it.copy(askDiscard = false) }

    /** "Bỏ": the draft is dropped; the screen then leaves. */
    fun onDiscard() {
        QuickUpdateDraftCodec.clear(savedStateHandle)
        flags.update { it.copy(askDiscard = false) }
    }

    fun onMarkRestUnchanged() = updateDraft { it.markRestUnchanged(allRows()) }

    /** Applies [change] to the row of [assetId] with what is typed in it now (blank when it is not edited). */
    private fun editRow(
        assetId: String,
        change: QuickUpdateDraft.(typed: RowEntry.Edited, row: QuickUpdateRow) -> QuickUpdateDraft,
    ) {
        val row = allRows().firstOrNull { it.asset.id == assetId } ?: return
        updateDraft { current ->
            val typed = current.entryOf(row) as? RowEntry.Edited ?: RowEntry.Edited("")
            current.change(typed, row)
        }
    }

    /** Every change to the draft is written to [savedStateHandle] as well. */
    private fun updateDraft(change: (QuickUpdateDraft) -> QuickUpdateDraft) {
        val updated = draft.updateAndGet(change)
        QuickUpdateDraftCodec.save(savedStateHandle, updated)
    }

    private fun allRows(): List<QuickUpdateRow> = platforms.value.orEmpty().flatMap { it.rows }

    private fun today(): LocalDate = Instant.ofEpochMilli(clock.nowMillis()).atZone(zoneId).toLocalDate()
}
