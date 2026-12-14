package com.aha.wealth.presentation.quickupdate

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.core.designsystem.AhaTopAppBar
import com.aha.wealth.core.designsystem.AmountKeypadHost
import com.aha.wealth.core.designsystem.commitAmountsThen
import com.aha.wealth.presentation.asset.form.DiscardDialog
import com.aha.wealth.presentation.settings.backup.ExportBackupSheet
import java.time.LocalDate

class QuickUpdateActions(
    val onClose: () -> Unit,
    val onAddAsset: () -> Unit,
    val onAmountChange: (assetId: String, text: String) -> Unit = { _, _ -> },
    val onQuantityChange: (assetId: String, text: String) -> Unit = { _, _ -> },
    val onPriceChange: (assetId: String, text: String) -> Unit = { _, _ -> },
    val onToggleUnchanged: (assetId: String) -> Unit = {},
    val onMarkRestUnchanged: () -> Unit = {},
    val onSave: () -> Unit = {},
    val onDateChange: (LocalDate) -> Unit = {},
    val onAskDiscard: () -> Unit = {},
    val onDismissDiscard: () -> Unit = {},
    val onDiscard: () -> Unit = {},
)

@Composable
fun QuickUpdateRoute(
    onClose: () -> Unit,
    onAddAsset: () -> Unit,
    viewModel: QuickUpdateViewModel = hiltViewModel(),
    promptViewModel: CashFlowPromptViewModel = hiltViewModel(),
    reminderViewModel: BackupReminderViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val promptStates by promptViewModel.states.collectAsStateWithLifecycle()
    val updateDate = (state as? QuickUpdateUiState.Saved)?.summary?.date
    val lastBackupDate by reminderViewModel.lastBackupDate.collectAsStateWithLifecycle()
    var backingUp by rememberSaveable { mutableStateOf(false) }
    QuickUpdateScreen(
        state,
        QuickUpdateActions(
            onClose = onClose,
            onAddAsset = onAddAsset,
            onAmountChange = viewModel::onAmountChange,
            onQuantityChange = viewModel::onQuantityChange,
            onPriceChange = viewModel::onPriceChange,
            onToggleUnchanged = viewModel::onToggleUnchanged,
            onMarkRestUnchanged = viewModel::onMarkRestUnchanged,
            onSave = viewModel::save,
            onDateChange = viewModel::onDateChange,
            onAskDiscard = viewModel::onAskDiscard,
            onDismissDiscard = viewModel::onDismissDiscard,
            onDiscard = viewModel::onDiscard,
        ),
        promptStates = promptStates,
        promptActions =
            PromptActions(
                onRecord = { prompt -> updateDate?.let { promptViewModel.record(it, prompt) } },
                onOpenForm = { prompt -> updateDate?.let { promptViewModel.openForm(prompt, it) } },
                onFormChange = promptViewModel::onFormChange,
                onCancelForm = promptViewModel::cancelForm,
                onDismiss = promptViewModel::dismiss,
                onUndo = promptViewModel::undo,
            ),
        backupReminder = BackupReminder(lastBackupDate) { backingUp = true },
    )
    if (backingUp) {
        ExportBackupSheet(
            onSaved = {
                backingUp = false
                reminderViewModel.refresh()
            },
            onDismiss = { backingUp = false },
        )
    }
}

@Composable
fun QuickUpdateScreen(
    state: QuickUpdateUiState,
    actions: QuickUpdateActions,
    modifier: Modifier = Modifier,
    promptStates: Map<String, PromptState> = emptyMap(),
    promptActions: PromptActions = PromptActions(),
    backupReminder: BackupReminder? = null,
) {
    val editing = state as? QuickUpdateUiState.Editing
    val askFirst = editing?.hasChanges == true
    // Leaving with edited or unchanged rows asks "Bỏ thay đổi?" first, from the close button and from back.
    val requestClose = { if (askFirst) actions.onAskDiscard() else actions.onClose() }
    BackHandler(enabled = askFirst, onBack = actions.onAskDiscard)
    Column(modifier = modifier.fillMaxSize()) {
        AhaTopAppBar(
            title = stringResource(R.string.quick_update_title),
            onBack = requestClose,
            navigationIcon = R.drawable.ic_close,
            navigationLabel = stringResource(R.string.navigate_close),
        )
        when (state) {
            QuickUpdateUiState.Loading -> {
                Unit
            }

            QuickUpdateUiState.Empty -> {
                EmptyQuickUpdate(actions.onAddAsset)
            }

            is QuickUpdateUiState.Editing -> {
                QuickUpdateList(state, actions)
            }

            is QuickUpdateUiState.Saved -> {
                SavedSummary(
                    state.summary,
                    actions.onClose,
                    promptStates,
                    promptActions,
                    backupReminder,
                )
            }
        }
    }
    if (editing?.askDiscard == true) {
        DiscardDialog(
            onConfirm = {
                actions.onDiscard()
                actions.onClose()
            },
            onDismiss = actions.onDismissDiscard,
        )
    }
}

@Composable
private fun QuickUpdateList(
    state: QuickUpdateUiState.Editing,
    actions: QuickUpdateActions,
) {
    val requesters = remember { mutableMapOf<FieldKey, FocusRequester>() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focus =
        FieldFocus(state.fieldOrder(), requesters) {
            keyboard?.hide()
            focusManager.clearFocus()
        }
    LaunchedEffect(state.errorFocusRequest) {
        if (state.errorFocusRequest > 0) state.firstErrorField()?.let { focus.requester(it).requestFocus() }
    }
    // Like S6: the list and "Lưu (n)" sit above the keyboard, so the field being typed in stays in view.
    AmountKeypadHost(Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().imePadding()) {
            // A plain scrolling column keeps every field composed, so "Tiếp" can reach a card off screen.
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(start = AhaSpace.screenPadding, end = AhaSpace.screenPadding, bottom = AhaSpace.lg),
                verticalArrangement = Arrangement.spacedBy(AhaSpace.cardGap),
            ) {
                UpdateDateHeader(state, actions.onDateChange)
                state.cards.forEach { PlatformCard(it, focus, actions) }
                if (state.canMarkRest) {
                    OutlinedButton(onClick = actions.onMarkRestUnchanged, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.quick_update_rest_unchanged))
                    }
                }
            }
            SaveBar(state.progress.done, commitAmountsThen(actions.onSave))
        }
    }
}

@Composable
private fun EmptyQuickUpdate(onAddAsset: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = AhaSpace.xl),
        verticalArrangement = Arrangement.spacedBy(AhaSpace.lg, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.quick_update_empty_title),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.quick_update_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Button(onClick = onAddAsset) { Text(stringResource(R.string.asset_add)) }
    }
}
