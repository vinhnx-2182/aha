package com.aha.wealth.presentation.dashboard

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.AmountVisibility
import com.aha.wealth.core.designsystem.LocalAmountVisibility
import com.aha.wealth.domain.analytics.GainResult
import com.aha.wealth.presentation.asset.AssetFormat
import com.aha.wealth.presentation.history.report.rememberSignedMoney
import java.time.format.DateTimeFormatter

/**
 * "Phần đầu tư, từ dd/MM đến dd/MM/yyyy: đầu tư kiếm được …"; hidden amounts keep only the days. A stale share ends it
 * as a sentence of its own, so the warning does not rest on the icon and the colour alone.
 */
@Composable
internal fun cardDescription(
    gain: GainResult.Available,
    stalePercent: String?,
): String {
    val signed = rememberSignedMoney()
    val start = gain.period.start.format(dayMonth)
    val end = AssetFormat.date(gain.period.end)
    val sentence =
        if (LocalAmountVisibility.current == AmountVisibility.HIDDEN) {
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
    if (stalePercent == null) return sentence
    val stale =
        stringResource(R.string.investment_stale_value, stalePercent) + stringResource(R.string.investment_stale_rest)
    return stringResource(R.string.investment_description_with_stale, sentence, stale)
}
