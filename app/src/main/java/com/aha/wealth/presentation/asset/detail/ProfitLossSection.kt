package com.aha.wealth.presentation.asset.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.core.designsystem.AhaTheme
import com.aha.wealth.core.designsystem.AmountLarge
import com.aha.wealth.core.designsystem.AmountSentence
import com.aha.wealth.core.designsystem.MoneyText
import com.aha.wealth.core.designsystem.rememberMoneyFormatter
import com.aha.wealth.domain.analytics.holding.HoldingProfitLoss
import com.aha.wealth.domain.analytics.holding.Realized
import com.aha.wealth.domain.asset.Asset
import com.aha.wealth.domain.asset.AssetStatus
import com.aha.wealth.presentation.asset.AssetFormat
import com.aha.wealth.presentation.asset.labelRes
import com.aha.wealth.presentation.history.report.gainColor
import com.aha.wealth.presentation.history.report.rememberGainHeadline
import com.aha.wealth.presentation.history.report.signedPercent
import java.math.BigDecimal

/**
 * S-208: the "Lãi / lỗ" part of S7 for a portfolio asset (HP1). A stopped asset keeps only what its sales locked in,
 * and has no part at all without a counted sale.
 */
@Composable
internal fun ProfitLossSection(
    profitLoss: HoldingProfitLoss,
    asset: Asset,
    onEditCost: () -> Unit,
) {
    val tracked = asset.status == AssetStatus.TRACKED
    val realized = profitLoss.realized
    if (!tracked && realized.amount == null) return
    val unit = asset.unit?.let { stringResource(it.labelRes) }
    SectionCard(title = stringResource(R.string.profit_loss_title)) {
        Column(Modifier.padding(bottom = AhaSpace.lg), verticalArrangement = Arrangement.spacedBy(AhaSpace.sm)) {
            val unrealized = profitLoss.unrealized
            val costBasis = profitLoss.costBasis
            if (tracked && unrealized != null && costBasis != null) {
                Unrealized(unrealized, profitLoss.percent)
                ProfitLossLine(R.string.profit_loss_cost_left) { MoneyText(costBasis, style = profitLossValueStyle()) }
                val average = profitLoss.averageCost
                if (average != null && unit != null) {
                    val money = rememberMoneyFormatter()
                    ProfitLossLine(R.string.profit_loss_average_cost) {
                        AmountSentence(
                            stringResource(R.string.profit_loss_average_cost_value, money(average), unit),
                            style = profitLossValueStyle(),
                        )
                    }
                }
            }
            if (tracked && costBasis == null) {
                val text = stringResource(R.string.profit_loss_no_cost)
                ProfitLossNotice(R.drawable.ic_info, MaterialTheme.colorScheme.onSurfaceVariant, text) {
                    TextButton(onClick = onEditCost) { Text(stringResource(R.string.profit_loss_add_cost)) }
                }
            }
            if (costBasis != null || realized.amount != null) RealizedLines(realized, unit)
            if (tracked && realized.unknownSales > 0) {
                ProfitLossNote(stringResource(R.string.profit_loss_unknown_sales, realized.unknownSales))
            }
            val transfer = profitLoss.transfer
            if (tracked && transfer != null) {
                val text = stringResource(R.string.profit_loss_transfer, AssetFormat.date(transfer))
                ProfitLossNotice(R.drawable.ic_warning, AhaTheme.extendedColors.warning, text) {
                    TextButton(onClick = onEditCost) { Text(stringResource(R.string.profit_loss_edit_cost)) }
                }
            }
        }
    }
}

/** HP2: "▲ +12.000.000 ₫ (+14,0%)"; the percent stays while amounts are hidden. */
@Composable
private fun Unrealized(
    amount: BigDecimal,
    percent: BigDecimal?,
) {
    val color = gainColor(amount)
    Column(verticalArrangement = Arrangement.spacedBy(AhaSpace.xxs)) {
        Text(
            stringResource(R.string.profit_loss_unrealized),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(AhaSpace.xs)) {
            AmountSentence(rememberGainHeadline()(amount), style = AmountLarge, color = color)
            percent?.let {
                Text(
                    stringResource(R.string.profit_loss_percent, signedPercent(it)),
                    style = MaterialTheme.typography.titleMedium,
                    color = color,
                )
            }
        }
    }
}

/** HP4 and the line that explains it: the latest counted sale, "…" when there were more. */
@Composable
private fun RealizedLines(
    realized: Realized,
    unit: String?,
) {
    val amount = realized.amount
    val headline = rememberGainHeadline()
    ProfitLossLine(R.string.profit_loss_realized) {
        if (amount == null) {
            Text(
                stringResource(R.string.profit_loss_none),
                style = profitLossValueStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            AmountSentence(headline(amount), style = profitLossValueStyle(), color = gainColor(amount))
        }
    }
    val sale = realized.latestSale ?: return
    val note =
        if (unit != null) {
            stringResource(R.string.profit_loss_realized_note_unit, unit)
        } else {
            stringResource(R.string.profit_loss_realized_note_total)
        }
    val quantity = sale.quantity
    val latest =
        if (quantity != null && unit != null) {
            stringResource(
                R.string.profit_loss_latest_sale_unit,
                realized.sales,
                AssetFormat.quantity(quantity),
                unit,
                AssetFormat.date(sale.date),
            )
        } else {
            stringResource(R.string.profit_loss_latest_sale_total, realized.sales, AssetFormat.date(sale.date))
        }
    ProfitLossNote("$note $latest${if (realized.sales > 1) "…" else "."}")
}
