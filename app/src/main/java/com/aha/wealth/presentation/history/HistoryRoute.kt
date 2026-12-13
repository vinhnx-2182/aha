package com.aha.wealth.presentation.history

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aha.wealth.presentation.history.report.ReportsRoute
import java.time.LocalDate

/** The history tab: H-S1 and H-S2, whose cost table opens S7 through [onOpenAsset] and whose gain opens S-203 through [onOpenCalculation]. [showAssetId] comes from S7's "Xem tất cả" and is handed back through [onAssetShown] once applied. */
@Composable
fun HistoryRoute(
    onEditTransaction: (transactionId: String) -> Unit,
    onOpenAsset: (assetId: String) -> Unit,
    onOpenCalculation: (start: LocalDate, end: LocalDate) -> Unit = { _, _ -> },
    showAssetId: String? = null,
    onAssetShown: () -> Unit = {},
    viewModel: HistoryViewModel = hiltViewModel(),
) {
    LaunchedEffect(showAssetId) {
        showAssetId?.let {
            viewModel.showAsset(it)
            onAssetShown()
        }
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val search by viewModel.search.collectAsStateWithLifecycle()
    val canceled by viewModel.canceled.collectAsStateWithLifecycle()
    val section by viewModel.section.collectAsStateWithLifecycle()
    HistoryTab(
        section = section,
        onSectionChange = viewModel::onSectionChange,
        transactions = { Transactions(viewModel, state, search, canceled, onEditTransaction) },
        reports = { ReportsRoute(onOpenAsset, onOpenCalculation) },
    )
}

@Composable
private fun Transactions(
    viewModel: HistoryViewModel,
    state: HistoryUiState,
    search: String,
    canceled: Boolean,
    onEditTransaction: (transactionId: String) -> Unit,
) {
    HistoryScreen(
        state,
        search,
        HistoryActions(
            onSearchChange = viewModel::onSearchChange,
            onPeriodChange = viewModel::onPeriodChange,
            onClearAll = viewModel::clearAll,
            filter =
                TransactionFilterActions(
                    onTypeChange = viewModel::onTypeChange,
                    onPlatformChange = viewModel::onPlatformChange,
                    onReset = viewModel::resetFilters,
                ),
            onEdit = onEditTransaction,
            onCancel = viewModel::cancel,
            onCanceledShown = viewModel::onCanceledShown,
            onClearAsset = viewModel::clearAsset,
        ),
        canceled = canceled,
    )
}
