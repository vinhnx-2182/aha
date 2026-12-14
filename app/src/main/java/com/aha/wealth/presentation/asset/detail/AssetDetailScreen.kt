package com.aha.wealth.presentation.asset.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.core.designsystem.AhaTopAppBar
import com.aha.wealth.core.designsystem.rememberMoneyFormatter
import com.aha.wealth.domain.analytics.holding.HoldingProfitLoss
import com.aha.wealth.domain.asset.AssetDetail
import com.aha.wealth.domain.asset.AssetStatus
import com.aha.wealth.presentation.asset.AssetFormat
import com.aha.wealth.presentation.stale.StaleBanner

class AssetDetailActions(
    val onBack: () -> Unit,
    val onOpenPlatform: (platformId: String) -> Unit,
    val onEdit: (assetId: String) -> Unit,
    val onStop: () -> Unit,
    val onConfirmStop: () -> Unit,
    val onReopen: () -> Unit,
    val onDelete: () -> Unit,
    val onConfirmDelete: () -> Unit,
    val onDismissDialog: () -> Unit,
    val onUpdateValue: () -> Unit = {},
    val onOpenValuation: (valuationId: String) -> Unit = {},
    val onRecordTransaction: () -> Unit = {},
)

@Composable
fun AssetDetailScreen(
    state: AssetDetailUiState,
    actions: AssetDetailActions,
    modifier: Modifier = Modifier,
    dialog: AssetDetailDialog? = null,
    message: ValuationMessage? = null,
    onMessageShown: () -> Unit = {},
    sheet: ValuationSheetState? = null,
    sheetActions: ValuationSheetActions? = null,
    allocationCard: @Composable () -> Unit = {},
    allocationsSaved: Boolean = false,
    onAllocationsSavedShown: () -> Unit = {},
    transactionsCard: @Composable () -> Unit = {},
    transactionCanceled: Boolean = false,
    onTransactionCanceledShown: () -> Unit = {},
    profitLoss: HoldingProfitLoss? = null,
) {
    val snackbar = remember { SnackbarHostState() }
    val text = message?.let { messageText(it) }
    LaunchedEffect(message) {
        if (text != null) {
            snackbar.showSnackbar(text)
            onMessageShown()
        }
    }
    val savedText = stringResource(R.string.allocation_saved_message)
    LaunchedEffect(allocationsSaved) {
        if (allocationsSaved) {
            snackbar.showSnackbar(savedText)
            onAllocationsSavedShown()
        }
    }
    val canceledText = stringResource(R.string.transaction_canceled_message)
    LaunchedEffect(transactionCanceled) {
        if (transactionCanceled) {
            snackbar.showSnackbar(canceledText)
            onTransactionCanceledShown()
        }
    }
    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            AhaTopAppBar(
                title = "",
                onBack = actions.onBack,
                actions = { if (state is AssetDetailUiState.Loaded) AssetDetailMenu(state.detail, actions) },
            )
            if (state is AssetDetailUiState.Loaded) {
                AssetDetailContent(state.detail, actions, profitLoss, allocationCard, transactionsCard)
                AssetDetailDialogHost(dialog, state.detail, actions)
            }
        }
        SnackbarHost(snackbar, modifier = Modifier.align(Alignment.BottomCenter))
    }
    if (sheet != null && sheetActions != null) ValuationSheet(sheet, sheetActions)
}

@Composable
private fun messageText(message: ValuationMessage): String =
    when (message) {
        is ValuationMessage.Saved -> {
            stringResource(
                R.string.valuation_saved,
                rememberMoneyFormatter()(message.value),
                AssetFormat.date(message.date),
            )
        }

        is ValuationMessage.Edited -> {
            stringResource(R.string.valuation_edited, AssetFormat.date(message.date))
        }

        is ValuationMessage.Deleted -> {
            stringResource(R.string.valuation_deleted, AssetFormat.date(message.date))
        }
    }

@Composable
private fun AssetDetailContent(
    detail: AssetDetail,
    actions: AssetDetailActions,
    profitLoss: HoldingProfitLoss?,
    allocationCard: @Composable () -> Unit,
    transactionsCard: @Composable () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = AhaSpace.screenPadding, end = AhaSpace.screenPadding, bottom = AhaSpace.xxl),
        verticalArrangement = Arrangement.spacedBy(AhaSpace.md),
    ) {
        if (detail.asset.status == AssetStatus.STOPPED) StoppedBanner(actions.onReopen)
        AssetHeader(detail)
        detail.staleDays?.let { StaleBanner(it) }
        if (detail.asset.status == AssetStatus.TRACKED) {
            ValuationActions(detail.asset.valuationMethod, actions.onUpdateValue, actions.onRecordTransaction)
        }
        // S-208: a tracked portfolio asset shows its costs in "Lãi / lỗ", not in the tiles; a stopped one keeps them,
        // since its part shows only what its sales locked in.
        AssetStats(detail, withCosts = profitLoss == null || detail.asset.status == AssetStatus.STOPPED)
        profitLoss?.let { ProfitLossSection(it, detail.asset) { actions.onEdit(detail.asset.id) } }
        ValuationHistory(detail, actions.onOpenValuation)
        transactionsCard()
        allocationCard()
        AssetInfo(detail, actions.onOpenPlatform)
    }
}
