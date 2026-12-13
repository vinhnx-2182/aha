package com.aha.wealth.presentation.history.report

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.AhaRadius
import com.aha.wealth.core.designsystem.AhaSize
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.core.designsystem.AhaTheme
import com.aha.wealth.domain.analytics.GainResult
import java.time.LocalDate

/**
 * S-202's "Độ tin cậy của số liệu" (DS7): what is stale, started, stopped, without cost or outside the portfolio, each
 * with the figures it touches. The stale and the started item open S-203 for the days of the period
 * ([onOpenCalculation]); the groups item opens the group list ([onOpenCategories]).
 */
@Composable
internal fun DataStatusCard(
    gain: GainResult,
    onOpenCalculation: (start: LocalDate, end: LocalDate) -> Unit,
    onOpenCategories: () -> Unit,
) {
    val period = gain.period
    val items =
        dataStatusItems(
            gain.dataStatus,
            period?.let { { onOpenCalculation(it.start, it.end) } },
            onOpenCategories,
        )
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(AhaRadius.card),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(AhaSpace.cardPadding), verticalArrangement = Arrangement.spacedBy(AhaSpace.xs)) {
            Text(
                stringResource(R.string.data_status_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            if (items.isEmpty()) {
                Text(
                    stringResource(R.string.data_status_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items.forEach { item ->
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ItemRow(item)
            }
        }
    }
}

@Composable
private fun ItemRow(item: DataStatusItem) {
    val tint =
        if (item.level ==
            ItemLevel.WARNING
        ) {
            AhaTheme.extendedColors.warning
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
    val tappable = item.onClick?.let { Modifier.clickable(role = Role.Button, onClick = it) } ?: Modifier
    Row(
        Modifier
            .fillMaxWidth()
            .then(tappable)
            .heightIn(min = AhaSize.touchTarget)
            .padding(vertical = AhaSpace.sm)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(AhaSpace.md),
    ) {
        Icon(
            painterResource(item.level.icon),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(AhaSize.icon),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(AhaSpace.xxs)) {
            Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                item.detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
