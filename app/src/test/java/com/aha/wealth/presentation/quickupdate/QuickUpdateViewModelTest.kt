package com.aha.wealth.presentation.quickupdate

import androidx.lifecycle.SavedStateHandle
import com.aha.wealth.domain.asset.AssetError
import com.aha.wealth.domain.asset.AssetStatus
import com.aha.wealth.domain.asset.DefaultAssetCategories
import com.aha.wealth.domain.asset.InMemoryAssetCategoryRepository
import com.aha.wealth.domain.asset.InMemoryAssetRepository
import com.aha.wealth.domain.asset.fixedAssetClock
import com.aha.wealth.domain.asset.sequentialIds
import com.aha.wealth.domain.asset.testPlatform
import com.aha.wealth.domain.asset.testToday
import com.aha.wealth.domain.asset.testZone
import com.aha.wealth.domain.platform.InMemoryPlatformRepository
import com.aha.wealth.domain.quickupdate.InMemoryQuickUpdateRepository
import com.aha.wealth.domain.quickupdate.ObserveQuickUpdateRowsUseCase
import com.aha.wealth.domain.quickupdate.Progress
import com.aha.wealth.domain.quickupdate.QuickUpdateRow
import com.aha.wealth.domain.quickupdate.QuickUpdateSummary
import com.aha.wealth.domain.quickupdate.RowChange
import com.aha.wealth.domain.quickupdate.RowEntry
import com.aha.wealth.domain.quickupdate.SaveQuickUpdateUseCase
import com.aha.wealth.domain.quickupdate.depositRow
import com.aha.wealth.domain.quickupdate.stockRow
import com.aha.wealth.domain.reminder.FakeReminderNotifier
import com.aha.wealth.domain.settings.InMemoryAppSettingsRepository
import com.aha.wealth.domain.transaction.InMemoryTransactionRepository
import com.aha.wealth.testing.MainDispatcherRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.math.BigDecimal

