package com.aha.wealth.presentation.asset.detail

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.aha.wealth.core.designsystem.AhaRadius
import com.aha.wealth.core.designsystem.AhaSpace

/** The building blocks of S-208's "Lãi / lỗ" part. */

@Composable
internal fun ProfitLossLine(
    @StringRes label: Int,
    value: @Composable () -> Unit,
) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AhaSpace.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(label),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        value()
    }
}

@Composable
internal fun ProfitLossNote(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A boxed sentence with its icon and one text button: no cost basis yet, or HP6's transfer. */
@Composable
internal fun ProfitLossNotice(
    @DrawableRes icon: Int,
    tint: Color,
    text: String,
    action: @Composable () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.background, shape = RoundedCornerShape(AhaRadius.md)) {
        Row(
            Modifier.padding(start = AhaSpace.md, end = AhaSpace.md, top = AhaSpace.md),
            horizontalArrangement = Arrangement.spacedBy(AhaSpace.md),
        ) {
            Icon(painterResource(icon), contentDescription = null, tint = tint)
            Column {
                Text(text, style = MaterialTheme.typography.bodyMedium)
                action()
            }
        }
    }
}

@Composable
internal fun profitLossValueStyle() = MaterialTheme.typography.titleSmall
