package com.aha.wealth.domain.quickupdate

import com.aha.wealth.domain.asset.AssetStatus
import com.aha.wealth.domain.asset.AssetUnit
import com.aha.wealth.domain.transaction.TransactionStatus
import com.aha.wealth.domain.transaction.TransactionType
import com.aha.wealth.domain.transaction.testTransaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

/** F-103 QP1 to QP5: which edited rows quick update asks about, after the recorded transactions are taken off. */
class CashFlowPromptRulesTest {
    private val previous = LocalDate.of(2026, 10, 10)
    private val updateDate = LocalDate.of(2026, 12, 10)
    private val twoPercent = BigDecimal("2")

    private fun total(
        id: String,
        before: String,
        previousDate: LocalDate = previous,
    ) = depositRow(id, date = previousDate, value = before)

    private fun ask(
        row: QuickUpdateRow,
        entry: RowEntry,
        transactions: List<com.aha.wealth.domain.transaction.AssetTransaction> = emptyList(),
        threshold: BigDecimal = twoPercent,
        inPortfolio: Boolean = true,
    ) = CashFlowPromptRules.promptFor(row, entry, updateDate, inPortfolio, transactions, threshold)

    private fun valuePrompt(
        row: QuickUpdateRow,
        after: String,
        transactions: List<com.aha.wealth.domain.transaction.AssetTransaction> = emptyList(),
        threshold: BigDecimal = twoPercent,
    ) = ask(row, RowEntry.Edited(after), transactions, threshold) as ValuePrompt?

    private fun deposit(
        assetId: String,
        amount: String,
        date: LocalDate,
        type: TransactionType = TransactionType.DEPOSIT,
        status: TransactionStatus = TransactionStatus.ACTIVE,
        id: String = "tx-$assetId-$date-$type",
    ) = testTransaction(type, amount, id = id, assetId = assetId, date = date, status = status)

    @Test
    fun aRiseNobodyExplainsIsAskedAsADeposit() {
        val row = total("so-a", "200000000")

        val prompt = valuePrompt(row, "210000000")!!

        assertEquals("SO-A", prompt.assetName)
        assertEquals(BigDecimal("200000000"), prompt.before.value)
        assertEquals(BigDecimal("210000000"), prompt.after)
        assertEquals(BigDecimal("10000000"), prompt.remaining)
        assertEquals(BigDecimal("5.0"), prompt.percent)
        assertEquals(BigDecimal.ZERO, prompt.explained)
        assertTrue(prompt.explainedBy.isEmpty())
    }

    @Test
    fun aFallNobodyExplainsIsAskedAsAWithdrawal() {
        val row = total("cho-dau-tu", "20000000")

        val prompt = valuePrompt(row, "15250000")!!

        assertEquals(BigDecimal("-4750000"), prompt.remaining)
        assertEquals(BigDecimal("-23.8"), prompt.percent)
    }

    @Test
    fun theDepositAlreadyRecordedIsTakenOffFirst() {
        val row = total("quy-c", "50000000")
        val recorded = deposit("quy-c", "5000000", LocalDate.of(2026, 11, 15))

        val prompt = valuePrompt(row, "58000000", listOf(recorded))!!

        assertEquals(BigDecimal("5000000"), prompt.explained)
        assertEquals(listOf(recorded), prompt.explainedBy)
        assertEquals(BigDecimal("3000000"), prompt.remaining)
        // The percent is the whole row's change, as U11 shows it.
        assertEquals(BigDecimal("16.0"), prompt.percent)
    }

    @Test
    fun aChangeThatIsFullyExplainedIsNotAsked() {
        val row = total("quy-c", "50000000")

        assertNull(valuePrompt(row, "55000000", listOf(deposit("quy-c", "5000000", LocalDate.of(2026, 11, 15)))))
    }

    @Test
    fun aDepositBiggerThanTheRiseTurnsTheRemainderIntoAWithdrawal() {
        val row = total("so-a", "200000000")
        val recorded = deposit("so-a", "10000000", LocalDate.of(2026, 11, 1))

        val prompt = valuePrompt(row, "205000000", listOf(recorded))!!

        assertEquals(BigDecimal("-5000000"), prompt.remaining)
    }

