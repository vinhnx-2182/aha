package com.aha.wealth.presentation.analytics.calculation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.core.designsystem.rememberMoneyFormatter
import com.aha.wealth.domain.analytics.FlowLine
import com.aha.wealth.domain.portfolio.FlowSource
import com.aha.wealth.domain.transaction.CashFlow
import com.aha.wealth.presentation.history.report.rememberSignedMoney
import java.math.BigDecimal

/** What a touch on a line opens: a recorded transaction, or the asset a new or stopped flow comes from. */
data class FlowActions(
    val onOpenTransaction: (transactionId: String) -> Unit = {},
    val onOpenAsset: (assetId: String) -> Unit = {},
)

/**
 * S-203's "Nạp vào" ([direction] IN) or "Rút ra" (OUT): the [total], read from the gain so it always agrees with the
 * sum above, then each of [lines] that went that way. [lines] is every flow of the period, since the note on the
 * cancelling out of a rollover needs both sides; null while they are still loading, when only the total shows.
 */
@Composable
internal fun FlowSection(
    direction: CashFlow,
    total: BigDecimal,
    lines: List<FlowLine>?,
    actions: FlowActions,
) {
    val money = rememberMoneyFormatter()
    val signed = rememberSignedMoney()
    val mine = lines.orEmpty().filter { it.flow.direction == direction }
    val incoming = direction == CashFlow.IN
    CalculationCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(if (incoming) R.string.calc_in_title else R.string.calc_out_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            Text(
                if (total.signum() == 0) money(total) else signed(if (incoming) total else total.negate()),
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
            )
        }
        if (lines != null && mine.isEmpty()) {
            Text(
                stringResource(if (incoming) R.string.calc_in_empty else R.string.calc_out_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        mine.forEach { line ->
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            FlowRow(line, signed, actions)
        }
        if (!incoming && lines != null && rollsOver(lines)) {
            Text(
                stringResource(R.string.calc_cancelling),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** A new asset and a stopped one in the same period: money moved from the one to the other. */
private fun rollsOver(lines: List<FlowLine>) =
    lines.any { it.flow.source is FlowSource.NewAsset } && lines.any { it.flow.source is FlowSource.StoppedAsset }

@Composable
private fun FlowRow(
    line: FlowLine,
    signed: (BigDecimal) -> String,
    actions: FlowActions,
) {
    val flow = line.flow
    val onClick: () -> Unit =
        when (val source = flow.source) {
            is FlowSource.Transaction -> {
                { actions.onOpenTransaction(source.id) }
            }

            else -> {
                { actions.onOpenAsset(flow.assetId) }
            }
        }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = AhaSpace.sm),
        horizontalArrangement = Arrangement.spacedBy(AhaSpace.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.calc_line, line.assetName, flowLabel(line)),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                flowSubtitle(line),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val amount = if (flow.direction == CashFlow.IN) flow.amount else flow.amount.negate()
        Text(signed(amount), style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"))
    }
}
