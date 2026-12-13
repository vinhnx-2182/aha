package com.aha.wealth.presentation.quickupdate

import androidx.lifecycle.SavedStateHandle
import com.aha.wealth.domain.quickupdate.QuantityPrompt
import com.aha.wealth.domain.transaction.TransactionStatus
import com.aha.wealth.domain.transaction.TransactionType
import com.aha.wealth.domain.transaction.testTransaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

/** F-103 QP13: the result of a quick update, its questions included, survive the process being stopped. */
class QuickUpdateSummaryCodecTest {
    @Test
    fun aSummaryWithEveryKindOfQuestionComesBackEqual() {
        val handle = SavedStateHandle()

        QuickUpdateSummaryCodec.save(handle, promptSummary)

        assertEquals(promptSummary, QuickUpdateSummaryCodec.restore(handle))
    }

    @Test
    fun nullsAndATransferAndACanceledTransactionComeBackEqual() {
        val handle = SavedStateHandle()
        val transferIn =
            testTransaction(
                TransactionType.TRANSFER,
                "1000000",
                id = "t",
                assetId = "other",
                counterAssetId = "abc",
                status = TransactionStatus.CANCELED,
            )
        val buy =
            testTransaction(
                TransactionType.BUY,
                "2375000",
                id = "b",
                assetId = "abc",
                date = LocalDate.of(2026, 11, 20),
                quantity = "25.5",
                unitPrice = "95000",
                fee = "0",
                externalMoney = true,
            )
        val prompt: QuantityPrompt =
            abcPrompt.copy(
                unit = null,
                explainedQuantity = BigDecimal("25.5"),
                explainedBy = listOf(buy, transferIn),
                remainingQuantity = BigDecimal("24.5"),
            )
        val summary = promptSummary.copy(prompts = listOf(prompt, bookAPrompt.copy(percent = null)))

        QuickUpdateSummaryCodec.save(handle, summary)

        assertEquals(summary, QuickUpdateSummaryCodec.restore(handle))
    }

    @Test
    fun nothingSavedRestoresNothing() {
        assertNull(QuickUpdateSummaryCodec.restore(SavedStateHandle()))
    }
}