/** F-005 S8: what the quick update screen shows. */
class QuickUpdateViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val platforms =
        InMemoryPlatformRepository(listOf(testPlatform("vcb", "Vietcombank"), testPlatform("tcbs", "TCBS")))

    private lateinit var assets: InMemoryAssetRepository

    private val handle = SavedStateHandle()
    private val reminder = FakeReminderNotifier()

    private fun viewModel(vararg rows: QuickUpdateRow): QuickUpdateViewModel {
        val assets = InMemoryAssetRepository(rows.map { it.asset }, rows.map { it.current })
        this.assets = assets
        return viewModelOn(assets)
    }

    private fun viewModelOn(assets: InMemoryAssetRepository): QuickUpdateViewModel {
        val rows =
            ObserveQuickUpdateRowsUseCase(
                assets,
                platforms,
                InMemoryAssetCategoryRepository(DefaultAssetCategories.all),
                fixedAssetClock,
                testZone,
            )
        return QuickUpdateViewModel(
            handle,
            rows,
            SaveQuickUpdateUseCase(
                assets,
                InMemoryQuickUpdateRepository(assets),
                InMemoryAssetCategoryRepository(),
                InMemoryTransactionRepository(assets),
                InMemoryAppSettingsRepository(),
                rows,
                sequentialIds(),
                fixedAssetClock,
                testZone,
            ),
            reminder,
            fixedAssetClock,
            testZone,
        )
    }

    private suspend fun QuickUpdateViewModel.loaded() = uiState.first { it != QuickUpdateUiState.Loading }

    @Test
    fun withoutATrackedAssetTheScreenIsEmpty() =
        runTest {
            val stopped = depositRow("old")

            val state = viewModel(stopped.copy(asset = stopped.asset.copy(status = AssetStatus.STOPPED))).loaded()

            assertEquals(QuickUpdateUiState.Empty, state)
        }

    @Test
    fun theRowsComeByPlatformOnTodayWithNewerOnesLocked() =
        runTest {
            val newer = depositRow("new", platformId = "vcb", date = testToday.plusDays(1), value = "1")
            val sav = depositRow("sav", platformId = "vcb", value = "200000000")
            val fpt = stockRow("fpt", platformId = "tcbs")

            val state = viewModel(newer, sav, fpt).loaded() as QuickUpdateUiState.Editing

            assertEquals(testToday, state.date)
            assertEquals(listOf("Vietcombank", "TCBS"), state.cards.map { it.name })
            assertEquals(
                listOf(
                    QuickUpdateRowState(sav, RowEntry.Untouched, locked = false),
                    QuickUpdateRowState(newer, RowEntry.Untouched, locked = true),
                ),
                state.cards[0].rows,
            )
        }

    private suspend fun QuickUpdateViewModel.editing() = loaded() as QuickUpdateUiState.Editing

    private fun QuickUpdateUiState.Editing.row(assetId: String) =
        cards.flatMap { it.rows }.single { it.row.asset.id == assetId }

    @Test
    fun typedNumbersKeepOnlyDigitsAndShowTheChangeAndTheNewValue() =
        runTest {
            val viewModel = viewModel(depositRow("sav", platformId = "vcb"), stockRow("fpt", platformId = "tcbs"))
            viewModel.loaded()

            viewModel.onAmountChange("sav", "201.000.000")
            viewModel.onPriceChange("fpt", "90.000")
            viewModel.onQuantityChange("fpt", "1.5")

            val state = viewModel.editing()
            val sav = state.row("sav")
            assertEquals(RowEntry.Edited("201000000"), sav.entry)
            assertEquals(RowChange(BigDecimal("1000000"), BigDecimal("0.5"), false), sav.change)
            val fpt = state.row("fpt")
            assertEquals(RowEntry.Edited("1,5", "90000"), fpt.entry)
            assertEquals(BigDecimal("135000"), fpt.newValue)
            assertEquals(Progress(2, 2), state.progress)
            assertEquals(Progress(1, 1), state.cards.single { it.platformId == "vcb" }.progress)
        }

    @Test
    fun unchangedAndTheRestUnchangedFillTheCounterAndHideTheRestButton() =
        runTest {
            val viewModel =
                viewModel(
                    depositRow("a", platformId = "vcb"),
                    depositRow("b", platformId = "vcb"),
                    depositRow("locked", platformId = "vcb", date = testToday.plusDays(1)),
                )
            assertEquals(true, viewModel.editing().canMarkRest)

            viewModel.onToggleUnchanged("a")
            assertEquals(RowEntry.Unchanged, viewModel.editing().row("a").entry)
            assertEquals(Progress(1, 2), viewModel.editing().progress)

            viewModel.onMarkRestUnchanged()
            val state = viewModel.editing()
            assertEquals(Progress(2, 2), state.progress)
            assertEquals(false, state.canMarkRest)
            assertEquals(RowEntry.Untouched, state.row("locked").entry)

            viewModel.onToggleUnchanged("a")
            assertEquals(RowEntry.Untouched, viewModel.editing().row("a").entry)
        }

    @Test
    fun anEarlierDateLocksTheRowsWithANewerValuationAndDropsTheirNumbers() =
        runTest {
            val viewModel = viewModel(depositRow("sav", date = testToday), depositRow("old"))
            viewModel.loaded()
            viewModel.onAmountChange("sav", "5")

            viewModel.onDateChange(testToday.minusDays(1))

            val state = viewModel.editing()
            assertEquals(testToday.minusDays(1), state.date)
            assertEquals(testToday, state.today)
            assertEquals(QuickUpdateRowState(state.row("sav").row, RowEntry.Untouched, locked = true), state.row("sav"))
            assertEquals(Progress(0, 1), state.progress)
        }

    @Test
    fun wrongNumbersShowOnlyAfterSavingAndThenFollowTheTyping() =
        runTest {
            val viewModel = viewModel(stockRow("fpt"), depositRow("sav"))
            viewModel.loaded()
            viewModel.onPriceChange("fpt", "0")
            assertEquals(emptySet<AssetError>(), viewModel.editing().row("fpt").errors)

            viewModel.save()

            val state = viewModel.editing()
            assertEquals(setOf(AssetError.PriceInvalid), state.row("fpt").errors)
            assertEquals(1, state.errorFocusRequest)
            assertEquals(2, assets.valuations.size)

            viewModel.onPriceChange("fpt", "90000")
            assertEquals(emptySet<AssetError>(), viewModel.editing().row("fpt").errors)
            viewModel.onQuantityChange("fpt", "0")
            assertEquals(setOf(AssetError.QuantityInvalid), viewModel.editing().row("fpt").errors)
            // The amount field keeps digits only, so "1,5" reads as 15 and is valid.
            viewModel.onAmountChange("sav", "1,5")
            assertEquals(emptySet<AssetError>(), viewModel.editing().row("sav").errors)
        }

    @Test
    fun savingShowsWhatWasWrittenAndHowTheTotalMoved() =
        runTest {
            val cash = depositRow("wallet", value = "500000")
            val viewModel = viewModel(cash.copy(asset = cash.asset.copy(categoryId = "cash")), stockRow("fpt"))
            viewModel.loaded()
            viewModel.onAmountChange("wallet", "0")
            viewModel.onToggleUnchanged("fpt")

            viewModel.save()

            assertEquals(
                QuickUpdateUiState.Saved(
                    QuickUpdateSummary(testToday, 1, 1, BigDecimal("85500000"), BigDecimal("85000000")),
                ),
                viewModel.uiState.first { it is QuickUpdateUiState.Saved },
            )
            assertEquals(4, assets.valuations.size)
        }

    @Test
    fun aSavedQuickUpdateTakesTheReminderAwayOnce() =
        runTest {
            val viewModel = viewModel(depositRow("sav"))
            viewModel.loaded()
            viewModel.onAmountChange("sav", "1")

            viewModel.save()
            viewModel.uiState.first { it is QuickUpdateUiState.Saved }

            assertEquals(listOf("cancel"), reminder.calls)
        }

    @Test
    fun aSaveThatDoesNotGoThroughLeavesTheReminder() =
        runTest {
            val viewModel = viewModel(stockRow("fpt"))
            viewModel.loaded()
            viewModel.onPriceChange("fpt", "0")

            viewModel.save()
            viewModel.editing()

            assertEquals(emptyList<String>(), reminder.calls)
        }

    @Test
    fun aViewModelMadeAgainFromTheSameHandleBringsBackTheDraft() =
        runTest {
            val first = viewModel(stockRow("fpt"), depositRow("sav"), depositRow("idle"))
            first.loaded()
            first.onDateChange(testToday.minusDays(2))
            first.onPriceChange("fpt", "90.000")
            first.onToggleUnchanged("sav")
            val before = first.editing()

            // Android stopped the process: a new view model reads the same handle.
            val second = viewModelOn(assets)

            assertEquals(before, second.editing())
            assertEquals(RowEntry.Edited("", "90000"), second.editing().row("fpt").entry)
        }

    @Test
    fun leavingOnPurposeDropsTheDraft() =
        runTest {
            val saved = viewModel(depositRow("sav"))
            saved.loaded()
            saved.onAmountChange("sav", "1")
            saved.save()
            saved.uiState.first { it is QuickUpdateUiState.Saved }
            assertEquals(null, QuickUpdateDraftCodec.restore(handle))

            val discarded = viewModelOn(assets)
            discarded.loaded()
            discarded.onAmountChange("sav", "2")
            discarded.onDiscard()
            assertEquals(null, QuickUpdateDraftCodec.restore(handle))
        }

    @Test
    fun theDiscardQuestionOpensAndCloses() =
        runTest {
            val viewModel = viewModel(depositRow("sav"))
            viewModel.loaded()
            assertEquals(false, viewModel.editing().hasChanges)
            viewModel.onAmountChange("sav", "1")
            assertEquals(true, viewModel.editing().hasChanges)

            viewModel.onAskDiscard()
            assertEquals(true, viewModel.editing().askDiscard)
            viewModel.onDismissDiscard()
            assertEquals(false, viewModel.editing().askDiscard)
        }

    @Test
    fun theSavedResultAndItsQuestionsSurviveTheProcessBeingStopped() =
        runTest {
            val sav = depositRow("sav", platformId = "vcb", value = "200000000")
            val viewModel = viewModel(sav)
            viewModel.loaded()
            viewModel.onAmountChange("sav", "210000000")
            viewModel.save()
            val saved = viewModel.uiState.first { it is QuickUpdateUiState.Saved } as QuickUpdateUiState.Saved
            assertEquals(listOf("sav"), saved.summary.prompts.map { it.assetId })

            val again = viewModelOn(assets).uiState.first { it is QuickUpdateUiState.Saved }

            assertEquals(saved, again)
        }
}
