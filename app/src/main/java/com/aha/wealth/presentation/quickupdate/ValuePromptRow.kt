package com.aha.wealth.presentation.quickupdate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.core.designsystem.commitAmountsThen
import com.aha.wealth.core.designsystem.rememberEnteredMoneyFormatter
import com.aha.wealth.core.designsystem.rememberMoneyFormatter
import com.aha.wealth.domain.asset.DecimalInput
import com.aha.wealth.domain.quickupdate.PromptAnswer
import com.aha.wealth.domain.quickupdate.ValuePrompt
import com.aha.wealth.domain.transaction.TransactionType
import com.aha.wealth.presentation.asset.AssetFormat
import com.aha.wealth.presentation.asset.detail.amountDigits
import com.aha.wealth.presentation.asset.form.AssetTextField
import com.aha.wealth.presentation.asset.form.DateField
import com.aha.wealth.presentation.asset.form.NumericInput
import com.aha.wealth.presentation.asset.form.ValuationDatePicker
import com.aha.wealth.presentation.transaction.TransactionField
import com.aha.wealth.presentation.transaction.messageFor
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** S-205, a total-value row (QP7): the change, what is already recorded, then the question, the form or the result. */
@Composable
internal fun ValuePromptRow(
    prompt: ValuePrompt,
    state: PromptState,
    date: LocalDate,
    actions: PromptActions,
) {
    val money = rememberMoneyFormatter()
    val deposit = prompt.remaining.signum() > 0
    Column(verticalArrangement = Arrangement.spacedBy(AhaSpace.xs)) {
        Text(prompt.assetName, style = MaterialTheme.typography.titleSmall)
        Text(
            text =
                prompt.percent?.let {
                    val sign = if (it.signum() < 0) "−" else "+"
                    stringResource(
                        R.string.prompt_value_change,
                        money(prompt.before.value),
                        money(prompt.after),
                        sign + AssetFormat.percent(it.abs()),
                    )
                }
                    ?: stringResource(
                        R.string.prompt_value_change_no_percent,
                        money(prompt.before.value),
                        money(prompt.after),
                    ),
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ExplainedLine(prompt, money)
        when (state) {
            PromptState.Asking -> Question(prompt, deposit, money, actions)
            is PromptState.Editing -> ValueForm(prompt, state, deposit, date, actions)
            is PromptState.Recorded -> ValueRecorded(prompt.assetId, deposit, state.answer, actions)
            PromptState.Dismissed -> Unit
        }
    }
}

@Composable
private fun Question(
    prompt: ValuePrompt,
    deposit: Boolean,
    money: (java.math.BigDecimal) -> String,
    actions: PromptActions,
) {
    Text(stringResource(if (deposit) R.string.prompt_ask_deposit else R.string.prompt_ask_withdraw))
    Button(onClick = { actions.onRecord(prompt) }) {
        Text(
            stringResource(
                if (deposit) R.string.prompt_record_deposit_amount else R.string.prompt_record_withdraw_amount,
                money(prompt.remaining.abs()),
            ),
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(AhaSpace.sm)) {
        OutlinedButton(onClick = { actions.onOpenForm(prompt) }) { Text(stringResource(R.string.prompt_edit)) }
        TextButton(onClick = { actions.onDismiss(prompt.assetId) }) { Text(stringResource(R.string.prompt_dismiss)) }
    }
}

/** "Sửa số": the amount on the keypad (F-027), the date within the update's period (QP9) and what stays earnings. */
@Composable
private fun ValueForm(
    prompt: ValuePrompt,
    state: PromptState.Editing,
    deposit: Boolean,
    date: LocalDate,
    actions: PromptActions,
) {
    val answer = state.answer as PromptAnswer.Value
    val entered = rememberEnteredMoneyFormatter()
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    val change = { next: PromptAnswer.Value -> actions.onFormChange(prompt.assetId, next) }
    AssetTextField(
        value = answer.amount,
        onValueChange = { change(answer.copy(amount = it.amountDigits())) },
        label = stringResource(if (deposit) R.string.prompt_field_deposit else R.string.prompt_field_withdraw),
        error =
            state.errors
                ?.errors
                ?.messageFor(TransactionField.AMOUNT)
                ?.let { stringResource(it) },
        numeric = NumericInput.AMOUNT,
    )
    DateField(
        date = answer.date,
        error =
            state.errors?.dateOutsideUpdate?.let { stringResource(R.string.prompt_error_date, AssetFormat.date(it)) },
        onClick = { pickingDate = true },
        label = stringResource(R.string.prompt_field_date),
        hint = null,
    )
    prompt.remainderAfter(answer)?.let {
        Text(
            stringResource(R.string.prompt_remainder, signed(entered, it)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(AhaSpace.sm)) {
        Button(onClick = commitAmountsThen { actions.onRecord(prompt) }) {
            Text(stringResource(if (deposit) R.string.prompt_record_deposit else R.string.prompt_record_withdraw))
        }
        TextButton(onClick = { actions.onCancelForm(prompt.assetId) }) { Text(stringResource(R.string.action_cancel)) }
    }
    if (pickingDate) {
        ValuationDatePicker(
            date = answer.date,
            today = date,
            onPick = { change(answer.copy(date = it)) },
            onDismiss = { pickingDate = false },
        )
    }
}
