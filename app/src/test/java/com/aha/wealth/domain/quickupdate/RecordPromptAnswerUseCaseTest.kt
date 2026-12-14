package com.aha.wealth.domain.quickupdate

import com.aha.wealth.domain.asset.AssetUnit
import com.aha.wealth.domain.asset.InMemoryAssetRepository
import com.aha.wealth.domain.asset.ValuationMethod
import com.aha.wealth.domain.asset.fixedAssetClock
import com.aha.wealth.domain.asset.sequentialIds
import com.aha.wealth.domain.asset.storedAsset
import com.aha.wealth.domain.transaction.CancelTransactionUseCase
import com.aha.wealth.domain.transaction.InMemoryTransactionRepository
import com.aha.wealth.domain.transaction.TransactionError
import com.aha.wealth.domain.transaction.TransactionStatus
import com.aha.wealth.domain.transaction.TransactionType
import com.aha.wealth.domain.transaction.sampleValuation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

/** F-103 QP7–QP10, QP12 on the spec's Q3 of sample set A: Sổ tiết kiệm A and Cổ phiếu ABC. */
class RecordPromptAnswerUseCaseTest {
    private val previousDate = LocalDate.of(2026, 11, 10)
    private val updateDate = LocalDate.of(2026, 12, 10)

    private val bookA =
        storedAsset("so-a", "Sổ tiết kiệm A").copy(
            categoryId = "deposit",
            valuationMethod = ValuationMethod.TOTAL_VALUE,
            unit = null,
            costBasis = BigDecimal("200000000"),
        )
    private val abc = storedAsset("abc", "Cổ phiếu ABC").copy(costBasis = BigDecimal("8000000"))
    private val bookBefore = sampleValuation("so-a", "200000000", date = previousDate)
    private val abcBefore =
        sampleValuation("abc", "9500000", quantity = "100", unitPrice = "95000", date = previousDate)

    private lateinit var assets: InMemoryAssetRepository
    private lateinit var transactions: InMemoryTransactionRepository

    /** The stored latest valuations are already the quick update's, as when S-205 asks. */
    private fun record(
        bookAfter: String = "210000000",
        abcAfterQuantity: String = "150",
        bookCost: BigDecimal? = bookA.costBasis,
    ): RecordPromptAnswerUseCase {
        val afterAbc = BigDecimal(abcAfterQuantity) * BigDecimal("95000")
        assets =
            InMemoryAssetRepository(
                listOf(bookA.copy(costBasis = bookCost), abc),
                listOf(
                    bookBefore,
                    abcBefore,
                    sampleValuation("so-a", bookAfter, date = updateDate).copy(id = "v-a-quick"),
                    sampleValuation("abc", afterAbc.toPlainString(), abcAfterQuantity, "95000", updateDate)
                        .copy(id = "v-abc-quick"),
                ),
            )
        transactions = InMemoryTransactionRepository(assets)
        return RecordPromptAnswerUseCase(assets, transactions, sequentialIds(), fixedAssetClock)
    }

    private fun valuePrompt(remaining: String) =
        ValuePrompt(
            assetId = "so-a",
            assetName = "Sổ tiết kiệm A",
            before = bookBefore,
            after = BigDecimal("200000000") + BigDecimal(remaining),
            explained = BigDecimal.ZERO,
            explainedBy = emptyList(),
            remaining = BigDecimal(remaining),
            percent = BigDecimal("5.0"),
        )

    private fun quantityPrompt(remaining: String) =
        QuantityPrompt(
            assetId = "abc",
            assetName = "Cổ phiếu ABC",
            unit = AssetUnit.SHARE,
            before = abcBefore,
            afterQuantity = BigDecimal("100") + BigDecimal(remaining),
            price = BigDecimal("95000"),
            explainedQuantity = BigDecimal.ZERO,
            explainedBy = emptyList(),
            remainingQuantity = BigDecimal(remaining),
        )

