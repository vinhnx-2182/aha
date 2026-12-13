package com.aha.wealth.domain.quickupdate

import com.aha.wealth.domain.transaction.AssetTransaction
import com.aha.wealth.domain.transaction.TransactionError
import com.aha.wealth.domain.transaction.TransactionInput
import com.aha.wealth.domain.transaction.TransactionType
import java.time.LocalDate

/** F-103: what the owner confirms for a [CashFlowPrompt]; numbers stay text until the transaction rules read them. */
sealed interface PromptAnswer {
    /** For a [ValuePrompt]: a deposit or a withdrawal of [amount]. */
    data class Value(
        val amount: String,
        val date: LocalDate,
    ) : PromptAnswer

    /** For a [QuantityPrompt]: a purchase or a sale of [quantity] at [price]. */
    data class Trade(
        val quantity: String,
        val price: String,
        val fee: String,
        val date: LocalDate,
        val externalMoney: Boolean,
    ) : PromptAnswer
}

sealed interface PromptAnswerResult {
    data class Saved(
        val transaction: AssetTransaction,
    ) : PromptAnswerResult

    /** [errors] as T4 finds them; [dateOutsideUpdate] is the previous valuation's date when QP9's date rule fails. */
    data class Invalid(
        val errors: Set<TransactionError>,
        val dateOutsideUpdate: LocalDate?,
    ) : PromptAnswerResult

    /** The asset no longer exists. */
    data object NotFound : PromptAnswerResult
}

private const val NOTE = "Từ cập nhật nhanh"

/**
 * QP7, QP8: the transaction [answer] stands for. A deposit or a withdrawal follows the sign of [ValuePrompt.remaining],
 * a buy or a sale that of [QuantityPrompt.remainingQuantity]. An answer of the other kind is a programming error.
 */
internal fun transactionInput(
    prompt: CashFlowPrompt,
    answer: PromptAnswer,
): TransactionInput =
    when (prompt) {
        is ValuePrompt -> {
            require(answer is PromptAnswer.Value) { "A value prompt takes a value answer" }
            TransactionInput(
                type = if (prompt.remaining.signum() > 0) TransactionType.DEPOSIT else TransactionType.WITHDRAW,
                date = answer.date,
                amount = answer.amount,
                note = NOTE,
            )
        }

        is QuantityPrompt -> {
            require(answer is PromptAnswer.Trade) { "A quantity prompt takes a trade answer" }
            TransactionInput(
                type = if (prompt.remainingQuantity.signum() > 0) TransactionType.BUY else TransactionType.SELL,
                date = answer.date,
                quantity = answer.quantity,
                unitPrice = answer.price,
                fee = answer.fee,
                externalMoney = answer.externalMoney,
                note = NOTE,
            )
        }
    }
