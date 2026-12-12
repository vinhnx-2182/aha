package com.aha.wealth.presentation.asset.category.form

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.core.designsystem.rememberMoneyFormatter

/** S-207: changing "Tính vào phần đầu tư" recalculates every period, so it asks first (F-101). */
@Composable
internal fun RecalculateDialog(
    groupName: String,
    question: CategoryFormDialog.ConfirmRecalculate,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val money = rememberMoneyFormatter()
    val emphasis = stringResource(R.string.category_recalculate_every_period)
    val effect =
        stringResource(
            if (question.turningOn) R.string.category_recalculate_turn_on else R.string.category_recalculate_turn_off,
            emphasis,
        )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.category_recalculate_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(AhaSpace.sm)) {
                if (question.trackedCount > 0) {
                    Text(
                        stringResource(
                            R.string.category_recalculate_held,
                            groupName,
                            question.trackedCount,
                            money(question.trackedTotal),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Text(emphasised(effect, emphasis), style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                val label =
                    if (question.turningOn) {
                        R.string.category_recalculate_confirm_on
                    } else {
                        R.string.category_recalculate_confirm_off
                    }
                Text(stringResource(label))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** [text] with its first [phrase] in bold, so the plain text stays one string for screen readers. */
private fun emphasised(
    text: String,
    phrase: String,
) = buildAnnotatedString {
    val start = text.indexOf(phrase)
    if (start < 0) {
        append(text)
    } else {
        append(text.substring(0, start))
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(phrase) }
        append(text.substring(start + phrase.length))
    }
}
