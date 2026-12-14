package com.aha.wealth.presentation.history.report

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.AhaSize
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.core.designsystem.AmountSentence
import java.math.BigDecimal

/** S-209's two totals (HP8): "Chưa thực hiện {±x}" and "Đã thực hiện {±y}", or "—" without any. */
@Composable
internal fun HoldingsTotals(
    unrealized: BigDecimal?,
    realized: BigDecimal?,
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = AhaSpace.sm),
        horizontalArrangement = Arrangement.spacedBy(AhaSpace.lg),
    ) {
        Total(R.string.holdings_unrealized, unrealized, Modifier.weight(1f))
        Total(R.string.holdings_realized, realized, Modifier.weight(1f))
    }
}

@Composable
private fun Total(
    label: Int,
    amount: BigDecimal?,
    modifier: Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(AhaSpace.xxs)) {
        Text(
            stringResource(label),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AmountSentence(
            amount?.let { rememberSignedMoney()(it) } ?: stringResource(R.string.profit_loss_none),
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            color = amount?.let { gainColor(it) } ?: MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * One line of S-209: [title] with an optional [subline], and on the right "{±x} ({±x,x}%)" over "Đã TH {±y}". [gain]
 * is null on the stopped assets' lines, which show only what was realized when [showRealized] is set.
 */
@Composable
internal fun HoldingLine(
    title: String,
    modifier: Modifier = Modifier,
    subline: String? = null,
    sublineColor: Color? = null,
    gain: BigDecimal? = null,
    percent: BigDecimal? = null,
    realized: BigDecimal? = null,
    showRealized: Boolean = gain != null,
    dot: Color? = null,
    indent: Boolean = false,
) {
    val signed = rememberSignedMoney()
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = AhaSize.touchTarget)
            .then(if (indent) Modifier.padding(start = AhaSpace.lg) else Modifier)
            .padding(vertical = AhaSpace.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AhaSpace.sm),
    ) {
        dot?.let { Box(Modifier.size(AhaSize.iconSm / 2).background(it, CircleShape)) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(AhaSpace.xxs)) {
            AmountSentence(title, style = MaterialTheme.typography.bodyLarge)
            subline?.let {
                AmountSentence(
                    it,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = sublineColor ?: MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(AhaSpace.xxs)) {
            gain?.let {
                val amount = signed(it)
                AmountSentence(
                    percent?.let { p -> stringResource(R.string.holdings_gain_percent, amount, signedPercent(p)) }
                        ?: amount,
                    style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = gainColor(it),
                    textAlign = TextAlign.End,
                )
            }
            if (showRealized) {
                val text = realized?.let { signed(it) } ?: stringResource(R.string.profit_loss_none)
                AmountSentence(
                    stringResource(R.string.holdings_realized_short, text),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun HoldingsHint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
