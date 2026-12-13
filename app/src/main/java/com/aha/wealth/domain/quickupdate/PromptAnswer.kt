package com.aha.wealth.domain.quickupdate

import com.aha.wealth.domain.transaction.AssetTransaction
import com.aha.wealth.domain.transaction.TransactionError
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
