package com.aha.wealth.presentation.asset.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.AhaRadius
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.core.designsystem.MoneyText
import com.aha.wealth.domain.asset.AssetDetail
import com.aha.wealth.domain.asset.ValuationMethod
import com.aha.wealth.presentation.asset.AssetFormat
import com.aha.wealth.presentation.asset.labelRes

@Composable
internal fun AssetStats(
    detail: AssetDetail,
    withCosts: Boolean = true,
) {
    val asset = detail.asset
    val quantity = detail.current.quantity
    val unit = asset.unit
    val tiles =
        buildList<Pair<String, @Composable () -> Unit>> {
            if (asset.valuationMethod == ValuationMethod.QUANTITY_PRICE && quantity != null && unit != null) {
                val text =
                    stringResource(
                        R.string.asset_detail_quantity_value,
                        AssetFormat.quantity(quantity),
                        stringResource(unit.labelRes),
                    )
                add(stringResource(R.string.asset_detail_quantity) to { StatValue(text) })
            }
            detail.averageCost?.takeIf { withCosts }?.let {
                add(stringResource(R.string.asset_detail_average_cost) to { MoneyText(it, style = statStyle()) })
            }
            asset.costBasis?.takeIf { withCosts }?.let {
                add(stringResource(R.string.asset_detail_cost_basis) to { MoneyText(it, style = statStyle()) })
            }
        }
    Column(verticalArrangement = Arrangement.spacedBy(AhaSpace.sm)) {
        tiles.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(AhaSpace.sm)) {
                row.forEach { (label, value) -> StatTile(label, value, Modifier.weight(1f)) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun statStyle() = MaterialTheme.typography.titleMedium

@Composable
private fun StatValue(text: String) {
    Text(text = text, style = statStyle())
}

@Composable
private fun StatTile(
    label: String,
    value: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(AhaRadius.card),
        modifier = modifier.semantics(mergeDescendants = true) {},
    ) {
        Column(
            modifier = Modifier.padding(horizontal = AhaSpace.lg, vertical = AhaSpace.md),
            verticalArrangement = Arrangement.spacedBy(AhaSpace.xxs),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            value()
        }
    }
}
