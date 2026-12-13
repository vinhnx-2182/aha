package com.aha.wealth.presentation.quickupdate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.AhaRadius
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.domain.quickupdate.CashFlowPrompt
import com.aha.wealth.domain.quickupdate.PromptAnswer
import com.aha.wealth.domain.quickupdate.QuantityPrompt
import com.aha.wealth.domain.quickupdate.ValuePrompt
import java.math.BigDecimal
import java.time.LocalDate

class PromptActions(
    val onRecord: (CashFlowPrompt) -> Unit = {},
    val onOpenForm: (CashFlowPrompt) -> Unit = {},
    val onFormChange: (assetId: String, answer: PromptAnswer) -> Unit = { _, _ -> },
    val onCancelForm: (assetId: String) -> Unit = {},
    val onDismiss: (assetId: String) -> Unit = {},
    val onUndo: (assetId: String) -> Unit = {},
)

/** S-205 of F-103: one row per question not dismissed, in the order of S8; nothing when none is left (QP13). */
@Composable
internal fun CashFlowPromptCard(
    prompts: List<CashFlowPrompt>,
    date: LocalDate,
    states: Map<String, PromptState>,
    actions: PromptActions,
) {
    val shown =
        prompts
            .map { it to (states[it.assetId] ?: PromptState.initial(it, date)) }
            .filter { (_, state) -> state != PromptState.Dismissed }
    if (shown.isEmpty()) return
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(AhaRadius.card),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(AhaSpace.cardPadding), verticalArrangement = Arrangement.spacedBy(AhaSpace.sm)) {
            Text(
                stringResource(R.string.prompt_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                stringResource(R.string.prompt_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            shown.forEach { (prompt, state) ->
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                when (prompt) {
                    is ValuePrompt -> ValuePromptRow(prompt, state, date, actions)
                    is QuantityPrompt -> QuantityPromptRow(prompt, state, date, actions)
                }
            }
        }
    }
}

/** "+3.000.000 ₫" / "−750.000 ₫": a change with its sign; 0 has none. */
internal fun signed(
    money: (BigDecimal) -> String,
    value: BigDecimal,
): String =
    when (value.signum()) {
        1 -> "+" + money(value)
        -1 -> "−" + money(value.abs())
        else -> money(value)
    }
