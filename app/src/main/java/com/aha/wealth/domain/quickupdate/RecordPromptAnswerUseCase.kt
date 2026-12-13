package com.aha.wealth.domain.quickupdate

import com.aha.wealth.core.common.Clock
import com.aha.wealth.core.common.IdGenerator
import com.aha.wealth.domain.asset.AssetRepository
import com.aha.wealth.domain.transaction.TransactionError
import com.aha.wealth.domain.transaction.TransactionInput
import com.aha.wealth.domain.transaction.TransactionRepository
import com.aha.wealth.domain.transaction.TransactionRules
import com.aha.wealth.domain.transaction.TransactionType
import com.aha.wealth.domain.transaction.costBasisAfter
import com.aha.wealth.domain.transaction.toTransaction
import java.time.LocalDate
import javax.inject.Inject

/**
 * F-103 QP7–QP10: records the transaction the owner confirmed for a prompt. Its cost moves by T6 against the
 * valuation before the update (QP10), with no T7 suggestion since the update already wrote the valuation.
 */
class RecordPromptAnswerUseCase @Inject constructor(
    private val assets: AssetRepository,
    private val transactions: TransactionRepository,
    private val idGenerator: IdGenerator,
    private val clock: Clock,
) {
    suspend operator fun invoke(
        quickUpdateDate: LocalDate,
        prompt: CashFlowPrompt,
        answer: PromptAnswer,
    ): PromptAnswerResult {
        val input = input(prompt, answer)
        // QP9: the date window (previous valuation, update] replaces T4's "not in the future".
        val errors = TransactionRules.validate(input, quickUpdateDate) - TransactionError.DateInFuture
        val previousDate = prompt.before.valuationDate
        val dateOutside = !input.date.isAfter(previousDate) || input.date.isAfter(quickUpdateDate)
        if (errors.isNotEmpty() || dateOutside) {
            return PromptAnswerResult.Invalid(errors, previousDate.takeIf { dateOutside })
        }

        val asset = assets.get(prompt.assetId) ?: return PromptAnswerResult.NotFound
        val now = clock.nowMillis()
        val transaction = input.toTransaction(idGenerator.newId(), asset.id, asset.costBasis, prompt.before, now, now)
        transactions.record(transaction, transaction.costBasisAfter(asset.costBasis))
        return PromptAnswerResult.Saved(transaction)
    }

    private fun input(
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

    private companion object {
        const val NOTE = "Từ cập nhật nhanh"
    }
}
