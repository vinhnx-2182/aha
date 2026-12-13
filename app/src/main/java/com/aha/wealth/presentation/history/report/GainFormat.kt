package com.aha.wealth.presentation.history.report

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.aha.wealth.core.designsystem.AhaTheme
import com.aha.wealth.core.designsystem.AmountVisibility
import com.aha.wealth.core.designsystem.LocalAmountVisibility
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
