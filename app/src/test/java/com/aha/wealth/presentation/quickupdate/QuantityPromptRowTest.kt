package com.aha.wealth.presentation.quickupdate

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.aha.wealth.core.designsystem.AmountKeypadHost
import com.aha.wealth.domain.asset.AssetUnit
import com.aha.wealth.domain.quickupdate.PromptAnswer
import com.aha.wealth.domain.quickupdate.PromptAnswerResult
import com.aha.wealth.domain.quickupdate.QuantityPrompt
import com.aha.wealth.domain.transaction.TransactionError
import com.aha.wealth.domain.transaction.TransactionType
import com.aha.wealth.domain.transaction.testTransaction
import com.aha.wealth.testing.AmountsVisible
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal
import java.time.LocalDate

/** S-205 of F-103, QP8: a quantity × price row asks about a purchase or a sale with its form open. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class QuantityPromptRowTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val calls = mutableListOf<String>()
    private val answers = mutableListOf<PromptAnswer>()
    private val actions =
        PromptActions(
            onRecord = { calls += "record:${it.assetId}" },
            onFormChange = { id, answer ->
                calls += "change:$id"
                answers += answer
            },
            onDismiss = { calls += "dismiss:$it" },
            onUndo = { calls += "undo:$it" },
        )

    private val buy = PromptAnswer.Trade("50", "95000", "0", promptUpdateDate, externalMoney = true)
    private val sale = abcPrompt.copy(afterQuantity = BigDecimal("60"), remainingQuantity = BigDecimal("-40"))

    private fun show(
        prompt: QuantityPrompt = abcPrompt,
        state: PromptState? = null,
    ) = composeRule.setContent {
        AmountsVisible {
            AmountKeypadHost {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    CashFlowPromptCard(
                        listOf(prompt),
                        promptUpdateDate,
                        state?.let { mapOf(prompt.assetId to it) }.orEmpty(),
                        actions,
                    )
                }
            }
        }
    }

    private fun text(value: String) = composeRule.onNodeWithText(value).performScrollTo().assertIsDisplayed()

    private fun option(label: String) = composeRule.onNode(isSelectable() and hasText(label)).performScrollTo()

    @Test
    fun abcAsksAboutTheBuyWithItsFormFilledIn() {
        show()

        text("Cổ phiếu ABC")
        text("100 → 150 cổ phiếu · giá 95.000 ₫")
        text("Bạn mua thêm 50 cổ phiếu?")
        composeRule.onNode(hasContentDescription("Tiền mua lấy từ đâu")).assertExists()
        option("Tiền mới từ ngoài vào").assertIsSelected()
        option("Tiền có sẵn trong danh mục").assertIsNotSelected()
        text("Số lượng")
        text("Giá")
        text("Phí (gồm thuế)")
        text("10/12/2026")
        text("Thành tiền 4.750.000 ₫ · tính là nạp")
        text("Chọn \"Không phải mua\" khi số lượng tăng do chia tách hoặc cổ phiếu thưởng: giá vốn giữ nguyên.")
    }

    @Test
    fun choosingMoneyAlreadyInThePortfolioGoesToTheViewModel() {
        show()

        option("Tiền có sẵn trong danh mục").performClick()

        assertEquals(listOf(buy.copy(externalMoney = false)), answers)
    }

    @Test
    fun moneyAlreadyInThePortfolioIsNotADeposit() {
        show(state = PromptState.Editing(buy.copy(externalMoney = false)))

        option("Tiền có sẵn trong danh mục").assertIsSelected()
        text("Thành tiền 4.750.000 ₫ · mua bên trong danh mục, không tính là nạp")
    }

    @Test
    fun theButtonsGoToTheirActions() {
        show()

        composeRule.onNodeWithText("Ghi lệnh mua").performScrollTo().performClick()
        composeRule.onNodeWithText("Không phải mua").performScrollTo().performClick()

        assertEquals(listOf("record:abc", "dismiss:abc"), calls)
    }

    @Test
    fun aSaleKeepsTheMoneyByDefaultAndWarnsWhenMoreIsSoldThanHeld() {
        show(
            sale,
            PromptState.Editing(PromptAnswer.Trade("120", "95000", "0", promptUpdateDate, externalMoney = false)),
        )

        text("Bạn bán bớt 40 cổ phiếu?")
        composeRule.onNode(hasContentDescription("Tiền bán đi đâu")).assertExists()
        option("Giữ trong danh mục").assertIsSelected()
        option("Rút tiền ra ngoài").assertIsNotSelected()
        text("Thành tiền 11.400.000 ₫ · giữ trong danh mục, không tính là rút")
        text("Số lượng bán lớn hơn số đang có (100 cổ phiếu).")
        text("Ghi lệnh bán")
        text("Không phải bán")
        text("Chọn \"Không phải bán\" khi số lượng giảm do sửa số nhập sai lần trước: giá vốn giữ nguyên.")
    }

    @Test
    fun moneyTakenOutOfASaleIsAWithdrawal() {
        show(sale, PromptState.Editing(PromptAnswer.Trade("40", "95000", "0", promptUpdateDate, externalMoney = true)))

        text("Thành tiền 3.800.000 ₫ · tính là rút")
    }

    @Test
    fun anOpenFundAsksForItsNav() {
        show(abcPrompt.copy(unit = AssetUnit.FUND_CERT))

        text("NAV / CCQ")
    }

    @Test
    fun theErrorsShowUnderTheirFields() {
        val invalid =
            PromptAnswerResult.Invalid(
                setOf(TransactionError.QuantityInvalid, TransactionError.PriceInvalid, TransactionError.FeeInvalid),
                promptPreviousDate,
            )
        show(state = PromptState.Editing(PromptAnswer.Trade("", "", "x", LocalDate.of(2026, 11, 10), true), invalid))

        text("Nhập số lượng lớn hơn 0.")
        text("Nhập giá lớn hơn 0.")
        text("Phí phải là số nguyên từ 0 trở lên.")
        text("Chọn ngày sau 10/11/2026 (lần định giá trước) và không sau ngày cập nhật.")
    }

    @Test
    fun theBuyAlreadyRecordedIsTakenOff() {
        val recorded =
            testTransaction(
                TransactionType.BUY,
                "2375000",
                id = "b",
                assetId = "abc",
                date = LocalDate.of(2026, 11, 20),
                quantity = "25",
                unitPrice = "95000",
            )
        show(
            abcPrompt.copy(
                explainedQuantity = BigDecimal("25"),
                explainedBy = listOf(recorded),
                remainingQuantity = BigDecimal("25"),
            ),
        )

        text("Đã trừ 25 cổ phiếu bạn ghi mua ngày 20/11. Phần còn lại: +25 cổ phiếu.")
    }

    @Test
    fun aRecordedBuySaysSoAndCanBeUndone() {
        show(state = PromptState.Recorded("tx-1", buy.copy(externalMoney = false)))

        text("✓ Đã ghi mua 50 cổ phiếu")
        composeRule.onNodeWithText("Hoàn tác").performClick()

        assertEquals(listOf("undo:abc"), calls)
    }

    @Test
    fun aRecordedSaleSaysSo() {
        show(sale, PromptState.Recorded("tx-2", PromptAnswer.Trade("40", "95000", "0", promptUpdateDate, false)))

        text("✓ Đã ghi bán 40 cổ phiếu")
    }
}
