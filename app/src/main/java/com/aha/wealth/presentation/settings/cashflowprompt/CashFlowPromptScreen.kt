package com.aha.wealth.presentation.settings.cashflowprompt

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.AhaRadius
import com.aha.wealth.core.designsystem.AhaSize
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.core.designsystem.AhaTopAppBar

@Composable
fun CashFlowPromptRoute(
    onSaved: () -> Unit,
    onExit: () -> Unit,
    viewModel: CashFlowPromptSettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.saved) { if (state.saved) onSaved() }
    LaunchedEffect(state.exitRequested) { if (state.exitRequested) onExit() }
    CashFlowPromptScreen(
        state = state,
        onTextChange = viewModel::onTextChange,
        onSave = viewModel::save,
        onBack = viewModel::requestExit,
        onConfirmDiscard = viewModel::confirmDiscard,
        onDismissDiscard = viewModel::dismissDiscard,
    )
}

/** S-206 of F-103: one percent field, with what it applies to and what it does not. */
@Composable
fun CashFlowPromptScreen(
    state: CashFlowPromptSettingsUiState,
    onTextChange: (String) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    onConfirmDiscard: () -> Unit,
    onDismissDiscard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0),
        topBar = { AhaTopAppBar(title = stringResource(R.string.cash_flow_prompt_title), onBack = onBack) },
    ) { padding ->
        if (state.isLoading) return@Scaffold
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = AhaSpace.screenPadding),
        ) {
            Text(
                text = stringResource(R.string.cash_flow_prompt_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(AhaSpace.lg))
            ThresholdField(state, onTextChange)
            Spacer(Modifier.height(AhaSpace.sm))
            Hint(stringResource(R.string.cash_flow_prompt_hint_value))
            Spacer(Modifier.height(AhaSpace.sm))
            Hint(stringResource(R.string.cash_flow_prompt_hint_quantity))
            Spacer(Modifier.height(AhaSpace.xl))
            Button(
                onClick = onSave,
                modifier = Modifier.fillMaxWidth().height(AhaSize.buttonHeight),
            ) { Text(stringResource(R.string.action_save)) }
            Spacer(Modifier.height(AhaSpace.lg))
        }
    }
    if (state.showDiscardDialog) {
        AlertDialog(
            onDismissRequest = onDismissDiscard,
            title = { Text(stringResource(R.string.discard_changes_title)) },
            confirmButton = {
                TextButton(onClick = onConfirmDiscard) { Text(stringResource(R.string.discard_changes_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = onDismissDiscard) { Text(stringResource(R.string.discard_changes_keep_editing)) }
            },
        )
    }
}

@Composable
private fun ThresholdField(
    state: CashFlowPromptSettingsUiState,
    onTextChange: (String) -> Unit,
) {
    val error = stringResource(R.string.cash_flow_prompt_error).takeIf { state.showError }
    OutlinedTextField(
        value = state.text,
        onValueChange = onTextChange,
        label = { Text(stringResource(R.string.cash_flow_prompt_field)) },
        suffix = { Text(stringResource(R.string.cash_flow_prompt_suffix)) },
        isError = error != null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(AhaRadius.input),
        supportingText = error?.let { { Text(it) } },
        modifier = Modifier.fillMaxWidth().semantics { if (error != null) error(error) },
    )
}

@Composable
private fun Hint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
