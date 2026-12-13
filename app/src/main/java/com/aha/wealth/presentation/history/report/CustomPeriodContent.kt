package com.aha.wealth.presentation.history.report

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.AhaRadius
import com.aha.wealth.core.designsystem.AhaSize
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.core.designsystem.AhaTheme
import com.aha.wealth.domain.analytics.AnalysisPeriod
import com.aha.wealth.domain.analytics.PeriodGap
import com.aha.wealth.domain.analytics.PeriodResolution
import com.aha.wealth.presentation.asset.AssetFormat
import com.aha.wealth.presentation.asset.form.DateField
import java.time.LocalDate

data class CustomPeriodActions(
    val onPickFrom: () -> Unit,
    val onPickTo: () -> Unit,
    val onApply: () -> Unit,
    val onCancel: () -> Unit,
)

@Composable
internal fun CustomPeriodContent(
    draft: CustomPeriodDraft,
    actions: CustomPeriodActions,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AhaSpace.screenPadding)
                .padding(bottom = AhaSpace.lg),
        verticalArrangement = Arrangement.spacedBy(AhaSpace.lg),
    ) {
        Text(
            stringResource(R.string.custom_period_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(AhaSpace.md)) {
            Box(Modifier.weight(1f)) {
                DateField(
                    draft.from,
                    null,
                    actions.onPickFrom,
                    stringResource(R.string.custom_period_from),
                    hint = null,
                )
            }
            Box(Modifier.weight(1f)) {
                DateField(draft.to, null, actions.onPickTo, stringResource(R.string.custom_period_to), hint = null)
            }
        }
        when (val resolution = draft.resolution) {
            is PeriodResolution.Resolved -> Preview(resolution.period)
            is PeriodResolution.Unresolved -> Error(resolution.gap.errorText(draft.to))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AhaSpace.sm, Alignment.End)) {
            TextButton(onClick = actions.onCancel) { Text(stringResource(R.string.action_cancel)) }
            Button(onClick = actions.onApply, enabled = draft.resolution is PeriodResolution.Resolved) {
                Text(stringResource(R.string.custom_period_apply))
            }
        }
    }
}

@Composable
private fun Preview(period: AnalysisPeriod) {
    Block {
        Text(
            stringResource(R.string.custom_period_preview_title),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            stringResource(
                R.string.custom_period_preview_range,
                AssetFormat.date(period.start),
                AssetFormat.date(period.end),
                period.updateCount,
            ),
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
        )
        Muted(stringResource(R.string.custom_period_preview_note))
        if (period.truncated) {
            Muted(
                stringResource(R.string.custom_period_preview_truncated, AssetFormat.date(period.start)),
            )
        }
    }
}

/** PD-E1 and PD-E2: a warning icon and a live region, so a screen reader says it as soon as it appears. */
@Composable
private fun Error(text: String) {
    Block(Modifier.semantics { liveRegion = LiveRegionMode.Assertive }) {
        Row(horizontalArrangement = Arrangement.spacedBy(AhaSpace.sm)) {
            Icon(
                painterResource(R.drawable.ic_warning),
                contentDescription = null,
                tint = AhaTheme.extendedColors.warning,
                modifier = Modifier.size(AhaSize.icon),
            )
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun Block(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(AhaRadius.input),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(AhaSpace.md), verticalArrangement = Arrangement.spacedBy(AhaSpace.xs)) { content() }
    }
}

@Composable
private fun Muted(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** E2 names the update both days fall on; E1, and no update at all, name the end day that has nothing before it. */
@Composable
private fun PeriodGap.errorText(to: LocalDate): String =
    when (this) {
        is PeriodGap.SingleUpdate -> {
            stringResource(R.string.custom_period_error_same_update, AssetFormat.date(day))
        }

        is PeriodGap.BeforeFirstUpdate, PeriodGap.NoUpdates -> {
            stringResource(R.string.gain_gap_before_first_update, AssetFormat.date(to))
        }
    }
