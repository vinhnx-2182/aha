package com.aha.wealth.core.designsystem

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.aha.wealth.R

/**
 * A read-only line holding amounts already formatted by [rememberMoneyFormatter]: while amounts are hidden, screen
 * readers hear "Số tiền đã ẩn" in place of each masked amount, as with [MoneyText] (F-009 H3).
 */
@Composable
fun AmountSentence(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null,
) {
    val masked = LocalAmountVisibility.current == AmountVisibility.HIDDEN && MaskedAmount.TEXT in text
    val spoken = text.replace(MaskedAmount.TEXT, stringResource(R.string.amount_hidden))
    Text(
        text = text,
        modifier = if (masked) modifier.semantics { contentDescription = spoken } else modifier,
        style = style,
        color = color,
        fontWeight = fontWeight,
        textAlign = textAlign,
    )
}
