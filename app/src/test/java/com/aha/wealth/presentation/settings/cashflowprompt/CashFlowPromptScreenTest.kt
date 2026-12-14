package com.aha.wealth.presentation.settings.cashflowprompt

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.aha.wealth.core.designsystem.AhaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** S-206 of F-103: copy from the prototype, the "%" field, its error and the discard question. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class CashFlowPromptScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val calls = mutableListOf<String>()

    private fun show(state: CashFlowPromptSettingsUiState) {
        composeRule.setContent {
            AhaTheme {
                CashFlowPromptScreen(
                    state = state,
                    onTextChange = { calls += "text:$it" },
                    onSave = { calls += "save" },
                    onBack = { calls += "back" },
                    onConfirmDiscard = { calls += "discard" },
                    onDismissDiscard = { calls += "keep" },
                )
            }
        }
    }

    private val loaded = CashFlowPromptSettingsUiState(isLoading = false, text = "2", initialText = "2")

    @Test
    fun theScreenShowsTheCopyAndTheSavedThreshold() {
        show(loaded)

        composeRule.onNodeWithText("Hỏi tiền vào, ra").assertIsDisplayed()
        composeRule
            .onNodeWithText(
                "Sau mỗi lần cập nhật nhanh, Aha hỏi bạn có nạp, rút, mua hay bán không, để số \"Đầu tư kiếm được\" " +
                    "không tính nhầm tiền bạn bỏ thêm.",
            ).assertIsDisplayed()
        composeRule
            .onNode(
                hasSetTextAction(),
            ).assertTextContains("2")
            .assertTextContains("Hỏi khi giá trị thay đổi quá")
        composeRule.onNodeWithText("%", useUnmergedTree = true).assertIsDisplayed()
        composeRule
            .onNodeWithText(
                "Áp dụng cho tài sản nhập tổng giá trị trong danh mục (tiền gửi, quỹ, tiền chờ đầu tư). So với lần " +
                    "trước, sau khi trừ các giao dịch đã ghi. Mặc định 2%.",
            ).assertIsDisplayed()
        composeRule
            .onNodeWithText(
                "Tài sản nhập số lượng × giá (cổ phiếu, ETF, vàng, trái phiếu) luôn được hỏi khi số lượng đổi.",
            ).assertIsDisplayed()
        composeRule.onNodeWithText("Nhập một số từ 0,5 đến 50.").assertDoesNotExist()
    }

    @Test
    fun typingAndSavingGoToTheViewModel() {
        show(loaded)

        composeRule.onNode(hasSetTextAction()).performTextReplacement("5")
        composeRule.onNodeWithText("Lưu").performClick()
        composeRule.onNodeWithContentDescription("Quay lại").performClick()

        assertEquals(listOf("text:5", "save", "back"), calls)
    }

    @Test
    fun aWrongValueShowsTheErrorUnderTheField() {
        show(loaded.copy(text = "0,4", showError = true))

        composeRule.onNodeWithText("Nhập một số từ 0,5 đến 50.").assertIsDisplayed()
    }

    @Test
    fun leavingAfterAChangeAsksToDiscard() {
        show(loaded.copy(text = "5", showDiscardDialog = true))

        composeRule.onNodeWithText("Bỏ thay đổi?").assertIsDisplayed()
        composeRule.onNodeWithText("Tiếp tục sửa").performClick()
        composeRule.onNodeWithText("Bỏ").performClick()

        assertEquals(listOf("keep", "discard"), calls)
    }
}
