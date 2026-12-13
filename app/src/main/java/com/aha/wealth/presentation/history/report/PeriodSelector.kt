package com.aha.wealth.presentation.history.report

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.AhaChoiceChip
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.domain.analytics.AnalysisPeriod
import com.aha.wealth.domain.analytics.GainResult
import com.aha.wealth.domain.analytics.PeriodChoice
import com.aha.wealth.domain.analytics.PeriodGap
import com.aha.wealth.presentation.asset.AssetFormat

private val fixedPeriods =
    listOf(
        PeriodChoice.LastUpdate to R.string.analysis_period_last,
        PeriodChoice.Months(3) to R.string.analysis_period_three_months,
        PeriodChoice.Months(6) to R.string.analysis_period_six_months,
        PeriodChoice.YearToDate to R.string.analysis_period_year_to_date,
        PeriodChoice.Months(12) to R.string.analysis_period_one_year,
        PeriodChoice.All to R.string.analysis_period_all,
    )

/**
 * S-202's "Kỳ" block: the six fixed periods and "Tuỳ chọn" in one scrolling row, then the days the period really
 * covers (PD6) and, when it was cut (PD2), where the data starts. [gain] is null while it loads.
 */
@Composable
internal fun PeriodSelector(
    choice: PeriodChoice,
    gain: GainResult?,
    onChoiceChange: (PeriodChoice) -> Unit,
    onOpenCustom: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val group = stringResource(R.string.analysis_period_group)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(AhaSpace.sm)) {
        Text(
            stringResource(R.string.analysis_period_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() },
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(AhaSpace.sm),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .semantics { contentDescription = group }
                    .selectableGroup(),
        ) {
            fixedPeriods.forEach { (period, label) ->
                AhaChoiceChip(
                    selected = choice == period,
                    onClick = { onChoiceChange(period) },
                    label = stringResource(label),
                )
            }
            AhaChoiceChip(
                selected = choice is PeriodChoice.Custom,
                onClick = onOpenCustom,
                label = stringResource(R.string.analysis_period_custom),
                leadingIcon = painterResource(R.drawable.ic_calendar),
            )
        }
        gain?.periodShown()?.let { period -> PeriodLines(period) }
    }
}

@Composable
private fun PeriodLines(period: AnalysisPeriod) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Text(
        stringResource(
            R.string.analysis_period_range,
            AssetFormat.date(period.start),
            AssetFormat.date(period.end),
            period.updateCount,
        ),
        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
        color = muted,
    )
    if (period.truncated) {
        Text(
            stringResource(R.string.analysis_period_truncated, AssetFormat.date(period.start)),
            style = MaterialTheme.typography.bodySmall,
            color = muted,
        )
    }
}

/** The period to describe: the one the result was computed over, or the single update day that left no period. */
private fun GainResult.periodShown(): AnalysisPeriod? =
    when (this) {
        is GainResult.Available -> {
            period
        }

        is GainResult.Unavailable -> {
            period
                ?: (gap as? PeriodGap.SingleUpdate)?.let {
                    AnalysisPeriod(
                        it.day,
                        it.day,
                        PeriodChoice.LastUpdate,
                        false,
                        1,
                    )
                }
        }
    }
