package com.aha.wealth.presentation.analytics.calculation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.AhaRadius
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.core.designsystem.AhaTopAppBar
import com.aha.wealth.core.designsystem.rememberMoneyFormatter
import com.aha.wealth.domain.analytics.FlowLine
import com.aha.wealth.domain.analytics.GainResult
import com.aha.wealth.domain.transaction.CashFlow
import com.aha.wealth.presentation.asset.AssetFormat
import com.aha.wealth.presentation.history.TransactionDetailSheet
import com.aha.wealth.presentation.history.report.gainColor
import com.aha.wealth.presentation.history.report.reasonText
import com.aha.wealth.presentation.history.report.rememberSignedMoney

data class CalculationActions(
    val onBack: () -> Unit = {},
    val flows: FlowActions = FlowActions(),
    val onCanceledShown: () -> Unit = {},
    val onOpenCategories: () -> Unit = {},
)

@Composable
fun CalculationRoute(
    onBack: () -> Unit,
    onEditTransaction: (transactionId: String) -> Unit,
    onOpenAsset: (assetId: String) -> Unit,
    onOpenCategories: () -> Unit,
    viewModel: CalculationViewModel = hiltViewModel(),
) {
    val gain by viewModel.gain.collectAsStateWithLifecycle()
    val lines by viewModel.flowLines.collectAsStateWithLifecycle()
    val open by viewModel.openTransaction.collectAsStateWithLifecycle()
    val canceled by viewModel.canceled.collectAsStateWithLifecycle()
    CalculationScreen(
        gain,
        lines,
        CalculationActions(
            onBack,
            FlowActions(viewModel::onOpenTransaction, onOpenAsset),
            viewModel::onCanceledShown,
            onOpenCategories,
        ),
        canceled = canceled,
    )
    open?.let { row ->
        TransactionDetailSheet(
            row,
            onEdit = {
                viewModel.onCloseTransaction()
                onEditTransaction(it)
            },
            onCancel = viewModel::onCancelTransaction,
            onDismiss = viewModel::onCloseTransaction,
        )
    }
}

/** S-203: how S-201 and S-202 got their figure. A null [gain] or [lines] is still loading. */
@Composable
fun CalculationScreen(
    gain: GainResult?,
    lines: List<FlowLine>?,
    actions: CalculationActions,
    modifier: Modifier = Modifier,
    canceled: Boolean = false,
) {
    val snackbar = remember { SnackbarHostState() }
    val canceledText = stringResource(R.string.transaction_canceled_message)
    LaunchedEffect(canceled) {
        if (canceled) {
            snackbar.showSnackbar(canceledText)
            actions.onCanceledShown()
        }
    }
    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0),
        topBar = { AhaTopAppBar(title = stringResource(R.string.calc_title), onBack = actions.onBack) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(AhaSpace.screenPadding),
            verticalArrangement = Arrangement.spacedBy(AhaSpace.md),
        ) {
            when (gain) {
                null -> {
                    Unit
                }

                is GainResult.Unavailable -> {
                    Reason(gain)
                }

                is GainResult.Available -> {
                    Text(
                        stringResource(
                            R.string.calc_period,
                            AssetFormat.date(gain.period.start),
                            AssetFormat.date(gain.period.end),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FormulaCard(gain)
                    PortfolioValueSection(gain)
                    FlowSection(CashFlow.IN, gain.deposits, lines, actions.flows)
                    FlowSection(CashFlow.OUT, gain.withdrawals, lines, actions.flows)
                    DataStatusSections(gain, actions)
                }
            }
        }
    }
}

@Composable
private fun Reason(gain: GainResult.Unavailable) {
    Text(
        stringResource(R.string.gain_unavailable),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
    )
    Text(
        gain.gap.reasonText(),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** F-105: the stale assets of each end of the period, then the groups left out of the portfolio. */
@Composable
private fun DataStatusSections(
    gain: GainResult.Available,
    actions: CalculationActions,
) {
    val status = gain.dataStatus
    status.staleAtEnd?.let { StaleSection(R.string.calc_stale_end_title, it, actions.flows.onOpenAsset) }
    status.staleAtStart?.let { StaleSection(R.string.calc_stale_start_title, it, actions.flows.onOpenAsset) }
    if (status.excludedGroups.isNotEmpty()) ExcludedGroupsSection(status.excludedGroups, actions.onOpenCategories)
}
