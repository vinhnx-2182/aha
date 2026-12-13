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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
)

@Composable
fun CalculationRoute(
    onBack: () -> Unit,
    onEditTransaction: (transactionId: String) -> Unit,
    onOpenAsset: (assetId: String) -> Unit,
    viewModel: CalculationViewModel = hiltViewModel(),
) {
    val gain by viewModel.gain.collectAsStateWithLifecycle()
    val lines by viewModel.flowLines.collectAsStateWithLifecycle()
    val open by viewModel.openTransaction.collectAsStateWithLifecycle()
    CalculationScreen(
        gain,
        lines,
        CalculationActions(onBack, FlowActions(viewModel::onOpenTransaction, onOpenAsset)),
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
) {
    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0),
        topBar = { AhaTopAppBar(title = stringResource(R.string.calc_title), onBack = actions.onBack) },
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
                }
            }
        }
    }
}

@Composable
private fun Reason(gain: GainResult.Unavailable) {
    Text(
        gain.gap.reasonText(),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** "{cuối kỳ} − {đầu kỳ} − {nạp ròng} = {kiếm được}" with the real figures; a negative net reads "− (−x)". */
@Composable
private fun FormulaCard(gain: GainResult.Available) {
    val money = rememberMoneyFormatter()
    val signed = rememberSignedMoney()
    val net =
        if (gain.net.signum() < 0) {
            stringResource(R.string.calc_negative_net, bare(money(gain.net.abs())))
        } else {
            bare(money(gain.net))
        }
    val result = signed(gain.gain)
    val sum =
        stringResource(R.string.calc_equation, bare(money(gain.end.total)), bare(money(gain.start.total)), net, result)
    val color = gainColor(gain.gain)
    CalculationCard {
        Text(
            stringResource(R.string.calc_formula_title),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            // The result closes the sum, so it is the last `result.length` characters.
            buildAnnotatedString {
                append(sum)
                addStyle(
                    SpanStyle(fontWeight = FontWeight.Bold, color = color),
                    sum.length - result.length,
                    sum.length,
                )
            },
            style = MaterialTheme.typography.titleSmall,
        )
    }
}

/** The money without its closing "₫", for the operands of the sum. */
private fun bare(formatted: String): String = formatted.substringBeforeLast(' ')

@Composable
internal fun CalculationCard(content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(AhaRadius.card),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(AhaSpace.cardPadding), verticalArrangement = Arrangement.spacedBy(AhaSpace.sm)) {
            content()
        }
    }
}
