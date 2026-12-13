package com.aha.wealth.presentation.quickupdate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.AhaSize
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.core.designsystem.AhaTheme
import com.aha.wealth.core.designsystem.commitAmountsThen
import com.aha.wealth.core.designsystem.rememberEnteredMoneyFormatter
import com.aha.wealth.domain.asset.DecimalInput
import com.aha.wealth.domain.quickupdate.PromptAnswer
import com.aha.wealth.domain.quickupdate.QuantityPrompt
import com.aha.wealth.presentation.asset.AssetFormat
import com.aha.wealth.presentation.asset.detail.amountDigits
import com.aha.wealth.presentation.asset.detail.decimal
import com.aha.wealth.presentation.asset.form.AssetTextField
import com.aha.wealth.presentation.asset.form.DateField
import com.aha.wealth.presentation.asset.form.NumericInput
import com.aha.wealth.presentation.asset.form.ValuationDatePicker
import com.aha.wealth.presentation.transaction.TransactionField
import com.aha.wealth.presentation.transaction.messageFor
import java.time.LocalDate

/** QP8, QP9: where the money comes from or goes, the trade's numbers and date, what it amounts to, then the buttons. */
@Composable
internal fun TradeForm(
    prompt: QuantityPrompt,
    state: PromptState.Editing,
    unit: String,
    date: LocalDate,
    actions: PromptActions,
) {
    val answer = state.answer as PromptAnswer.Trade
    val buy = prompt.remainingQuantity.signum() > 0
    val errors = state.errors?.errors.orEmpty()
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    val change = { next: PromptAnswer.Trade -> actions.onFormChange(prompt.assetId, next) }
    MoneySource(buy, answer.externalMoney) { change(answer.copy(externalMoney = it)) }
    AssetTextField(
        value = answer.quantity,
        onValueChange = { change(answer.copy(quantity = it.decimal())) },
        label = stringResource(R.string.prompt_field_quantity),
        error = errors.messageFor(TransactionField.QUANTITY)?.let { stringResource(it) },
        numeric = NumericInput.QUANTITY,
    )
    val held = prompt.before.quantity
    val sold = DecimalInput.parse(answer.quantity)
    if (!buy && held != null && sold != null && sold > held) {
        Text(
            stringResource(R.string.transaction_oversold, AssetFormat.quantity(held), unit),
            style = MaterialTheme.typography.bodySmall,
            color = AhaTheme.extendedColors.warning,
        )
    }
    AssetTextField(
        value = answer.price,
        onValueChange = { change(answer.copy(price = it.amountDigits())) },
        label = stringResource(if (prompt.isFund) R.string.asset_form_unit_price_fund else R.string.prompt_field_price),
        error = errors.messageFor(TransactionField.PRICE)?.let { stringResource(it) },
        numeric = NumericInput.AMOUNT,
    )
    AssetTextField(
        value = answer.fee,
        onValueChange = { change(answer.copy(fee = it.amountDigits())) },
        label = stringResource(R.string.prompt_field_fee),
        error = errors.messageFor(TransactionField.FEE)?.let { stringResource(it) },
        numeric = NumericInput.AMOUNT,
    )
    DateField(
        date = answer.date,
        error =
            state.errors?.dateOutsideUpdate?.let {
                stringResource(
                    R.string.prompt_error_date,
                    AssetFormat.date(it),
                )
            },
        onClick = { pickingDate = true },
        label = stringResource(R.string.prompt_field_date),
        hint = null,
    )
    TotalLine(prompt, answer, buy)
    Row(horizontalArrangement = Arrangement.spacedBy(AhaSpace.sm)) {
        Button(onClick = commitAmountsThen { actions.onRecord(prompt) }) {
            Text(stringResource(if (buy) R.string.prompt_record_buy else R.string.prompt_record_sell))
        }
        TextButton(onClick = { actions.onDismiss(prompt.assetId) }) {
            Text(stringResource(if (buy) R.string.prompt_dismiss_buy else R.string.prompt_dismiss_sell))
        }
    }
    Text(
        stringResource(if (buy) R.string.prompt_hint_buy else R.string.prompt_hint_sell),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (pickingDate) {
        ValuationDatePicker(
            date = answer.date,
            today = date,
            onPick = { change(answer.copy(date = it)) },
            onDismiss = { pickingDate = false },
        )
    }
}

/** A named radio group: new money or money already in the portfolio for a buy, taken out or kept for a sale. */
@Composable
private fun MoneySource(
    buy: Boolean,
    externalMoney: Boolean,
    onChange: (Boolean) -> Unit,
) {
    val title = stringResource(if (buy) R.string.prompt_source_buy else R.string.prompt_source_sell)
    val outside = stringResource(if (buy) R.string.prompt_source_buy_new else R.string.prompt_source_sell_out)
    val inside = stringResource(if (buy) R.string.prompt_source_buy_held else R.string.prompt_source_sell_keep)
    Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Column(Modifier.selectableGroup().semantics { contentDescription = title }) {
        listOf(true to outside, false to inside).forEach { (external, label) ->
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = AhaSize.touchTarget)
                        .selectable(
                            selected = externalMoney == external,
                            role = Role.RadioButton,
                        ) { onChange(external) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AhaSpace.md),
            ) {
                RadioButton(selected = externalMoney == external, onClick = null)
                Text(label, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

/** "Thành tiền **{amount}** · …": whether the trade counts as money in or out, worked out from what is typed (H6). */
@Composable
private fun TotalLine(
    prompt: QuantityPrompt,
    answer: PromptAnswer.Trade,
    buy: Boolean,
) {
    val amount = prompt.amountOf(answer) ?: return
    val entered = rememberEnteredMoneyFormatter()
    val tail =
        stringResource(
            when {
                buy && answer.externalMoney -> R.string.prompt_trade_buy_new
                buy -> R.string.prompt_trade_buy_held
                answer.externalMoney -> R.string.prompt_trade_sell_out
                else -> R.string.prompt_trade_sell_keep
            },
        )
    val label = stringResource(R.string.prompt_trade_total)
    Text(
        buildAnnotatedString {
            append("$label ")
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(entered(amount)) }
            append(" · $tail")
        },
        style = MaterialTheme.typography.bodyMedium,
    )
}
