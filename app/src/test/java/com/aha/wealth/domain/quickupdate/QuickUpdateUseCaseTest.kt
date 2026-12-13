package com.aha.wealth.domain.quickupdate

import com.aha.wealth.domain.asset.AssetError
import com.aha.wealth.domain.asset.AssetStatus
import com.aha.wealth.domain.asset.InMemoryAssetCategoryRepository
import com.aha.wealth.domain.asset.InMemoryAssetRepository
import com.aha.wealth.domain.asset.Valuation
import com.aha.wealth.domain.asset.ValuationSource
import com.aha.wealth.domain.asset.fixedAssetClock
import com.aha.wealth.domain.asset.sequentialIds
import com.aha.wealth.domain.asset.testNow
import com.aha.wealth.domain.asset.testPlatform
import com.aha.wealth.domain.asset.testToday
import com.aha.wealth.domain.asset.testZone
import com.aha.wealth.domain.platform.InMemoryPlatformRepository
import com.aha.wealth.domain.settings.CashFlowPromptPercent
import com.aha.wealth.domain.settings.InMemoryAppSettingsRepository
import com.aha.wealth.domain.transaction.AssetTransaction
import com.aha.wealth.domain.transaction.InMemoryTransactionRepository
import com.aha.wealth.domain.transaction.TransactionType
import com.aha.wealth.domain.transaction.sampleCash
import com.aha.wealth.domain.transaction.sampleFpt
import com.aha.wealth.domain.transaction.sampleFund
import com.aha.wealth.domain.transaction.sampleValuation
import com.aha.wealth.domain.transaction.sampleValuations
import com.aha.wealth.domain.transaction.testTransaction
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

/** F-005 U9, U10, U12: saving one quick update. */
class QuickUpdateUseCaseTest {
    private lateinit var assets: InMemoryAssetRepository
    private lateinit var quickUpdates: InMemoryQuickUpdateRepository
    private val platforms =
        InMemoryPlatformRepository(
            listOf(
                testPlatform("vcb", "Vietcombank"),
                testPlatform("tcbs", "TCBS"),
                testPlatform("ck-b", "Công ty CK B"),
            ),
        )

    private fun saveUseCase(
        rows: List<QuickUpdateRow>,
        extraValuations: List<Valuation> = emptyList(),
        transactions: List<AssetTransaction> = emptyList(),
        promptPercent: BigDecimal = CashFlowPromptPercent.DEFAULT,
    ): SaveQuickUpdateUseCase {
        assets = InMemoryAssetRepository(rows.map { it.asset }, rows.map { it.current } + extraValuations)
        quickUpdates = InMemoryQuickUpdateRepository(assets)
        val categories = InMemoryAssetCategoryRepository()
        return SaveQuickUpdateUseCase(
            assets,
            quickUpdates,
            categories,
            InMemoryTransactionRepository(assets, transactions),
            InMemoryAppSettingsRepository(cashFlowPromptPercent = promptPercent),
            ObserveQuickUpdateRowsUseCase(assets, platforms, categories, fixedAssetClock, testZone),
            sequentialIds(),
            fixedAssetClock,
            testZone,
        )
    }

    private fun valuationsOf(assetId: String) = assets.valuations.filter { it.assetId == assetId }

    @Test
    fun editedAndUnchangedRowsGetOneValuationEachLinkedToOneQuickUpdate() =
        runTest {
            val edited = depositRow("sav")
            val unchanged = stockRow("fpt")
            val untouched = depositRow("idle")
            val save = saveUseCase(listOf(edited, unchanged, untouched))
            val draft = QuickUpdateDraft(testToday).type(edited, "201000000").toggleUnchanged(unchanged)

            val result = save(draft)

            val quickUpdate = quickUpdates.saved.single()
            assertEquals(testToday, quickUpdate.valuationDate)
            assertEquals(testNow, quickUpdate.savedAt)
            assertEquals(1, quickUpdate.editedCount)
            assertEquals(1, quickUpdate.unchangedCount)
            val written = assets.valuations.filter { it.quickUpdateId == quickUpdate.id }
            assertEquals(listOf("sav", "fpt"), written.map { it.assetId })
            assertTrue(written.all { it.valuationDate == testToday && it.source == ValuationSource.MANUAL })
            assertEquals(BigDecimal("201000000"), written[0].value)
            val copied = written[1]
            assertEquals(
                Triple(unchanged.current.quantity, unchanged.current.unitPrice, unchanged.current.value),
                Triple(copied.quantity, copied.unitPrice, copied.value),
            )
            assertEquals(listOf(untouched.current), valuationsOf("idle"))
            assertEquals(1, (result as QuickUpdateResult.Saved).summary.editedCount)
            assertEquals(2, result.summary.savedCount)
        }

