package com.aha.wealth.presentation.quickupdate

import androidx.lifecycle.SavedStateHandle
import com.aha.wealth.domain.quickupdate.PromptAnswer
import java.time.LocalDate

/**
 * QP13 of F-103: each answered question of S-205 as one string in a [SavedStateHandle], so the form and what was
 * recorded survive the process being stopped. A question with no entry is still asked; errors are not kept.
 */
internal object PromptStateCodec {
    const val KEY = "cashFlowPrompt.states"

    private const val SEPARATOR = '\u001F'
    private const val EDITING = "E"
    private const val RECORDED = "R"
    private const val DISMISSED = "D"
    private const val VALUE = "V"
    private const val TRADE = "T"

    fun save(
        handle: SavedStateHandle,
        states: Map<String, PromptState>,
    ) {
        handle[KEY] =
            states.mapNotNullTo(ArrayList()) { (assetId, state) ->
                when (state) {
                    PromptState.Asking -> null
                    is PromptState.Editing -> listOf(assetId, EDITING, "") + answer(state.answer)
                    is PromptState.Recorded -> listOf(assetId, RECORDED, state.transactionId) + answer(state.answer)
                    PromptState.Dismissed -> listOf(assetId, DISMISSED, "")
                }?.joinToString(SEPARATOR.toString())
            }
    }

    fun restore(handle: SavedStateHandle): Map<String, PromptState> =
        handle
            .get<ArrayList<String>>(KEY)
            .orEmpty()
            .mapNotNull { line ->
                val parts = line.split(SEPARATOR)
                val (assetId, kind, transactionId) = parts
                val state =
                    when (kind) {
                        EDITING -> PromptState.Editing(answer(parts.drop(3)))
                        RECORDED -> PromptState.Recorded(transactionId, answer(parts.drop(3)))
                        DISMISSED -> PromptState.Dismissed
                        else -> return@mapNotNull null
                    }
                assetId to state
            }.toMap()

    private fun answer(answer: PromptAnswer): List<String> =
        when (answer) {
            is PromptAnswer.Value -> {
                listOf(VALUE, answer.amount, answer.date.toEpochDay().toString())
            }

            is PromptAnswer.Trade -> {
                listOf(
                    TRADE,
                    answer.quantity,
                    answer.price,
                    answer.fee,
                    answer.date.toEpochDay().toString(),
                    answer.externalMoney.toString(),
                )
            }
        }

    private fun answer(parts: List<String>): PromptAnswer =
        if (parts[0] == VALUE) {
            PromptAnswer.Value(parts[1], LocalDate.ofEpochDay(parts[2].toLong()))
        } else {
            PromptAnswer.Trade(
                parts[1],
                parts[2],
                parts[3],
                LocalDate.ofEpochDay(parts[4].toLong()),
                parts[5].toBoolean(),
            )
        }
}
