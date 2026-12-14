package com.aha.wealth.presentation.quickupdate

import androidx.lifecycle.SavedStateHandle
import com.aha.wealth.domain.asset.InMemoryAssetRepository
import com.aha.wealth.domain.asset.Valuation
import com.aha.wealth.domain.asset.ValuationMethod
import com.aha.wealth.domain.asset.fixedAssetClock
import com.aha.wealth.domain.asset.sequentialIds
import com.aha.wealth.domain.asset.storedAsset
import com.aha.wealth.domain.quickupdate.PromptAnswer
import com.aha.wealth.domain.quickupdate.RecordPromptAnswerUseCase
import com.aha.wealth.domain.transaction.AssetTransaction
import com.aha.wealth.domain.transaction.CancelTransactionUseCase
import com.aha.wealth.domain.transaction.InMemoryTransactionRepository
import com.aha.wealth.domain.transaction.TransactionRepository
import com.aha.wealth.domain.transaction.TransactionStatus
import com.aha.wealth.domain.transaction.TransactionType
import com.aha.wealth.domain.transaction.sampleValuation
import com.aha.wealth.testing.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

/** S-205 of F-103, QP11 to QP13: each question asked, edited, recorded, undone or dismissed. */
class CashFlowPromptViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val bookA =
        storedAsset("so-a", "Sổ tiết kiệm A").copy(
            categoryId = "deposit",
            valuationMethod = ValuationMethod.TOTAL_VALUE,
            unit = null,
            costBasis = BigDecimal("200000000"),
        )
    private val abc = storedAsset("abc", "Cổ phiếu ABC").copy(costBasis = BigDecimal("8000000"))
    private val assets =
        InMemoryAssetRepository(
            listOf(bookA, abc),
            listOf(
                bookAPrompt.before,
                abcPrompt.before,
                sampleValuation("so-a", "210000000", date = promptUpdateDate).copy(id = "v-a-quick"),
                sampleValuation("abc", "14250000", "150", "95000", promptUpdateDate).copy(id = "v-abc-quick"),
            ),
        )
    private val transactions = InMemoryTransactionRepository(assets)
    private val handle = SavedStateHandle()

    private fun viewModel() =
        CashFlowPromptViewModel(
            handle,
            RecordPromptAnswerUseCase(assets, transactions, sequentialIds(), fixedAssetClock),
            CancelTransactionUseCase(assets, transactions, fixedAssetClock),
        )

    @Test
    fun aValueRowIsAskedAndOneTapRecordsTheWholeRemainder() =
        runTest {
            val viewModel = viewModel()
            assertEquals(PromptState.Asking, viewModel.stateOf(bookAPrompt, promptUpdateDate))

            viewModel.record(promptUpdateDate, bookAPrompt)

            val recorded = viewModel.stateOf(bookAPrompt, promptUpdateDate) as PromptState.Recorded
            assertEquals(PromptAnswer.Value("10000000", promptUpdateDate), recorded.answer)
            val tx = checkNotNull(transactions.get(recorded.transactionId))
            assertEquals(TransactionType.DEPOSIT to BigDecimal("10000000"), tx.type to tx.amount)
        }

    @Test
    fun editingPrefillsTheRemainderAndTheUpdateDayAndRecordsWhatIsTyped() =
        runTest {
            val viewModel = viewModel()

            viewModel.openForm(bookAPrompt, promptUpdateDate)
            assertEquals(
                PromptState.Editing(PromptAnswer.Value("10000000", promptUpdateDate)),
                viewModel.stateOf(bookAPrompt, promptUpdateDate),
            )

            val typed = PromptAnswer.Value("8000000", promptUpdateDate)
            viewModel.onFormChange("so-a", typed)
            assertEquals(BigDecimal("2000000"), bookAPrompt.remainderAfter(typed))

            viewModel.record(promptUpdateDate, bookAPrompt)

            val recorded = viewModel.stateOf(bookAPrompt, promptUpdateDate) as PromptState.Recorded
            assertEquals(typed, recorded.answer)
            assertEquals(BigDecimal("208000000"), assets.get("so-a")?.costBasis)
        }

    @Test
    fun aWithdrawalLeavesTheRestOfTheFallAsEarnings() {
        val typed = PromptAnswer.Value("4000000", promptUpdateDate)

        assertEquals(BigDecimal("-750000"), waitingCashPrompt.remainderAfter(typed))
        assertNull(waitingCashPrompt.remainderAfter(typed.copy(amount = "")))
    }

    @Test
    fun cancellingTheFormAsksAgain() =
        runTest {
            val viewModel = viewModel()
            viewModel.openForm(bookAPrompt, promptUpdateDate)

            viewModel.cancelForm("so-a")

            assertEquals(PromptState.Asking, viewModel.stateOf(bookAPrompt, promptUpdateDate))
        }

    @Test
    fun undoCancelsTheTransactionAndAsksAgainWithTheFirstNumbers() =
        runTest {
            val viewModel = viewModel()
            viewModel.openForm(bookAPrompt, promptUpdateDate)
            viewModel.onFormChange("so-a", PromptAnswer.Value("8000000", promptUpdateDate))
            viewModel.record(promptUpdateDate, bookAPrompt)
            val txId = (viewModel.stateOf(bookAPrompt, promptUpdateDate) as PromptState.Recorded).transactionId

            viewModel.undo("so-a")

            assertEquals(TransactionStatus.CANCELED, transactions.get(txId)?.status)
            assertEquals(BigDecimal("200000000"), assets.get("so-a")?.costBasis)
            assertEquals(PromptState.Asking, viewModel.stateOf(bookAPrompt, promptUpdateDate))
            viewModel.openForm(bookAPrompt, promptUpdateDate)
            assertEquals(
                PromptState.Editing(PromptAnswer.Value("10000000", promptUpdateDate)),
                viewModel.stateOf(bookAPrompt, promptUpdateDate),
            )
        }

    @Test
    fun notThisOneHidesTheRowAndRecordsNothing() =
        runTest {
            val viewModel = viewModel()

            viewModel.dismiss("so-a")

            assertEquals(PromptState.Dismissed, viewModel.stateOf(bookAPrompt, promptUpdateDate))
            assertTrue(transactions.transactions.isEmpty())
        }

    @Test
    fun aDateOutsideTheUpdateShowsTheErrorAndRecordsNothing() =
        runTest {
            val viewModel = viewModel()
            viewModel.openForm(bookAPrompt, promptUpdateDate)
            val typed = PromptAnswer.Value("8000000", promptPreviousDate)
            viewModel.onFormChange("so-a", typed)

            viewModel.record(promptUpdateDate, bookAPrompt)

            val editing = viewModel.stateOf(bookAPrompt, promptUpdateDate) as PromptState.Editing
            assertEquals(typed, editing.answer)
            assertEquals(promptPreviousDate, editing.errors?.dateOutsideUpdate)
            assertTrue(transactions.transactions.isEmpty())

            viewModel.onFormChange("so-a", typed.copy(date = promptUpdateDate))
            assertNull((viewModel.stateOf(bookAPrompt, promptUpdateDate) as PromptState.Editing).errors)
        }

    @Test
    fun aBuyRowStartsWithItsFormOpenAndNewMoneyChosen() =
        runTest {
            val viewModel = viewModel()

            val start = viewModel.stateOf(abcPrompt, promptUpdateDate) as PromptState.Editing

            val trade = PromptAnswer.Trade("50", "95000", "0", promptUpdateDate, externalMoney = true)
            assertEquals(trade, start.answer)
            assertEquals(BigDecimal("4750000"), abcPrompt.amountOf(trade))
            assertEquals(BigDecimal("4760000"), abcPrompt.amountOf(trade.copy(fee = "10000")))
            assertNull(abcPrompt.amountOf(trade.copy(price = "")))
        }

    @Test
    fun aSaleRowKeepsTheMoneyInThePortfolioByDefault() {
        val sale = abcPrompt.copy(afterQuantity = BigDecimal("60"), remainingQuantity = BigDecimal("-40"))

        val start = viewModel().stateOf(sale, promptUpdateDate) as PromptState.Editing

        assertEquals(PromptAnswer.Trade("40", "95000", "0", promptUpdateDate, externalMoney = false), start.answer)
        assertEquals(BigDecimal("3790000"), sale.amountOf((start.answer as PromptAnswer.Trade).copy(fee = "10000")))
    }

    @Test
    fun aBuyWithMoneyAlreadyInThePortfolioIsRecordedSoAndUndoBringsTheFirstNumbersBack() =
        runTest {
            val viewModel = viewModel()
            val start =
                (
                    viewModel.stateOf(
                        abcPrompt,
                        promptUpdateDate,
                    ) as PromptState.Editing
                ).answer as PromptAnswer.Trade
            viewModel.onFormChange("abc", start.copy(externalMoney = false))

            viewModel.record(promptUpdateDate, abcPrompt)

            val recorded = viewModel.stateOf(abcPrompt, promptUpdateDate) as PromptState.Recorded
            val tx = checkNotNull(transactions.get(recorded.transactionId))
            assertEquals(TransactionType.BUY, tx.type)
            assertEquals(false, tx.externalMoney)
            assertEquals(BigDecimal("12750000"), assets.get("abc")?.costBasis)

            viewModel.undo("abc")

            assertEquals(BigDecimal("8000000"), assets.get("abc")?.costBasis)
            assertEquals(PromptState.Editing(start), viewModel.stateOf(abcPrompt, promptUpdateDate))
        }

    @Test
    fun theStatesSurviveTheProcessBeingStopped() =
        runTest {
            val first = viewModel()
            first.record(promptUpdateDate, bookAPrompt)
            first.dismiss("quy-c")
            val typed = PromptAnswer.Value("4000000", LocalDate.of(2026, 12, 1))
            first.openForm(waitingCashPrompt, promptUpdateDate)
            first.onFormChange("cho", typed)
            val trade = PromptAnswer.Trade("50", "94000", "15000", promptUpdateDate, externalMoney = false)
            first.onFormChange("abc", trade)

            val again = viewModel()

            assertEquals(first.stateOf(bookAPrompt, promptUpdateDate), again.stateOf(bookAPrompt, promptUpdateDate))
            assertEquals(PromptState.Dismissed, again.stateOf(fundCPrompt, promptUpdateDate))
            assertEquals(PromptState.Editing(typed), again.stateOf(waitingCashPrompt, promptUpdateDate))
            assertEquals(PromptState.Editing(trade), again.stateOf(abcPrompt, promptUpdateDate))
        }

    /** Holds every new transaction until [open] completes, so a second tap lands while the first is still saving. */
    private class GatedTransactions(
        private val real: TransactionRepository,
    ) : TransactionRepository by real {
        val open = CompletableDeferred<Unit>()

        override suspend fun record(
            transaction: AssetTransaction,
            assetCostBasis: BigDecimal?,
            valuation: Valuation?,
            replacingValuationId: String?,
        ) {
            open.await()
            real.record(transaction, assetCostBasis, valuation, replacingValuationId)
        }
    }

    private fun viewModelOver(gated: TransactionRepository) =
        CashFlowPromptViewModel(
            handle,
            RecordPromptAnswerUseCase(assets, gated, sequentialIds(), fixedAssetClock),
            CancelTransactionUseCase(assets, gated, fixedAssetClock),
        )

    @Test
    fun aSecondTapWhileTheFirstIsSavingRecordsNothingMore() =
        runTest {
            val gated = GatedTransactions(transactions)
            val viewModel = viewModelOver(gated)

            viewModel.record(promptUpdateDate, bookAPrompt)
            viewModel.record(promptUpdateDate, bookAPrompt)
            gated.open.complete(Unit)
            mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

            assertEquals(1, transactions.observeAll().first().size)
            assertEquals(BigDecimal("210000000"), assets.get("so-a")?.costBasis)
        }
}
