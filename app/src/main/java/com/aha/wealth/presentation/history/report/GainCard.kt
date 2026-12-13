package com.aha.wealth.presentation.history.report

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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.AhaRadius
import com.aha.wealth.core.designsystem.AhaSize
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.core.designsystem.AhaTheme
import com.aha.wealth.core.designsystem.AmountHero
import com.aha.wealth.core.designsystem.AmountVisibility
import com.aha.wealth.core.designsystem.LocalAmountVisibility
import com.aha.wealth.core.designsystem.rememberMoneyFormatter
import com.aha.wealth.domain.analytics.GainGap
import com.aha.wealth.domain.analytics.GainResult
import com.aha.wealth.domain.analytics.PeriodGap
import com.aha.wealth.presentation.asset.AssetFormat
import java.math.BigDecimal
import java.time.LocalDate

/**
 * S-202's "Đầu tư kiếm được" (GS4): the earned amount, the sum behind it (GS1) and a link to S-203; or "Chưa tính được"
 * with the reason (GS2) and no figure at all. [onOpenCalculation] gets the two days the figures were taken on.
 */
@Composable
internal fun GainCard(
    gain: GainResult,
    onOpenCalculation: (start: LocalDate, end: LocalDate) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(AhaRadius.card),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(AhaSpace.cardPadding), verticalArrangement = Arrangement.spacedBy(AhaSpace.sm)) {
            Text(
                stringResource(R.string.gain_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { heading() },
            )
            when (gain) {
                is GainResult.Available -> Figures(gain, onOpenCalculation)
                is GainResult.Unavailable -> Reason(gain.gap)
            }
        }
    }
}

@Composable
private fun Figures(
    gain: GainResult.Available,
    onOpenCalculation: (LocalDate, LocalDate) -> Unit,
) {
    val money = rememberMoneyFormatter()
    val signed = rememberSignedMoney()
    Text(
        rememberGainHeadline()(gain.gain),
        style = AmountHero,
        color = gainColor(gain.gain),
    )
    Text(
        stringResource(R.string.gain_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        SumRow(stringResource(R.string.gain_end, AssetFormat.date(gain.period.end)), money(gain.end.total))
        SumRow(stringResource(R.string.gain_start, AssetFormat.date(gain.period.start)), money(gain.start.total))
        SumRow(stringResource(R.string.gain_net), signed(gain.net), divider = false)
        Text(
            stringResource(R.string.gain_flows, money(gain.deposits), money(gain.withdrawals)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = AhaSpace.lg, bottom = AhaSpace.sm),
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        SumRow(
            stringResource(R.string.gain_result),
            signed(gain.gain),
            emphasis = gainColor(gain.gain),
            divider = false,
        )
    }
    TextButton(onClick = { onOpenCalculation(gain.period.start, gain.period.end) }) {
        Text(
            stringResource(R.string.gain_see_calculation),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, Modifier.size(AhaSize.iconSm))
    }
}

/** One label and its figure; [emphasis] is the colour of the closing "= Kiếm được" row, which is also bold. */
@Composable
private fun SumRow(
    label: String,
    value: String,
    emphasis: Color? = null,
    divider: Boolean = true,
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = AhaSpace.sm),
        horizontalArrangement = Arrangement.spacedBy(AhaSpace.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = emphasis?.let { FontWeight.Bold },
            color =
                if (emphasis ==
                    null
                ) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            modifier = Modifier.weight(1f),
        )
        Text(
            value,
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = if (emphasis == null) FontWeight.SemiBold else FontWeight.Bold,
            color = emphasis ?: MaterialTheme.colorScheme.onSurface,
        )
    }
    if (divider) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun Reason(gap: GainGap) {
    Text(
        stringResource(R.string.gain_unavailable),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
    )
    Text(
        gap.reasonText(),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun GainGap.reasonText(): String =
    when (this) {
        PeriodGap.NoUpdates -> stringResource(R.string.gain_gap_no_updates)
        is PeriodGap.SingleUpdate -> stringResource(R.string.gain_gap_single_update, AssetFormat.date(day))
        is PeriodGap.BeforeFirstUpdate -> stringResource(R.string.gain_gap_before_first_update, AssetFormat.date(day))
        GainGap.EmptyPortfolio -> stringResource(R.string.gain_gap_empty_portfolio)
    }

/** GS4: green for a gain, red for a loss, `onSurfaceVariant` for nothing. */
@Composable
internal fun gainColor(amount: BigDecimal): Color =
    when (amount.signum()) {
        1 -> AhaTheme.extendedColors.gain
        -1 -> AhaTheme.extendedColors.loss
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

/** GS4: "▲ +5.500.000 ₫", "▼ −1.000.000 ₫", "0 ₫"; hidden amounts drop the arrow and the sign too. */
@Composable
internal fun rememberGainHeadline(): (BigDecimal) -> String {
    val signed = rememberSignedMoney()
    val hidden = LocalAmountVisibility.current == AmountVisibility.HIDDEN
    return { amount ->
        val arrow =
            when {
                hidden -> ""
                amount.signum() > 0 -> "▲ "
                amount.signum() < 0 -> "▼ "
                else -> ""
            }
        arrow + signed(amount)
    }
}
