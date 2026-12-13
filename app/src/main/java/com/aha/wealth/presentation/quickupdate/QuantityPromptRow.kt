package com.aha.wealth.presentation.quickupdate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.core.designsystem.rememberMoneyFormatter
import com.aha.wealth.domain.asset.DecimalInput
import com.aha.wealth.domain.quickupdate.PromptAnswer
import com.aha.wealth.domain.quickupdate.QuantityPrompt
import com.aha.wealth.domain.transaction.TransactionType
import com.aha.wealth.presentation.asset.AssetFormat
import com.aha.wealth.presentation.asset.labelRes
import java.math.BigDecimal
import java.time.LocalDate

/** S-205, a quantity × price row (QP8): the quantities, what is already recorded, then the open form or the result. */
@Composable
internal fun QuantityPromptRow(
    prompt: QuantityPrompt,
    state: PromptState,
    date: LocalDate,
    actions: PromptActions,
) {
    val money = rememberMoneyFormatter()
    val unit = prompt.unit?.let { stringResource(it.labelRes) }.orEmpty()
    val buy = prompt.remainingQuantity.signum() > 0
    Column(verticalArrangement = Arrangement.spacedBy(AhaSpace.xs)) {
        Text(prompt.assetName, style = MaterialTheme.typography.titleSmall)
        Text(
            stringResource(
                R.string.prompt_quantity_change,
                AssetFormat.quantity(prompt.before.quantity ?: BigDecimal.ZERO),
                AssetFormat.quantity(prompt.afterQuantity),
                unit,
                money(prompt.price),
            ),
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        QuantityExplainedLine(prompt, unit)
        when (state) {
            is PromptState.Editing -> {
                Text(
                    stringResource(
                        if (buy) R.string.prompt_ask_buy else R.string.prompt_ask_sell,
                        AssetFormat.quantity(prompt.remainingQuantity.abs()),
                        unit,
                    ),
                )
                TradeForm(prompt, state, unit, date, actions)
            }

            is PromptState.Recorded -> {
                TradeRecorded(prompt.assetId, buy, state.answer, unit, actions)
            }

            PromptState.Asking, PromptState.Dismissed -> {
                Unit
            }
        }
    }
}

@Composable
private fun QuantityExplainedLine(
    prompt: QuantityPrompt,
    unit: String,
) {
    if (prompt.explainedBy.isEmpty()) return
    val single = prompt.explainedBy.singleOrNull()
    val explained = AssetFormat.quantity(prompt.explainedQuantity.abs())
    val remaining = signed(AssetFormat::quantity, prompt.remainingQuantity)
    val text =
        if (single != null) {
            val kind = if (single.type == TransactionType.BUY) R.string.prompt_kind_buy else R.string.prompt_kind_sell
            stringResource(
                R.string.prompt_explained_quantity_one,
                explained,
                unit,
                stringResource(kind),
                single.date.format(dayMonth),
                remaining,
            )
        } else {
            stringResource(R.string.prompt_explained_quantity_many, explained, unit, remaining)
        }
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** QP12: "✓ Đã ghi mua …" read out politely, with "Hoàn tác". */
@Composable
private fun TradeRecorded(
    assetId: String,
    buy: Boolean,
    answer: PromptAnswer,
    unit: String,
    actions: PromptActions,
) {
    val quantity = DecimalInput.parse((answer as PromptAnswer.Trade).quantity)?.let(AssetFormat::quantity).orEmpty()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(if (buy) R.string.prompt_recorded_buy else R.string.prompt_recorded_sell, quantity, unit),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
        )
        TextButton(onClick = { actions.onUndo(assetId) }) { Text(stringResource(R.string.prompt_undo)) }
    }
}
