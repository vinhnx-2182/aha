package com.aha.wealth.presentation.asset.category.form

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.AhaSize
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.core.designsystem.AhaTopAppBar
import com.aha.wealth.domain.asset.AssetCategoryStatus
import com.aha.wealth.domain.asset.CategoryError
import com.aha.wealth.domain.asset.CategoryValidation
import com.aha.wealth.domain.asset.ValuationMethod
import com.aha.wealth.presentation.asset.categoryLabelRes
import com.aha.wealth.presentation.asset.labelRes
import com.aha.wealth.presentation.platform.form.CountedTextField
import com.aha.wealth.presentation.transaction.SwitchLine

/**
 * S9: a custom group's name, default valuation method and whether it counts as invested money (F-013). A default
 * group shows its name and method read-only and changes only the switch (F-101).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryFormScreen(
    state: CategoryFormUiState,
    onNameChange: (String) -> Unit,
    onMethodChange: (ValuationMethod) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    onConfirmDiscard: () -> Unit,
    onDismissDiscard: () -> Unit,
    modifier: Modifier = Modifier,
    lifecycle: CategoryLifecycleActions = CategoryLifecycleActions(),
    onCountsAsInvestmentChange: (Boolean) -> Unit = {},
) {
    BackHandler(onBack = onBack)
    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            AhaTopAppBar(
                title = stringResource(if (state.isEditing) R.string.category_edit_title else R.string.category_new),
                onBack = onBack,
                navigationIcon = R.drawable.ic_close,
                navigationLabel = stringResource(R.string.navigate_close),
                actions = { if (state.isEditing && !state.isDefault) CategoryFormMenu(state, lifecycle) },
            )
        },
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
            if (state.isEditing && state.status == AssetCategoryStatus.ARCHIVED) CategoryArchivedBanner()
            if (state.isDefault) {
                ReadOnlyField(
                    label = stringResource(R.string.category_field_name),
                    value = stringResource(categoryLabelRes(state.categoryId.orEmpty())),
                )
                Spacer(Modifier.height(AhaSpace.lg))
                ReadOnlyField(
                    label = stringResource(R.string.category_field_method),
                    value = stringResource(state.method.labelRes),
                )
            } else {
                CountedTextField(
                    value = state.name,
                    onValueChange = onNameChange,
                    label = stringResource(R.string.category_field_name),
                    count = state.nameCount,
                    maxCount = CategoryValidation.NAME_MAX_LENGTH,
                    errorMessage = state.nameError?.message(),
                    singleLine = true,
                    placeholder = stringResource(R.string.category_name_hint),
                )
                if (state.nameError is CategoryError.NameArchived) {
                    OutlinedButton(onClick = lifecycle.onRestoreArchived) {
                        Text(stringResource(R.string.category_restore))
                    }
                }
                Spacer(Modifier.height(AhaSpace.lg))
                DefaultMethodField(method = state.method, onMethodChange = onMethodChange)
            }
            Spacer(Modifier.height(AhaSpace.lg))
            SwitchLine(
                label = stringResource(R.string.category_counts_as_investment),
                hint = stringResource(R.string.category_counts_as_investment_hint),
                checked = state.countsAsInvestment,
                onCheckedChange = onCountsAsInvestmentChange,
            )
            Spacer(Modifier.height(AhaSpace.xl))
            Button(
                onClick = onSave,
                enabled = !state.isSaving,
                modifier = Modifier.fillMaxWidth().height(AhaSize.buttonHeight),
            ) { Text(stringResource(R.string.category_save)) }
            Spacer(Modifier.height(AhaSpace.lg))
        }
    }
    CategoryFormDialogHost(
        dialog = state.dialog,
        storedName =
            if (state.isDefault) {
                stringResource(
                    categoryLabelRes(state.categoryId.orEmpty()),
                )
            } else {
                state.initialName
            },
        actions = lifecycle,
    )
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
fun CategoryFormRoute(
    onSaved: (categoryId: String) -> Unit,
    onExit: () -> Unit,
    viewModel: CategoryFormViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.savedCategoryId) { state.savedCategoryId?.let(onSaved) }
    LaunchedEffect(state.exitRequested) { if (state.exitRequested) onExit() }
    CategoryFormScreen(
        state = state,
        onNameChange = viewModel::onNameChange,
        onMethodChange = viewModel::onMethodChange,
        onSave = viewModel::save,
        onBack = viewModel::requestExit,
        onConfirmDiscard = viewModel::confirmDiscard,
        onDismissDiscard = viewModel::dismissDiscard,
        onCountsAsInvestmentChange = viewModel::onCountsAsInvestmentChange,
        lifecycle =
            CategoryLifecycleActions(
                onArchive = viewModel::requestArchive,
                onRestore = viewModel::restore,
                onDelete = viewModel::requestDelete,
                onConfirmArchive = viewModel::confirmArchive,
                onConfirmDelete = viewModel::confirmDelete,
                onDismissDialog = viewModel::dismissDialog,
                onRestoreArchived = viewModel::restoreArchived,
                onConfirmRecalculate = viewModel::confirmRecalculate,
            ),
    )
}