    @Test
    fun aValuationOfTheUpdateDateIsReplacedAndOlderOnesAreKept() =
        runTest {
            val row = depositRow("sav", date = testToday)
            val older = row.current.copy(id = "older", valuationDate = testToday.minusDays(40))
            val save = saveUseCase(listOf(row), listOf(older))

            save(QuickUpdateDraft(testToday).type(row, "201000000"))

            val kept = valuationsOf("sav").sortedBy { it.valuationDate }
            assertEquals(listOf(older.valuationDate, testToday), kept.map { it.valuationDate })
            assertEquals(listOf(older.value, BigDecimal("201000000")), kept.map { it.value })
        }

    @Test
    fun anEarlierUpdateDateIsTheDateOfTheNewValuations() =
        runTest {
            val row = depositRow("sav")
            val save = saveUseCase(listOf(row))
            val yesterday = testToday.minusDays(1)

            save(QuickUpdateDraft(yesterday).type(row, "1"))

            assertEquals(yesterday, valuationsOf("sav").single { it.id != row.current.id }.valuationDate)
        }

    @Test
    fun theTotalsAreTakenOverEveryTrackedAssetBeforeAndAfterSaving() =
        runTest {
            val replaced = depositRow("sav", date = testToday)
            val untouched = stockRow("fpt")
            val stoppedRow = depositRow("old", value = "999")
            val stopped = stoppedRow.copy(asset = stoppedRow.asset.copy(status = AssetStatus.STOPPED))
            val save = saveUseCase(listOf(replaced, untouched, stopped))

            val result = save(QuickUpdateDraft(testToday).type(replaced, "201000000"))

            val summary = (result as QuickUpdateResult.Saved).summary
            assertEquals(QuickUpdateSummary(testToday, 1, 0, BigDecimal("285000000"), BigDecimal("286000000")), summary)
            assertEquals(BigDecimal("1000000"), summary.change)
            assertEquals(BigDecimal("0.4"), summary.changePercent)
        }

    @Test
    fun aRowWithWrongNumbersStopsTheWholeSave() =
        runTest {
            val good = depositRow("sav")
            val bad = stockRow("fpt")
            val save = saveUseCase(listOf(good, bad))
            val before = assets.valuations

            val result = save(QuickUpdateDraft(testToday).type(good, "1").type(bad, "", "0"))

            assertEquals(QuickUpdateResult.Invalid(mapOf("fpt" to setOf(AssetError.PriceInvalid))), result)
            assertEquals(before, assets.valuations)
            assertTrue(quickUpdates.saved.isEmpty())
        }

    @Test
    fun nothingIsSavedWhenNoRowIsEditedOrUnchangedAndALockedRowWritesNothing() =
        runTest {
            val locked = depositRow("new", date = testToday)
            val save = saveUseCase(listOf(locked, depositRow("sav")))
            val yesterday = testToday.minusDays(1)

            assertEquals(QuickUpdateResult.NothingToSave, save(QuickUpdateDraft(testToday)))
            assertEquals(
                QuickUpdateResult.NothingToSave,
                save(QuickUpdateDraft(yesterday, mapOf("new" to RowEntry.Edited("5")))),
            )
            assertEquals(2, assets.valuations.size)
            assertTrue(quickUpdates.saved.isEmpty())
        }

    @Test
    fun onlyAnEditedInvestedTotalValueRowOverTwentyPercentIsABigSwing() =
        runTest {
            val fund = QuickUpdateRow(sampleFund, sampleValuations[1])
            val fpt = QuickUpdateRow(sampleFpt, sampleValuations[0])
            val cash = QuickUpdateRow(sampleCash, sampleValuations[2])
            val savings = depositRow("sav", value = "100000000")
            val save = saveUseCase(listOf(fund, fpt, cash, savings))
            val draft =
                QuickUpdateDraft(testToday)
                    .type(fund, "70000000")
                    .type(fpt, "1000", "106250")
                    .type(cash, "45000000")
                    .type(savings, "120000000")

            val summary = (save(draft) as QuickUpdateResult.Saved).summary

            val swing = summary.swings.single()
            assertEquals("fund-b" to "Quỹ mở B", swing.assetId to swing.assetName)
            assertEquals(BigDecimal("50000000") to BigDecimal("70000000"), swing.before to swing.after)
            assertEquals(0, BigDecimal("20000000").compareTo(swing.change))
            assertEquals(0, BigDecimal("40.0").compareTo(swing.percent))
        }

