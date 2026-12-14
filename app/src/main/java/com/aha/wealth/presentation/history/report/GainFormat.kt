package com.aha.wealth.presentation.history.report

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.aha.wealth.core.designsystem.AhaTheme
import com.aha.wealth.core.designsystem.AmountVisibility
import com.aha.wealth.core.designsystem.LocalAmountVisibility
import com.aha.wealth.presentation.asset.AssetFormat
import java.math.BigDecimal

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

/** "+14,0%", "−2,0%", "0,0%": the sign is written, so the colour is never the only cue; shown even with amounts hidden. */
internal fun signedPercent(percent: BigDecimal): String {
    val sign =
        when (percent.signum()) {
            1 -> "+"
            -1 -> "−"
            else -> ""
        }
    return "$sign${AssetFormat.percent(percent.abs())}%"
}
