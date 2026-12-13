package com.aha.wealth.presentation.analytics.calculation

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.AhaSize
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.core.designsystem.AhaTheme
import com.aha.wealth.core.designsystem.rememberMoneyFormatter
import com.aha.wealth.domain.analytics.StaleAsset
import com.aha.wealth.domain.analytics.StaleAt
import com.aha.wealth.presentation.asset.AssetFormat

/**
 * S-203's "Số liệu cũ ở cuối kỳ" or "Số liệu cũ ở đầu kỳ" (DS2) under [title]: a row per asset of [stale], in the
 * order given (largest value first), with its age on that day, the mark it rests on and its threshold. A row opens S7.
 */
@Composable
internal fun StaleSection(
    @StringRes title: Int,
    stale: StaleAt,
    onOpenAsset: (assetId: String) -> Unit,
) {
    val warning = AhaTheme.extendedColors.warning
    CalculationCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AhaSpace.sm)) {
            Icon(
                painterResource(R.drawable.ic_warning),
                contentDescription = null,
                tint = warning,
                modifier = Modifier.size(AhaSize.iconSm),
            )
            Text(
                stringResource(title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { heading() },
            )
        }
        stale.assets.forEach { StaleRow(it) { onOpenAsset(it.asset.id) } }
    }
}

@Composable
private fun StaleRow(
    stale: StaleAsset,
    onClick: () -> Unit,
) {
    val money = rememberMoneyFormatter()
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = AhaSize.touchTarget)
            .padding(vertical = AhaSpace.xs),
        horizontalArrangement = Arrangement.spacedBy(AhaSpace.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(titleOf(stale), style = MaterialTheme.typography.bodyMedium)
            Text(
                stringResource(
                    R.string.calc_stale_mark,
                    AssetFormat.date(stale.valuationDate),
                    stale.thresholdDays,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            money(stale.value),
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** "{tài sản} · {n} ngày", the age in the warning colour and bold. */
@Composable
private fun titleOf(stale: StaleAsset): AnnotatedString {
    val age = stringResource(R.string.calc_stale_age, stale.ageDays)
    val line = stringResource(R.string.calc_line, stale.asset.name, age)
    return buildAnnotatedString {
        append(line.removeSuffix(age))
        withStyle(SpanStyle(color = AhaTheme.extendedColors.warning, fontWeight = FontWeight.SemiBold)) { append(age) }
    }
}
