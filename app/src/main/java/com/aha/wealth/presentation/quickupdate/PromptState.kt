package com.aha.wealth.presentation.quickupdate

import com.aha.wealth.domain.quickupdate.CashFlowPrompt
import com.aha.wealth.domain.quickupdate.PromptAnswer
import com.aha.wealth.domain.quickupdate.PromptAnswerResult
import com.aha.wealth.domain.quickupdate.QuantityPrompt
import com.aha.wealth.domain.quickupdate.ValuePrompt
import com.aha.wealth.domain.quickupdate.transactionInput
import com.aha.wealth.domain.transaction.TransactionRules
import java.math.BigDecimal
import java.time.LocalDate

/** Where one question of S-205 stands (QP11, QP12). */
sealed interface PromptState {
    /** A total-value row's question with its buttons. */
    data object Asking : PromptState

    /** The form, with what is typed in it; [errors] come from the last tap on the record button. */
    data class Editing(
        val answer: PromptAnswer,
        val errors: PromptAnswerResult.Invalid? = null,
    ) : PromptState

    data class Recorded(
        val transactionId: String,
        val answer: PromptAnswer,
    ) : PromptState

    data object Dismissed : PromptState

    companion object {
        /** QP7: a total-value row asks first; QP8: a quantity row opens with its form filled in. */
        fun initial(
            prompt: CashFlowPrompt,
            date: LocalDate,
        ): PromptState =
            when (prompt) {
                is ValuePrompt -> Asking
                is QuantityPrompt -> Editing(prompt.prefill(date))
            }
    }
}

/**
 * QP7, QP8: the numbers a form starts with, as the owner would type them. A purchase defaults to new money from
 * outside, a sale to money kept in the portfolio.
 */
fun CashFlowPrompt.prefill(date: LocalDate): PromptAnswer =
    when (this) {
        is ValuePrompt -> {
            PromptAnswer.Value(remaining.abs().toPlainString(), date)
        }

        is QuantityPrompt -> {
            PromptAnswer.Trade(
                quantity = remainingQuantity.abs().asTyped(),
                price = price.toPlainString(),
                fee = "0",
                date = date,
                externalMoney = remainingQuantity.signum() > 0,
            )
        }
    }

/** "Phần còn lại": the part of the change still counted as earnings, Δ − deposit or Δ + withdrawal; null while invalid. */
fun ValuePrompt.remainderAfter(answer: PromptAnswer.Value): BigDecimal? {
    val amount = TransactionRules.amount(transactionInput(this, answer)) ?: return null
    return if (remaining.signum() > 0) remaining - amount else remaining + amount
}

/** "Thành tiền": q × p + fee for a purchase, q × p − fee for a sale (T4); null while the numbers are not valid. */
fun QuantityPrompt.amountOf(answer: PromptAnswer.Trade): BigDecimal? =
    TransactionRules.amount(transactionInput(this, answer))

private fun BigDecimal.asTyped(): String =
    stripTrailingZeros()
        .let { if (it.scale() < 0) it.setScale(0) else it }
        .toPlainString()
        .replace('.', ',')
