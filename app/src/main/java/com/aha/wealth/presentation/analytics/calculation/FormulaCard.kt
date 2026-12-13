package com.aha.wealth.presentation.analytics.calculation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.AhaRadius
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.core.designsystem.rememberMoneyFormatter
import com.aha.wealth.domain.analytics.GainResult
import com.aha.wealth.presentation.history.report.gainColor
import com.aha.wealth.presentation.history.report.rememberSignedMoney

/** "{cuối kỳ} − {đầu kỳ} − {nạp ròng} = {kiếm được}" with the real figures; a negative net reads "− (−x)". */
@Composable
internal fun FormulaCard(gain: GainResult.Available) {
    val money = rememberMoneyFormatter()
    val signed = rememberSignedMoney()
    val net =
        if (gain.net.signum() < 0) {
            stringResource(R.string.calc_negative_net, bare(money(gain.net.abs())))
        } else {
            bare(money(gain.net))
        }
    val result = signed(gain.gain)
    val sum =
        stringResource(R.string.calc_equation, bare(money(gain.end.total)), bare(money(gain.start.total)), net, result)
    val color = gainColor(gain.gain)
    CalculationCard {
        Text(
            stringResource(R.string.calc_formula_title),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            // The result closes the sum, so it is the last `result.length` characters.
            buildAnnotatedString {
                append(sum)
                addStyle(
                    SpanStyle(fontWeight = FontWeight.Bold, color = color),
                    sum.length - result.length,
                    sum.length,
                )
            },
            style = MaterialTheme.typography.titleSmall,
        )
    }
}

/** The money without its closing "₫", for the operands of the sum. */
private fun bare(formatted: String): String = formatted.substringBeforeLast(' ')

@Composable
internal fun CalculationCard(content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(AhaRadius.card),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(AhaSpace.cardPadding), verticalArrangement = Arrangement.spacedBy(AhaSpace.sm)) {
            content()
        }
    }
}
