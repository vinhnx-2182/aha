package com.aha.wealth.presentation.history.report

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.AhaChoiceChip
import com.aha.wealth.core.designsystem.AhaRadius
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.core.designsystem.AhaTheme
import com.aha.wealth.domain.report.CashFlowReport
import com.aha.wealth.domain.report.ReportPeriod
import java.time.format.DateTimeFormatter

private val monthYear = DateTimeFormatter.ofPattern("MM/yyyy")

/** H-S2's "Dòng tiền nạp và rút": the period, when the data starts (P3), and the period's three totals (P2). */
@Composable
internal fun CashFlowCard(
    report: CashFlowReport,
    onPeriodChange: (ReportPeriod) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(AhaRadius.card),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(AhaSpace.cardPadding), verticalArrangement = Arrangement.spacedBy(AhaSpace.md)) {
            Text(
                stringResource(R.string.report_cash_flow_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            PeriodSwitch(report.period, onPeriodChange)
            Hint(stringResource(R.string.report_cash_flow_scope))
            if (!report.hasAny) {
                Hint(stringResource(R.string.report_cash_flow_empty))
                return@Column
            }
            report.dataSince?.takeIf { report.showsDataSince }?.let {
                Hint(stringResource(R.string.report_cash_flow_since, it.format(monthYear)))
            }
            Totals(report)
            CashFlowChart(report)
            MonthsToggle(report)
        }
    }
}

@Composable
private fun Totals(report: CashFlowReport) {
    val signed = rememberSignedMoney()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AhaSpace.sm)) {
        Total(R.string.report_cash_flow_in, signed(report.deposits), MaterialTheme.colorScheme.primary)
        Total(R.string.report_cash_flow_out, signed(report.withdrawals.negate()), AhaTheme.extendedColors.accentText)
        Total(R.string.report_cash_flow_net, signed(report.net), MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun RowScope.Total(
    label: Int,
    value: String,
    color: Color,
) {
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(AhaSpace.xxs)) {
        Text(
            stringResource(label),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            value,
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = color,
        )
    }
}

@Composable
private fun MonthsToggle(report: CashFlowReport) {
    var open by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { open = !open }) {
        Text(stringResource(if (open) R.string.report_month_hide else R.string.report_month_show))
    }
    if (open) CashFlowMonthList(report.months)
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun PeriodSwitch(
    period: ReportPeriod,
    onPeriodChange: (ReportPeriod) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(AhaSpace.sm), modifier = Modifier.selectableGroup()) {
        ReportPeriod.entries.forEach { item ->
            AhaChoiceChip(
                selected = period == item,
                onClick = { onPeriodChange(item) },
                label = stringResource(item.labelRes),
            )
        }
    }
}

private val ReportPeriod.labelRes: Int
    get() =
        when (this) {
            ReportPeriod.SIX_MONTHS -> R.string.report_period_six_months
            ReportPeriod.TWELVE_MONTHS -> R.string.report_period_twelve_months
        }