    @Test
    fun exactlyTheThresholdIsNotAskedAndOneDongMoreIs() {
        val row = total("so-a", "200000000")

        assertNull(valuePrompt(row, "204000000"))
        assertEquals(BigDecimal("4000001"), valuePrompt(row, "204000001")!!.remaining)
        assertNull(valuePrompt(row, "196000000"))
        assertEquals(BigDecimal("-4000001"), valuePrompt(row, "195999999")!!.remaining)
    }

    @Test
    fun theThresholdIsComparedOnTheRemainderNotOnTheWholeChange() {
        val row = total("quy-c", "50000000")
        // 5.000.000 is recorded, so only 500.000 (1,0%) is left, under 2%.
        assertNull(valuePrompt(row, "55500000", listOf(deposit("quy-c", "5000000", LocalDate.of(2026, 11, 15)))))
    }

    @Test
    fun aHigherThresholdSkipsWhatALowerOneAsks() {
        val soA = total("so-a", "200000000")
        val quyC = total("quy-c", "50000000")
        val five = BigDecimal("5")

        assertNull(valuePrompt(soA, "210000000", threshold = five))
        assertEquals(
            BigDecimal("3000000"),
            valuePrompt(
                quyC,
                "58000000",
                listOf(deposit("quy-c", "5000000", LocalDate.of(2026, 11, 15))),
                five,
            )!!.remaining,
        )
    }

    @Test
    fun aTransactionOnTheDayOfTheOldValuationIsNotCountedButOneOnTheUpdateDayIs() {
        val row = total("so-a", "200000000")
        val onPrevious = deposit("so-a", "8000000", previous)
        val onUpdate = deposit("so-a", "8000000", updateDate)

        assertEquals(BigDecimal("14000000"), valuePrompt(row, "214000000", listOf(onPrevious))!!.remaining)
        assertEquals(BigDecimal("6000000"), valuePrompt(row, "214000000", listOf(onUpdate))!!.remaining)
    }

    @Test
    fun aTransactionAfterTheUpdateDayIsNotCounted() {
        val row = total("so-a", "200000000")

        val prompt = valuePrompt(row, "210000000", listOf(deposit("so-a", "8000000", updateDate.plusDays(1))))!!

        assertEquals(BigDecimal("10000000"), prompt.remaining)
    }

    @Test
    fun aCanceledTransactionAndInterestAreNotCounted() {
        val row = total("so-a", "200000000")
        val canceled =
            deposit("so-a", "8000000", LocalDate.of(2026, 11, 1), status = TransactionStatus.CANCELED, id = "c")
        val interest = deposit("so-a", "1000000", LocalDate.of(2026, 11, 2), type = TransactionType.INTEREST, id = "i")

        val prompt = valuePrompt(row, "210000000", listOf(canceled, interest))!!

        assertEquals(BigDecimal("10000000"), prompt.remaining)
        assertTrue(prompt.explainedBy.isEmpty())
    }

    @Test
    fun aWithdrawalIsAddedBackAndTransfersCountBothWays() {
        val row = total("so-a", "200000000")
        val withdrawal =
            deposit("so-a", "3000000", LocalDate.of(2026, 11, 1), type = TransactionType.WITHDRAW, id = "w")
        val transferIn =
            testTransaction(
                TransactionType.TRANSFER,
                "5000000",
                id = "t-in",
                assetId = "other",
                counterAssetId = "so-a",
                date = LocalDate.of(2026, 11, 2),
            )
        val transferOut =
            testTransaction(
                TransactionType.TRANSFER,
                "1000000",
                id = "t-out",
                assetId = "so-a",
                counterAssetId = "other",
                date = LocalDate.of(2026, 11, 3),
            )

        val prompt = valuePrompt(row, "210000000", listOf(withdrawal, transferIn, transferOut))!!

        // -3.000.000 + 5.000.000 - 1.000.000 = +1.000.000 explained; the remaining rise is 9.000.000.
        assertEquals(BigDecimal("1000000"), prompt.explained)
        assertEquals(BigDecimal("9000000"), prompt.remaining)
        assertEquals(3, prompt.explainedBy.size)
    }

    @Test
    fun aTransactionOfAnotherAssetIsNotCounted() {
        val row = total("so-a", "200000000")

        val prompt = valuePrompt(row, "210000000", listOf(deposit("so-d", "8000000", LocalDate.of(2026, 11, 1))))!!

        assertEquals(BigDecimal("10000000"), prompt.remaining)
    }