    private fun trade(
        quantity: String,
        fee: String = "0",
        date: LocalDate = updateDate,
        external: Boolean = false,
    ) = PromptAnswer.Trade(quantity, "95000", fee, date, external)

    private fun saved(result: PromptAnswerResult) = (result as PromptAnswerResult.Saved).transaction

    private suspend fun assertNothingWritten(costBasis: String) {
        assertTrue(transactions.observeAll().first().isEmpty())
        assertEquals(BigDecimal(costBasis), assets.get("so-a")?.costBasis)
    }

    @Test
    fun aRiseOfBookAIsADepositOfTheTypedAmountOnTheChosenDay() =
        runTest {
            val record = record()

            val tx = saved(record(updateDate, valuePrompt("10000000"), PromptAnswer.Value("8000000", updateDate)))

            assertEquals(TransactionType.DEPOSIT to updateDate, tx.type to tx.date)
            assertEquals(BigDecimal("8000000"), tx.amount)
            assertEquals("Từ cập nhật nhanh", tx.note)
            assertEquals(tx, transactions.get(tx.id))
            assertEquals(BigDecimal("208000000"), assets.get("so-a")?.costBasis)
            assertEquals(4, assets.valuations.size)
        }

    @Test
    fun moreAbcSharesAreABuyWhoseAmountIsQuantityTimesPricePlusFee() =
        runTest {
            val record = record()

            val tx = saved(record(updateDate, quantityPrompt("50"), trade("50")))

            assertEquals(TransactionType.BUY, tx.type)
            assertEquals(BigDecimal("50") to BigDecimal("95000"), tx.quantity to tx.unitPrice)
            assertEquals(BigDecimal("4750000"), tx.amount)
            assertEquals(false, tx.externalMoney)
            assertEquals("Từ cập nhật nhanh", tx.note)
            assertEquals(BigDecimal("12750000"), assets.get("abc")?.costBasis)
        }

    @Test
    fun aWithdrawalTakesTheCostShareOfTheValueBeforeTheUpdate() =
        runTest {
            val record = record(bookAfter = "190000000", bookCost = BigDecimal("150000000"))

            val tx = saved(record(updateDate, valuePrompt("-10000000"), PromptAnswer.Value("10000000", updateDate)))

            // 10.000.000 × 150.000.000 / 200.000.000, not / 190.000.000 (the stored latest value).
            assertEquals(TransactionType.WITHDRAW, tx.type)
            assertEquals(BigDecimal("142500000"), assets.get("so-a")?.costBasis)
        }

    @Test
    fun aSaleTakesTheAverageCostOfTheQuantityBeforeTheUpdate() =
        runTest {
            val record = record(abcAfterQuantity = "80")

            val tx = saved(record(updateDate, quantityPrompt("-20"), trade("20", fee = "10000", external = true)))

            // 8.000.000 × 20 / 100, not / 80 (the stored latest quantity).
            assertEquals(TransactionType.SELL, tx.type)
            assertEquals(BigDecimal("1890000"), tx.amount)
            assertEquals(true, tx.externalMoney)
            assertEquals(BigDecimal("6400000"), assets.get("abc")?.costBasis)
        }

    @Test
    fun sellingMoreThanHeldBeforeIsStillRecorded() =
        runTest {
            val record = record(abcAfterQuantity = "0")

            val tx = saved(record(updateDate, quantityPrompt("-100"), trade("120")))

            assertEquals(TransactionType.SELL to BigDecimal("120"), tx.type to tx.quantity)
            assertEquals(BigDecimal.ZERO, assets.get("abc")?.costBasis)
        }

    @Test
    fun anAssetWithoutCostBasisStillRecords() =
        runTest {
            val record = record(bookCost = null)

            val tx = saved(record(updateDate, valuePrompt("10000000"), PromptAnswer.Value("8000000", updateDate)))

            assertNull(tx.costDelta)
            assertEquals(tx, transactions.get(tx.id))
            assertNull(assets.get("so-a")?.costBasis)
        }

