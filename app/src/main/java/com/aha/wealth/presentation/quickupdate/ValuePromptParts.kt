package com.aha.wealth.presentation.quickupdate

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
import com.aha.wealth.core.designsystem.rememberMoneyFormatter
import com.aha.wealth.domain.asset.DecimalInput
import com.aha.wealth.domain.quickupdate.PromptAnswer
import com.aha.wealth.domain.quickupdate.ValuePrompt
import com.aha.wealth.domain.transaction.TransactionType
import java.math.BigDecimal
import java.time.format.DateTimeFormatter

/** "15/11" in the "Đã trừ …" lines. */
internal val dayMonth: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM")

/** QP3 on S-205: "Đã trừ … Phần còn lại: …" when transactions already explain part of the change. */
@Composable
internal fun ExplainedLine(
    prompt: ValuePrompt,
    money: (BigDecimal) -> String,
) {
    val single = prompt.explainedBy.singleOrNull()
    val text =
        when {
            prompt.explainedBy.isEmpty() -> {
                return
            }

            single != null -> {
                val kind =
                    when (single.type) {
                        TransactionType.DEPOSIT -> R.string.prompt_kind_deposit
                        TransactionType.WITHDRAW -> R.string.prompt_kind_withdraw
                        else -> R.string.prompt_kind_transfer
                    }
                stringResource(
                    R.string.prompt_explained_one,
                    money(prompt.explained.abs()),
                    stringResource(kind),
                    single.date.format(dayMonth),
                    signed(money, prompt.remaining),
                )
            }

            else -> {
                stringResource(
                    R.string.prompt_explained_many,
                    money(prompt.explained.abs()),
                    signed(money, prompt.remaining),
                )
            }
        }
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** QP12: "✓ Đã ghi …" read out politely, with "Hoàn tác". */
@Composable
internal fun ValueRecorded(
    assetId: String,
    deposit: Boolean,
    answer: PromptAnswer,
    actions: PromptActions,
) {
    // A recorded answer is a read-only result, so it follows "Ẩn số tiền" (F-009 H4).
    val money = rememberMoneyFormatter()
    val amount = DecimalInput.parse((answer as PromptAnswer.Value).amount)?.let(money).orEmpty()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(
                if (deposit) R.string.prompt_recorded_deposit else R.string.prompt_recorded_withdraw,
                amount,
            ),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
        )
        TextButton(onClick = { actions.onUndo(assetId) }) { Text(stringResource(R.string.prompt_undo)) }
    }
}
