package com.aha.wealth.presentation.history.report

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.AhaRadius
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.core.designsystem.AhaTheme
import com.aha.wealth.core.designsystem.rememberMoneyFormatter
import com.aha.wealth.domain.analytics.holding.HoldingGroup
import com.aha.wealth.domain.analytics.holding.HoldingRow
import com.aha.wealth.domain.analytics.holding.HoldingsReport
import com.aha.wealth.domain.analytics.holding.StoppedHoldings
import com.aha.wealth.domain.asset.ValuationMethod
import com.aha.wealth.presentation.asset.categoryColor
import com.aha.wealth.presentation.asset.label
import com.aha.wealth.presentation.asset.labelRes

/** Key of the stopped assets' line among the open ones; a group's key is its category id. */
private const val STOPPED_KEY = "stopped"

/**
 * S-209, place 5 of S-202: the profit or loss of each held asset since it was bought (HP7, HP8, HP9). A group opens to
 * its assets, the stopped assets' line to its list, and an asset opens S7.
 */
@Composable
internal fun HoldingsProfitLossCard(
    report: HoldingsReport,
    onOpenAsset: (assetId: String) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(AhaRadius.card),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(AhaSpace.cardPadding), verticalArrangement = Arrangement.spacedBy(AhaSpace.xs)) {
            Text(
                stringResource(R.string.holdings_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            if (report.groups.isEmpty()) {
                HoldingsHint(stringResource(R.string.holdings_empty))
            } else {
                HoldingsHint(stringResource(R.string.holdings_note, report.withCost, report.tracked))
                HoldingsTotals(report.unrealized, report.realized)
            }
            var open by rememberSaveable { mutableStateOf(emptyList<String>()) }
            val toggle = { key: String -> open = if (key in open) open - key else open + key }
            report.groups.forEach { group ->
                val key = group.category.id
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Group(group, open = key in open, onOpenAsset) { toggle(key) }
            }
            report.stopped?.let { stopped ->
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Stopped(stopped, open = STOPPED_KEY in open, onOpenAsset) { toggle(STOPPED_KEY) }
            }
        }
    }
}

@Composable
private fun Group(
    group: HoldingGroup,
    open: Boolean,
    onOpenAsset: (assetId: String) -> Unit,
    onToggle: () -> Unit,
) {
    val money = rememberMoneyFormatter()
    HoldingLine(
        title = group.category.label(),
        subline = stringResource(R.string.holdings_cost_value, money(group.cost), money(group.value)),
        gain = group.unrealized,
        percent = group.percent,
        realized = group.realized,
        modifier = Modifier.clickable(onClick = onToggle),
        dot = categoryColor(group.category.id),
    )
    if (open) group.assets.forEach { AssetLine(it, onOpenAsset) }
}

/** HP6 replaces the usual subline with a warning; otherwise the average cost per unit, or the cost basis. */
@Composable
private fun AssetLine(
    row: HoldingRow,
    onOpenAsset: (assetId: String) -> Unit,
) {
    val money = rememberMoneyFormatter()
    val figures = row.profitLoss
    val average = figures.averageCost
    val unit = row.unit
    val subline =
        when {
            figures.transfer != null -> {
                stringResource(R.string.holdings_transfer)
            }

            row.method == ValuationMethod.QUANTITY_PRICE && average != null && unit != null -> {
                stringResource(R.string.holdings_average_cost, money(average), stringResource(unit.labelRes))
            }

            else -> {
                figures.costBasis?.let { stringResource(R.string.holdings_cost, money(it)) }
            }
        }
    HoldingLine(
        title = row.name,
        subline = subline,
        sublineColor = if (figures.transfer != null) AhaTheme.extendedColors.warning else null,
        gain = figures.unrealized,
        percent = figures.percent,
        realized = figures.realized.amount,
        modifier = Modifier.clickable { onOpenAsset(row.assetId) },
        indent = true,
    )
}

/** HP8: "Tài sản đã ngừng theo dõi · Đã TH {±z}", opened to the stopped assets that locked in a profit or loss. */
@Composable
private fun Stopped(
    stopped: StoppedHoldings,
    open: Boolean,
    onOpenAsset: (assetId: String) -> Unit,
    onToggle: () -> Unit,
) {
    val signed = rememberSignedMoney()
    HoldingLine(
        title = stringResource(R.string.holdings_stopped, signed(stopped.realized)),
        modifier = Modifier.clickable(onClick = onToggle),
    )
    if (open) {
        stopped.assets.forEach { row ->
            HoldingLine(
                title = row.name,
                realized = row.profitLoss.realized.amount,
                showRealized = true,
                modifier = Modifier.clickable { onOpenAsset(row.assetId) },
                indent = true,
            )
        }
    }
}