    @Test
    fun anUnchangedRowIsNeverABigSwing() =
        runTest {
            val fund = QuickUpdateRow(sampleFund, sampleValuation("fund-b", "50000000"))
            val save = saveUseCase(listOf(fund))

            val summary = (save(QuickUpdateDraft(testToday).toggleUnchanged(fund)) as QuickUpdateResult.Saved).summary

            assertEquals(emptyList<BigSwing>(), summary.swings)
        }

    private val previous = LocalDate.of(2026, 11, 1)

    /** F-101 sample A before Q3, on two platforms; only 15/11's deposit into Quỹ mở C is recorded since. */
    private fun sampleA(): List<QuickUpdateRow> {
        fun group(
            row: QuickUpdateRow,
            categoryId: String,
            name: String,
        ) = row.copy(asset = row.asset.copy(categoryId = categoryId, name = name))
        return listOf(
            group(depositRow("vcb-cash", "vcb", previous, "35000000"), "cash", "Tài khoản Vietcombank"),
            group(depositRow("so-a", "vcb", previous, "200000000"), "deposit", "Sổ tiết kiệm A"),
            group(depositRow("so-d", "vcb", previous, "100000000"), "deposit", "Sổ tiết kiệm D"),
            group(depositRow("quy-c", "tcbs", previous, "50000000"), "fund", "Quỹ mở C"),
            group(stockRow("abc", "ck-b", previous, "100", "95000"), "stock", "Cổ phiếu ABC"),
            group(depositRow("cho", "ck-b", previous, "20000000"), "other", "Tiền chờ đầu tư – Công ty CK B"),
        )
    }

    private val fundDeposit =
        testTransaction(
            TransactionType.DEPOSIT,
            "5000000",
            id = "c-1511",
            assetId = "quy-c",
            date = LocalDate.of(2026, 11, 15),
        )

    private fun q3(rows: List<QuickUpdateRow>): QuickUpdateDraft {
        val byId = rows.associateBy { it.asset.id }
        return QuickUpdateDraft(testToday)
            .type(byId.getValue("vcb-cash"), "40000000")
            .type(byId.getValue("so-a"), "210000000")
            .type(byId.getValue("quy-c"), "58000000")
            .type(byId.getValue("abc"), "150", "95000")
            .type(byId.getValue("cho"), "15250000")
    }

    @Test
    fun sampleAAsksTheFourQuestionsOfTheSpecInTheOrderOfS8() =
        runTest {
            val rows = sampleA()
            val save = saveUseCase(rows, transactions = listOf(fundDeposit))

            val prompts = (save(q3(rows)) as QuickUpdateResult.Saved).summary.prompts

            // S8: cards by total (Vietcombank, TCBS, then CK B), rows largest first (Tiền chờ before ABC).
            assertEquals(listOf("so-a", "quy-c", "cho", "abc"), prompts.map { it.assetId })
            assertEquals(BigDecimal("10000000"), (prompts[0] as ValuePrompt).remaining)
            assertEquals(BigDecimal("3000000"), (prompts[1] as ValuePrompt).remaining)
            assertEquals(listOf(fundDeposit), prompts[1].explainedBy)
            assertEquals(BigDecimal("-4750000"), (prompts[2] as ValuePrompt).remaining)
            assertEquals(BigDecimal("50"), (prompts[3] as QuantityPrompt).remainingQuantity)
        }

    @Test
    fun theQuestionIsComputedFromTheValuationTheUpdateReplaces() =
        runTest {
            val sameDay = depositRow("so-a", date = testToday, value = "200000000")
            val save = saveUseCase(listOf(sameDay))

            val summary =
                (
                    save(
                        QuickUpdateDraft(testToday).type(sameDay, "210000000"),
                    ) as QuickUpdateResult.Saved
                ).summary

            val prompt = summary.prompts.single() as ValuePrompt
            assertEquals(sameDay.current, prompt.before)
            assertEquals(BigDecimal("10000000"), prompt.remaining)
            assertEquals(listOf(BigDecimal("210000000")), valuationsOf("so-a").map { it.value })
        }

    @Test
    fun theSavedThresholdDecidesWhichTotalValueRowsAreAsked() =
        runTest {
            val rows = sampleA()
            val save = saveUseCase(rows, transactions = listOf(fundDeposit), promptPercent = BigDecimal("5"))

            val prompts = (save(q3(rows)) as QuickUpdateResult.Saved).summary.prompts

            assertEquals(listOf("quy-c", "cho", "abc"), prompts.map { it.assetId })
        }
}
