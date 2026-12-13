package com.aha.wealth.presentation.analytics.calculation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.AhaSize
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.core.designsystem.rememberMoneyFormatter
import com.aha.wealth.domain.analytics.GainResult
import com.aha.wealth.domain.portfolio.PortfolioAssetValue
import com.aha.wealth.domain.portfolio.PortfolioValueOn
import com.aha.wealth.presentation.asset.AssetFormat
import java.time.LocalDate

internal const val ASSET_ROW_TAG = "calculationAssetRow"

/** "Giá trị danh mục": what the portfolio was worth at each end, and a list of the assets behind each number. */
@Composable
internal fun PortfolioValueSection(gain: GainResult.Available) {
    var startOpen by rememberSaveable { mutableStateOf(false) }
    var endOpen by rememberSaveable { mutableStateOf(false) }
    CalculationCard {
        Text(
            stringResource(R.string.calc_values_title),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() },
        )
        ValueRow(
            title = stringResource(R.string.calc_start_row, AssetFormat.date(gain.start.day)),
            subtitle =
                withStaleCount(
                    stringResource(R.string.calc_start_assets, gain.start.assets.size),
                    gain.dataStatus.staleAtStart
                        ?.assets
                        ?.size,
                ),
            value = gain.start,
            open = startOpen,
            onToggle = { startOpen = !startOpen },
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        ValueRow(
            title = stringResource(R.string.calc_end_row, AssetFormat.date(gain.end.day)),
            subtitle =
                withStaleCount(
                    stringResource(R.string.calc_end_assets, gain.end.assets.size),
                    gain.dataStatus.staleAtEnd
                        ?.assets
                        ?.size,
                ),
            value = gain.end,
            open = endOpen,
            onToggle = { endOpen = !endOpen },
        )
    }
}

/** DS2: "… · {m} tài sản là số liệu cũ (xem dưới)" when [stale] assets of the day are stale. */
@Composable
private fun withStaleCount(
    subtitle: String,
    stale: Int?,
): String =
    if (stale == null ||
        stale == 0
    ) {
        subtitle
    } else {
        stringResource(R.string.calc_line, subtitle, stringResource(R.string.calc_stale_count, stale))
    }

@Composable
private fun ValueRow(
    title: String,
    subtitle: String,
    value: PortfolioValueOn,
    open: Boolean,
    onToggle: () -> Unit,
) {
    val money = rememberMoneyFormatter()
    val actionLabel = stringResource(if (open) R.string.calc_collapse else R.string.calc_expand)
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = actionLabel, role = Role.Button, onClick = onToggle)
                .padding(vertical = AhaSpace.sm),
            horizontalArrangement = Arrangement.spacedBy(AhaSpace.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                money(value.total),
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
            )
            Icon(
                painterResource(if (open) R.drawable.ic_chevron_up else R.drawable.ic_chevron_down),
                contentDescription = null,
                modifier = Modifier.size(AhaSize.iconSm),
            )
        }
        if (open) {
            value.assets
                .sortedWith(compareByDescending<PortfolioAssetValue> { it.valuation.value }.thenBy { it.asset.name })
                .forEach { AssetRow(it.asset.name, it.valuation.date, money(it.valuation.value)) }
        }
    }
}

@Composable
private fun AssetRow(
    name: String,
    markedOn: LocalDate,
    value: String,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .testTag(ASSET_ROW_TAG)
            .semantics(mergeDescendants = true) {}
            .padding(start = AhaSpace.md, top = AhaSpace.xs, bottom = AhaSpace.xs),
        horizontalArrangement = Arrangement.spacedBy(AhaSpace.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyMedium)
            Text(
                stringResource(R.string.calc_asset_mark, AssetFormat.date(markedOn)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"))
    }
}