    @Test
    fun aRowThatWasWorthNothingIsAskedOnAnyChangeWithoutAPercent() {
        val row = total("moi", "0")

        val prompt = valuePrompt(row, "1000")!!

        assertEquals(BigDecimal("1000"), prompt.remaining)
        assertNull(prompt.percent)
        assertNull(valuePrompt(row, "0"))
    }

    @Test
    fun aRowOutsideThePortfolioIsNeverAsked() {
        val row = total("vcb", "35000000")

        assertNull(ask(row, RowEntry.Edited("40000000"), inPortfolio = false))
    }

    @Test
    fun onlyAnEditedRowOfATrackedAssetIsAsked() {
        val row = total("so-a", "200000000")
        val stopped = row.copy(asset = row.asset.copy(status = AssetStatus.STOPPED))

        assertNull(ask(row, RowEntry.Untouched))
        assertNull(ask(row, RowEntry.Unchanged))
        assertNull(ask(stopped, RowEntry.Edited("210000000")))
    }

    @Test
    fun aRowWhoseNumbersAreNotValidIsNotAsked() {
        val row = total("so-a", "200000000")

        assertNull(ask(row, RowEntry.Edited("abc")))
    }

    @Test
    fun moreSharesAreAskedAsABuyWhateverThePercent() {
        val row = stockRow("abc", quantity = "100", price = "95000")

        val prompt = ask(row, RowEntry.Edited("150", "95000")) as QuantityPrompt

        assertEquals(BigDecimal("100"), prompt.before.quantity)
        assertEquals(BigDecimal("150"), prompt.afterQuantity)
        assertEquals(BigDecimal("95000"), prompt.price)
        assertEquals(BigDecimal("50"), prompt.remainingQuantity)
        assertEquals(AssetUnit.SHARE, prompt.unit)
        assertEquals(BigDecimal.ZERO, prompt.explainedQuantity)
    }

    @Test
    fun aTinyQuantityChangeIsStillAsked() {
        val row = stockRow("abc", quantity = "100000", price = "95000")

        assertEquals(
            BigDecimal("1"),
            (ask(row, RowEntry.Edited("100001", "95000")) as QuantityPrompt).remainingQuantity,
        )
    }

    @Test
    fun fewerSharesAreAskedAsASale() {
        val row = stockRow("abc", quantity = "100", price = "95000")

        val prompt = ask(row, RowEntry.Edited("60", "")) as QuantityPrompt

        assertEquals(BigDecimal("-40"), prompt.remainingQuantity)
        // A blank price keeps the current one.
        assertEquals(BigDecimal("95000"), prompt.price)
    }

    @Test
    fun aNewPriceWithTheSameQuantityIsNotAsked() {
        val row = stockRow("abc", quantity = "100", price = "95000")

        assertNull(ask(row, RowEntry.Edited("100", "99000")))
        assertNull(ask(row, RowEntry.Edited("", "99000")))
    }

    @Test
    fun theBuyAlreadyRecordedIsTakenOffTheQuantity() {
        val row = stockRow("abc", quantity = "100", price = "95000")
        val buy =
            testTransaction(
                TransactionType.BUY,
                "2375000",
                id = "b",
                assetId = "abc",
                date = LocalDate.of(2026, 11, 20),
                quantity = "25",
                unitPrice = "95000",
            )
        val sell =
            testTransaction(
                TransactionType.SELL,
                "950000",
                id = "s",
                assetId = "abc",
                date = LocalDate.of(2026, 11, 21),
                quantity = "10",
                unitPrice = "95000",
            )

        val prompt = ask(row, RowEntry.Edited("150", "95000"), listOf(buy, sell)) as QuantityPrompt

        assertEquals(BigDecimal("15"), prompt.explainedQuantity)
        assertEquals(listOf(buy, sell), prompt.explainedBy)
        assertEquals(BigDecimal("35"), prompt.remainingQuantity)
    }

    @Test
    fun aQuantityChangeTheTransactionsFullyExplainAreNotAsked() {
        val row = stockRow("abc", quantity = "100", price = "95000")
        val buy =
            testTransaction(
                TransactionType.BUY,
                "4750000",
                id = "b",
                assetId = "abc",
                date = LocalDate.of(2026, 11, 20),
                quantity = "50",
                unitPrice = "95000",
            )

        assertNull(ask(row, RowEntry.Edited("150", "95000"), listOf(buy)))
    }
}