    @Test
    fun theDateMustFallAfterThePreviousValuationAndNotAfterTheUpdate() =
        runTest {
            val record = record()
            val prompt = valuePrompt("10000000")

            for (date in listOf(previousDate, previousDate.minusDays(1), updateDate.plusDays(1))) {
                val result = record(updateDate, prompt, PromptAnswer.Value("8000000", date))
                assertEquals(PromptAnswerResult.Invalid(emptySet(), dateOutsideUpdate = previousDate), result)
            }
            assertNothingWritten("200000000")

            val tx = saved(record(updateDate, prompt, PromptAnswer.Value("8000000", previousDate.plusDays(1))))
            assertEquals(previousDate.plusDays(1), tx.date)
        }

    @Test
    fun aValuationReplacedOnTheUpdateDayLetsTheAnswerFallOnThatDay() =
        runTest {
            val record = record()
            val prompt = valuePrompt("10000000").copy(before = bookBefore.copy(valuationDate = updateDate))

            assertEquals(
                PromptAnswerResult.Invalid(emptySet(), dateOutsideUpdate = updateDate),
                record(updateDate, prompt, PromptAnswer.Value("8000000", updateDate.minusDays(1))),
            )
            assertNothingWritten("200000000")

            val tx = saved(record(updateDate, prompt, PromptAnswer.Value("8000000", updateDate)))
            assertEquals(updateDate, tx.date)
        }

    @Test
    fun invalidNumbersGiveTheTransactionRulesErrorsAndWriteNothing() =
        runTest {
            val record = record()

            assertEquals(
                PromptAnswerResult.Invalid(setOf(TransactionError.AmountInvalid), dateOutsideUpdate = null),
                record(updateDate, valuePrompt("10000000"), PromptAnswer.Value("0", updateDate)),
            )
            assertEquals(
                PromptAnswerResult.Invalid(
                    setOf(TransactionError.QuantityInvalid, TransactionError.PriceInvalid, TransactionError.FeeInvalid),
                    dateOutsideUpdate = previousDate,
                ),
                record(updateDate, quantityPrompt("50"), PromptAnswer.Trade("0", "9,5", "1,5", previousDate, false)),
            )
            assertEquals(
                PromptAnswerResult.Invalid(setOf(TransactionError.QuantityTooPrecise), dateOutsideUpdate = null),
                record(updateDate, quantityPrompt("50"), trade("0,1234567")),
            )
            assertEquals(
                PromptAnswerResult.Invalid(setOf(TransactionError.FeeOverProceeds), dateOutsideUpdate = null),
                record(updateDate, quantityPrompt("-1"), trade("1", fee = "100000")),
            )
            assertNothingWritten("200000000")
            assertEquals(BigDecimal("8000000"), assets.get("abc")?.costBasis)
        }

    @Test
    fun undoingTheBuyGivesTheCostBack() =
        runTest {
            val record = record()
            val tx = saved(record(updateDate, quantityPrompt("50"), trade("50")))

            CancelTransactionUseCase(assets, transactions, fixedAssetClock)(tx.id)

            assertEquals(TransactionStatus.CANCELED, transactions.get(tx.id)?.status)
            assertEquals(BigDecimal("8000000"), assets.get("abc")?.costBasis)
        }

    @Test
    fun aGoneAssetIsNotFound() =
        runTest {
            val record = record()
            val prompt = valuePrompt("10000000").copy(assetId = "gone")

            assertEquals(
                PromptAnswerResult.NotFound,
                record(updateDate, prompt, PromptAnswer.Value("8000000", updateDate)),
            )
        }

    @Test(expected = IllegalArgumentException::class)
    fun anAnswerThatDoesNotSuitThePromptIsRejected() =
        runTest {
            record()(updateDate, valuePrompt("10000000"), trade("50"))
        }
}
