package com.aha.wealth.presentation.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.AhaRadius
import com.aha.wealth.core.designsystem.AhaSize
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.core.designsystem.AmountLarge
import com.aha.wealth.core.designsystem.AmountVisibility
import com.aha.wealth.core.designsystem.LocalAmountVisibility
import com.aha.wealth.domain.analytics.AnalysisPeriod
import com.aha.wealth.domain.analytics.GainGap
import com.aha.wealth.domain.analytics.GainResult
import com.aha.wealth.domain.analytics.PeriodGap
import com.aha.wealth.presentation.asset.AssetFormat
import com.aha.wealth.presentation.history.report.gainColor
import com.aha.wealth.presentation.history.report.reasonText
import com.aha.wealth.presentation.history.report.rememberGainHeadline
import com.aha.wealth.presentation.history.report.rememberSignedMoney
import java.time.format.DateTimeFormatter

private val dayMonth = DateTimeFormatter.ofPattern("dd/MM")

/**
 * S-201's "Phần đầu tư" (GS4): what the investments earned since the last quick update, with the change and what the
 * owner put in, or "Chưa tính được". The whole card is one button to the report (S-202); with a figure it reads as
 * one sentence, and with amounts hidden the sentence still names the days.
 */
@Composable
internal fun InvestmentCard(
    gain: GainResult,
    onClick: () -> Unit,
) {
    val available = gain as? GainResult.Available
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(AhaRadius.card),
        modifier = Modifier.fillMaxWidth(),
    ) {
        val readsAsOne = available?.let { cardDescription(it) }
        Column(
            modifier =
                Modifier
                    .padding(AhaSpace.cardPadding)
                    .then(
                        if (readsAsOne !=
                            null
                        ) {
                            Modifier.clearAndSetSemantics { contentDescription = readsAsOne }
                        } else {
                            Modifier
                        },
                    ),
            verticalArrangement = Arrangement.spacedBy(AhaSpace.md),
        ) {
            Header(available?.period)
            if (available != null) Figures(available) else Unavailable((gain as GainResult.Unavailable).gap)
        }
    }
}

@Composable
private fun Header(period: AnalysisPeriod?) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AhaSpace.sm)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(AhaSpace.xxs)) {
            Text(stringResource(R.string.investment_title), style = MaterialTheme.typography.titleMedium)
            period?.let {
                Text(
                    stringResource(R.string.investment_since, it.start.format(dayMonth), AssetFormat.date(it.end)),
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Icon(
            painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(AhaSize.icon),
        )
    }
}

@Composable
private fun Figures(gain: GainResult.Available) {
    val signed = rememberSignedMoney()
    Column(verticalArrangement = Arrangement.spacedBy(AhaSpace.xs)) {
        Text(
            stringResource(R.string.gain_title),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(rememberGainHeadline()(gain.gain), style = AmountLarge, color = gainColor(gain.gain))
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AhaSpace.md)) {
        Figure(R.string.investment_change, signed(gain.change), Modifier.weight(1f))
        Figure(R.string.investment_net, signed(gain.net), Modifier.weight(1f))
    }
}

@Composable
private fun Figure(
    label: Int,
    value: String,
    modifier: Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(AhaSpace.xxs)) {
        Text(
            stringResource(label),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            value,
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** GS2 a and b say the same here: more quick updates are needed; any other gap gives its own reason. */
@Composable
private fun Unavailable(gap: GainGap) {
    val needsUpdates = gap == PeriodGap.NoUpdates || gap is PeriodGap.SingleUpdate
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(AhaRadius.input)) {
        Row(Modifier.fillMaxWidth().padding(AhaSpace.md), horizontalArrangement = Arrangement.spacedBy(AhaSpace.sm)) {
            Icon(
                painterResource(R.drawable.ic_info),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(AhaSize.icon),
            )
            Column(verticalArrangement = Arrangement.spacedBy(AhaSpace.xs)) {
                Text(
                    stringResource(R.string.gain_unavailable),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    if (needsUpdates) stringResource(R.string.investment_unavailable_reason) else gap.reasonText(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** "Phần đầu tư, từ dd/MM đến dd/MM/yyyy: đầu tư kiếm được …"; hidden amounts keep only the days. */
@Composable
private fun cardDescription(gain: GainResult.Available): String {
    val signed = rememberSignedMoney()
    val start = gain.period.start.format(dayMonth)
    val end = AssetFormat.date(gain.period.end)
    return if (LocalAmountVisibility.current == AmountVisibility.HIDDEN) {
        stringResource(R.string.investment_description_hidden, start, end)
    } else {
        stringResource(
            R.string.investment_description,
            start,
            end,
            signed(gain.gain),
            signed(gain.change),
            signed(gain.net),
        )
    }
}
