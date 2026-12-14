package com.aha.wealth.presentation.quickupdate

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasImeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.input.ImeAction
import com.aha.wealth.domain.asset.AssetError
import com.aha.wealth.domain.asset.testToday
import com.aha.wealth.domain.quickupdate.Progress
import com.aha.wealth.domain.quickupdate.QuickUpdateRow
import com.aha.wealth.domain.quickupdate.QuickUpdateSummary
import com.aha.wealth.domain.quickupdate.RowChange
import com.aha.wealth.domain.quickupdate.RowEntry
import com.aha.wealth.domain.quickupdate.depositRow
import com.aha.wealth.domain.quickupdate.stockRow
import com.aha.wealth.testing.AmountsVisible
import com.aha.wealth.testing.amountKey
import com.aha.wealth.testing.pressAmountKeys
import com.aha.wealth.testing.textField
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal
import java.time.LocalDate

/** F-005 S8: the cards, rows, locked rows and the empty state. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class QuickUpdateScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var closeClicks = 0
    private var addClicks = 0
    private val calls = mutableListOf<String>()

    private fun show(
        state: QuickUpdateUiState,
        backupReminder: BackupReminder? = null,
    ) {
        composeRule.setContent {
            AmountsVisible {
                QuickUpdateScreen(
                    state,
                    QuickUpdateActions(
                        onClose = { closeClicks++ },
                        onAddAsset = { addClicks++ },
                        onAmountChange = { id, text -> calls += "amount $id $text" },
                        onQuantityChange = { id, text -> calls += "quantity $id $text" },
                        onPriceChange = { id, text -> calls += "price $id $text" },
                        onToggleUnchanged = { calls += "unchanged $it" },
                        onMarkRestUnchanged = { calls += "rest" },
                        onSave = { calls += "save" },
                        onAskDiscard = { calls += "ask" },
                        onDismissDiscard = { calls += "keep" },
                        onDiscard = { calls += "discard" },
                    ),
                    backupReminder = backupReminder,
                )
            }
        }
    }

    private fun card(
        id: String,
        name: String,
        vararg rows: Pair<QuickUpdateRow, Boolean>,
    ) = QuickUpdateCardState(
        id,
        name,
        rows.map { (row, locked) ->
            QuickUpdateRowState(row, RowEntry.Untouched, locked)
        },
    )

    private fun top(text: String) =
        composeRule
            .onNodeWithText(text)
            .fetchSemanticsNode()
            .boundsInRoot.top

    @Test
    fun eachPlatformIsACardInOrderAndEachRowShowsTheLastValuation() {
        show(
            QuickUpdateUiState.Editing(
                testToday,
                listOf(
                    card("tcbs", "TCBS", stockRow("fpt") to false),
                    card("vcb", "Vietcombank", depositRow("sav") to false),
                ),
            ),
        )

        composeRule.onNodeWithText("Ngày cập nhật: 06/12/2026").assertExists()
        composeRule.onNodeWithText("Nguồn: nhập tay").assertExists()
        assertTrue(top("TCBS") < top("Vietcombank"))
        composeRule.onNodeWithText("FPT").assertExists()
        composeRule
            .onNodeWithText("Lần trước: 85.000.000 ₫ · 06/11/2026 · 1.000 cổ phiếu × 85.000 ₫")
            .assertExists()
        composeRule.onNodeWithText("SAV").assertExists()
        composeRule.onNodeWithText("Lần trước: 200.000.000 ₫ · 06/11/2026").assertExists()
    }

    @Test
    fun aStaleRowReadsItsAgeUnderItsLastValuation() {
        show(
            QuickUpdateUiState.Editing(
                testToday,
                listOf(card("vcb", "Vietcombank", depositRow("sav").copy(staleDays = 38) to false)),
            ),
        )

        composeRule.onNode(hasText("SAV") and hasText("Số liệu cũ 38 ngày")).assertExists()
        assertTrue(top("Lần trước: 200.000.000\u00A0₫ · 06/11/2026") < textTop("Số liệu cũ 38 ngày"))
    }

    private fun textTop(text: String) =
        composeRule
            .onNodeWithText(text, useUnmergedTree = true)
            .fetchSemanticsNode()
            .boundsInRoot.top

    @Test
    fun aLockedRowKeepsItsLastValuationAndSaysWhyItIsLocked() {
        show(
            QuickUpdateUiState.Editing(
                testToday,
                listOf(card("vcb", "Vietcombank", depositRow("new", date = testToday.plusDays(1)) to true)),
            ),
        )

        composeRule.onNodeWithText("Lần trước: 200.000.000\u00A0₫ · 07/12/2026").assertExists()
        composeRule.onNodeWithText("Đã có mốc ngày 07/12/2026, sau ngày cập nhật").assertExists()
    }

    @Test
    fun withoutATrackedAssetTheScreenOffersToAddOne() {
        show(QuickUpdateUiState.Empty)

        composeRule.onNodeWithText("Chưa có tài sản nào đang theo dõi").assertExists()
        composeRule.onNodeWithText("Thêm tài sản để cập nhật giá trị mỗi tháng tại đây.").assertExists()
        composeRule.onNodeWithText("Thêm tài sản").performClick()
        assertEquals(1, addClicks)
    }

    @Test
    fun theCloseButtonLeavesTheScreen() {
        show(QuickUpdateUiState.Empty)

        composeRule.onNodeWithText("Cập nhật nhanh").assertExists()
        composeRule.onNodeWithContentDescription("Đóng").performClick()
        assertEquals(1, closeClicks)
    }

    private fun cash(id: String) = depositRow(id).let { it.copy(asset = it.asset.copy(categoryId = "cash")) }

    private fun field(label: String) = composeRule.onNode(hasSetTextAction() and hasText(label))

    @Test
    fun anEditedRowShowsItsChangeAndAQuantityRowItsNewValue() {
        val sav = depositRow("sav")
        val fpt = stockRow("fpt")
        show(
            QuickUpdateUiState.Editing(
                testToday,
                listOf(
                    QuickUpdateCardState(
                        "vcb",
                        "Vietcombank",
                        listOf(
                            QuickUpdateRowState(
                                sav,
                                RowEntry.Edited("201000000"),
                                false,
                                RowChange(BigDecimal("1000000"), BigDecimal("0.5"), false),
                                BigDecimal("201000000"),
                            ),
                            QuickUpdateRowState(
                                fpt,
                                RowEntry.Edited("", "90000"),
                                false,
                                RowChange(BigDecimal("5000000"), BigDecimal("5.9"), false),
                                BigDecimal("90000000"),
                            ),
                        ),
                    ),
                ),
                Progress(2, 2),
            ),
        )

        composeRule.onNodeWithText("▲ +1.000.000\u00A0₫ · +0,5%").assertExists()
        composeRule.onNodeWithText("= 90.000.000\u00A0₫").assertExists()
        field("Số dư gốc").performTextReplacement("202000000")
        field("Số lượng (cổ phiếu)").performTextReplacement("2")
        field("Giá 1 cổ phiếu").performTextReplacement("91000")
        assertTrue(calls.containsAll(listOf("amount sav 202000000", "quantity fpt 2", "price fpt 91000")))
    }

    @Test
    fun anUnchangedRowHidesItsFieldsAndTheChipTogglesIt() {
        show(
            QuickUpdateUiState.Editing(
                testToday,
                listOf(card("vcb", "Vietcombank")).map {
                    it.copy(rows = listOf(QuickUpdateRowState(depositRow("sav"), RowEntry.Unchanged, false)))
                },
                Progress(1, 1),
            ),
        )

        composeRule.onNodeWithText("Không đổi · 200.000.000\u00A0₫").assertExists()
        composeRule.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        composeRule.onNodeWithText("Không đổi").performClick()
        assertEquals(listOf("unchanged sav"), calls)
    }

    @Test
    fun theCountersTheRestButtonAndSaveFollowTheProgress() {
        val rows = listOf(depositRow("a") to false, depositRow("b") to false)
        show(
            QuickUpdateUiState.Editing(
                testToday,
                listOf(card("vcb", "Vietcombank", *rows.toTypedArray()).copy(progress = Progress(1, 2))),
                Progress(1, 2),
                canMarkRest = true,
            ),
        )

        composeRule.onNodeWithText("Đã xong 1/2").assertExists()
        composeRule.onNodeWithText("1/2 xong").assertExists()
        composeRule.onNodeWithText("Các khoản còn lại không đổi").performScrollTo().performClick()
        composeRule.onNodeWithText("Lưu (1)").assertIsEnabled().performClick()
        assertEquals(listOf("rest", "save"), calls)
    }

    @Test
    fun nothingDoneDisablesSaveAndHidesTheRestButtonWhenNoRowIsUntouched() {
        show(QuickUpdateUiState.Editing(testToday, listOf(card("vcb", "Vietcombank")), Progress(0, 0)))

        composeRule.onNodeWithText("Lưu (0)").assertIsNotEnabled()
        composeRule.onNodeWithText("Các khoản còn lại không đổi").assertDoesNotExist()
    }

    @Test
    fun nextGoesThroughEveryFieldAcrossCardsSkippingLockedAndUnchangedRows() {
        val unchanged = depositRow("same")
        show(
            QuickUpdateUiState.Editing(
                testToday,
                listOf(
                    card(
                        "vcb",
                        "Vietcombank",
                        cash("a") to false,
                        depositRow("locked", date = testToday.plusDays(1)) to true,
                    ),
                    card("tcbs", "TCBS", stockRow("fpt") to false).let {
                        it.copy(rows = it.rows + QuickUpdateRowState(unchanged, RowEntry.Unchanged, false))
                    },
                    card("acb", "ACB", depositRow("d") to false),
                ),
                Progress(1, 4),
            ),
        )

        field("Số dư").performImeAction()
        field("Số lượng (cổ phiếu)").assertIsFocused().performImeAction()
        field("Giá 1 cổ phiếu").assertIsFocused().performImeAction()
        field("Số dư gốc").assertIsFocused()
        composeRule.onNode(hasSetTextAction() and hasText("Số dư gốc") and hasImeAction(ImeAction.Done)).assertExists()
        composeRule.onAllNodes(hasSetTextAction()).assertCountEquals(4)
    }

    private fun editing(vararg rows: QuickUpdateRowState) =
        QuickUpdateUiState.Editing(
            testToday,
            listOf(QuickUpdateCardState("vcb", "Vietcombank", rows.toList())),
            Progress(1, 2),
        )

    @Test
    fun wrongNumbersShowUnderTheirFieldsInTheWordsOfThisScreen() {
        show(
            editing(
                QuickUpdateRowState(
                    stockRow("fpt"),
                    RowEntry.Edited("0", "0"),
                    false,
                    errors = setOf(AssetError.QuantityInvalid, AssetError.PriceInvalid),
                ),
                QuickUpdateRowState(
                    depositRow("sav"),
                    RowEntry.Edited("1"),
                    false,
                    errors = setOf(AssetError.ValuationAmountInvalid),
                ),
            ),
        )

        composeRule.onNodeWithText("Số lượng phải lớn hơn 0.").assertExists()
        composeRule.onNodeWithText("Giá phải lớn hơn 0.").assertExists()
        composeRule.onNodeWithText("Số tiền phải là số nguyên từ 0 trở lên.").assertExists()
    }

    @Test
    fun aFailedSaveMovesToTheFirstWrongField() {
        show(
            editing(
                QuickUpdateRowState(cash("a"), RowEntry.Edited("1"), false),
                QuickUpdateRowState(
                    stockRow("fpt"),
                    RowEntry.Edited("", "0"),
                    false,
                    errors = setOf(AssetError.PriceInvalid),
                ),
            ).copy(errorFocusRequest = 1),
        )

        field("Giá 1 cổ phiếu").assertIsFocused()
    }

    @Test
    fun theUpdateDateOpensThePicker() {
        show(editing(QuickUpdateRowState(depositRow("sav"), RowEntry.Untouched, false)))

        composeRule.onNodeWithText("Ngày cập nhật: 06/12/2026").performClick()

        composeRule.onNodeWithText("Chọn").assertExists()
    }

    @Test
    fun theResultShowsWhatWasSavedAndHowTheTotalMoved() {
        show(
            QuickUpdateUiState.Saved(
                QuickUpdateSummary(testToday, 1, 1, BigDecimal("285000000"), BigDecimal("286000000")),
            ),
        )

        composeRule.onNodeWithText("Đã cập nhật 2 tài sản").assertExists()
        composeRule.onNodeWithText("1 đã sửa · 1 không đổi · ngày 06/12/2026").assertExists()
        composeRule.onNodeWithText("285.000.000\u00A0₫ → 286.000.000\u00A0₫").assertExists()
        composeRule.onNodeWithText("▲ +1.000.000\u00A0₫ · +0,4%").assertExists()
        composeRule.onNodeWithText("Xong").performClick()
        assertEquals(1, closeClicks)
    }

    private fun saved() =
        QuickUpdateUiState.Saved(
            QuickUpdateSummary(testToday, 1, 1, BigDecimal("285000000"), BigDecimal("286000000")),
        )

    @Test
    fun theResultSaysWhenTheLastBackupWasAndOffersToBackUpNow() {
        show(saved(), BackupReminder(LocalDate.of(2026, 12, 8)) { calls += "backup" })

        composeRule.onNodeWithText("Sao lưu gần nhất: 08/12/2026").assertExists()
        composeRule.onNodeWithText("Sao lưu ngay").performClick()
        assertEquals(listOf("backup"), calls)
    }

    @Test
    fun theResultSaysSoWhenThereWasNeverABackupAndStillOffersOne() {
        show(saved(), BackupReminder(null) { calls += "backup" })

        composeRule.onNodeWithText("Chưa sao lưu lần nào").assertExists()
        composeRule.onNodeWithText("Sao lưu gần nhất", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Sao lưu ngay").assertExists()
    }

    @Test
    fun theBackupLineSitsBetweenTheTotalAndDone() {
        show(saved(), BackupReminder(null) {})

        val backup =
            composeRule
                .onNodeWithText("Sao lưu ngay")
                .fetchSemanticsNode()
                .boundsInRoot.top
        val done =
            composeRule
                .onNodeWithText("Xong")
                .fetchSemanticsNode()
                .boundsInRoot.top
        val total =
            composeRule
                .onNodeWithText("Tổng tài sản")
                .fetchSemanticsNode()
                .boundsInRoot.top
        assertTrue(backup in total..done)
    }

    @Test
    fun withoutAReminderTheResultHasNoBackupLine() {
        show(saved())

        composeRule.onNodeWithText("Sao lưu ngay").assertDoesNotExist()
        composeRule.onNodeWithText("Chưa sao lưu lần nào").assertDoesNotExist()
    }

    @Test
    fun theCashFlowQuestionsAreAskedBelowTheTotal() {
        show(QuickUpdateUiState.Saved(promptSummary))

        composeRule.onNodeWithText("Có tiền vào hoặc ra không?").assertExists()
        composeRule.onNodeWithText("Ghi nạp 10.000.000\u00A0₫").assertExists()
        val total =
            composeRule
                .onNodeWithText("Tổng tài sản")
                .fetchSemanticsNode()
                .boundsInRoot.top
        val question =
            composeRule
                .onNodeWithText("Có tiền vào hoặc ra không?")
                .fetchSemanticsNode()
                .boundsInRoot.top
        assertTrue(total < question)
    }

    @Test
    fun aResultWithTheSameTotalSaysUnchanged() {
        show(
            QuickUpdateUiState.Saved(
                QuickUpdateSummary(testToday, 0, 3, BigDecimal("285000000"), BigDecimal("285000000")),
            ),
        )

        composeRule.onNodeWithText("Đã cập nhật 3 tài sản").assertExists()
        composeRule.onNodeWithText("Không đổi").assertExists()
    }

    @Test
    fun closingWithChangesAsksFirstAndWithoutChangesLeaves() {
        var state by mutableStateOf(editing(QuickUpdateRowState(depositRow("sav"), RowEntry.Edited("1"), false)))
        composeRule.setContent {
            AmountsVisible {
                QuickUpdateScreen(
                    state,
                    QuickUpdateActions(
                        onClose = { closeClicks++ },
                        onAddAsset = {},
                        onAskDiscard = { calls += "ask" },
                    ),
                )
            }
        }

        composeRule.onNodeWithContentDescription("Đóng").performClick()
        assertEquals(listOf("ask"), calls)
        assertEquals(0, closeClicks)

        state = state.copy(progress = Progress(0, 2))
        composeRule.onNodeWithContentDescription("Đóng").performClick()
        assertEquals(1, closeClicks)
    }

    @Test
    fun theDiscardQuestionDropsTheChangesOrKeepsEditing() {
        show(editing(QuickUpdateRowState(depositRow("sav"), RowEntry.Edited("1"), false)).copy(askDiscard = true))

        composeRule.onNodeWithText("Bỏ thay đổi?").assertExists()
        composeRule.onNodeWithText("Tiếp tục sửa").performClick()
        composeRule.onNodeWithText("Bỏ").performClick()
        assertEquals(listOf("keep", "discard"), calls)
        assertEquals(1, closeClicks)
    }

    // F-004: a custom group id falls to the generic amount label, so the row needs no change.
    @Test
    fun aTotalValueRowInACustomGroupAsksForTheCurrentValue() {
        val row = depositRow("ins").let { it.copy(asset = it.asset.copy(categoryId = "c1")) }
        show(editing(QuickUpdateRowState(row, RowEntry.Untouched, false)))

        field("Giá trị hiện tại").assertExists()
    }

    private fun threeCards() =
        QuickUpdateUiState.Editing(
            testToday,
            listOf(
                card("vcb", "Vietcombank", cash("a") to false),
                card("tcbs", "TCBS", stockRow("fpt") to false),
                card("acb", "ACB", depositRow("d") to false),
            ),
            Progress(1, 4),
        )

    @Test
    fun theKeypadsTiepKeyMovesOnAndTheLastFieldSaysXong() {
        show(threeCards())

        field("Số dư").performClick()
        composeRule.amountKey("Tiếp").performClick()
        field("Số lượng (cổ phiếu)").assertIsFocused()
        composeRule.amountKey("Tiếp").assertDoesNotExist()

        field("Số lượng (cổ phiếu)").performImeAction()
        field("Giá 1 cổ phiếu").assertIsFocused()
        composeRule.amountKey("Tiếp").performClick()
        field("Số dư gốc").assertIsFocused()
        composeRule.amountKey("Xong").performClick()

        composeRule.amountKey("Xong").assertDoesNotExist()
    }

    @Test
    fun aRowTypedAsAnExpressionIsSentAsItsResultAndSaveCommitsItFirst() {
        show(threeCards())

        field("Số dư").performClick()
        composeRule.pressAmountKeys("2", "000", "000", "cộng", "5", "000", "000")
        composeRule.onNodeWithText("Lưu (1)").performClick()

        assertEquals(listOf("amount a 7000000", "save"), calls.takeLast(2))
        composeRule.textField("7.000.000").assertExists()
    }

    @Test
    fun backWithTheKeypadOpenClosesItWithoutAskingToDiscard() {
        show(editing(QuickUpdateRowState(cash("a"), RowEntry.Edited("1"), false)))
        field("Số dư").performClick()
        composeRule.amountKey("Xong").assertIsDisplayed()

        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()

        composeRule.amountKey("Xong").assertDoesNotExist()
        assertFalse("ask" in calls)
    }
}
