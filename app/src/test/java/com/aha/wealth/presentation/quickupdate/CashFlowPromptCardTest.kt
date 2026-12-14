package com.aha.wealth.presentation.quickupdate

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.aha.wealth.core.designsystem.AhaTheme
import com.aha.wealth.core.designsystem.AmountKeypadHost
import com.aha.wealth.domain.quickupdate.CashFlowPrompt
import com.aha.wealth.domain.quickupdate.PromptAnswer
import com.aha.wealth.domain.quickupdate.PromptAnswerResult
import com.aha.wealth.domain.transaction.TransactionError
import com.aha.wealth.domain.transaction.TransactionType
import com.aha.wealth.domain.transaction.sampleValuation
import com.aha.wealth.domain.transaction.testTransaction
import com.aha.wealth.testing.AmountsVisible
import com.aha.wealth.testing.assertNoAmountShown
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal
import java.time.LocalDate

/** S-205 of F-103: the "Có tiền vào hoặc ra không?" card and its total-value rows. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class CashFlowPromptCardTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val calls = mutableListOf<String>()
    private val actions =
        PromptActions(
            onRecord = { calls += "record:${it.assetId}" },
            onOpenForm = { calls += "open:${it.assetId}" },
            onFormChange = { id, _ -> calls += "change:$id" },
            onCancelForm = { calls += "cancel:$it" },
            onDismiss = { calls += "dismiss:$it" },
            onUndo = { calls += "undo:$it" },
        )

    private val valuePrompts = listOf(bookAPrompt, fundCPrompt, waitingCashPrompt)

    private fun show(
        prompts: List<CashFlowPrompt> = valuePrompts,
        states: Map<String, PromptState> = emptyMap(),
    ) = composeRule.setContent {
        AmountsVisible {
            AmountKeypadHost {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    CashFlowPromptCard(prompts, promptUpdateDate, states, actions)
                }
            }
        }
    }

    private fun text(value: String) = composeRule.onNodeWithText(value).performScrollTo().assertIsDisplayed()

    @Test
    fun sampleAAsksAboutBookAFundCAndTheWaitingCash() {
        show()

        text("Có tiền vào hoặc ra không?")
        text("Những thay đổi dưới đây có thể do bạn nạp, rút, mua hoặc bán. Ghi lại để số \"Đầu tư kiếm được\" đúng.")
        text("Sổ tiết kiệm A")
        text("200.000.000\u00A0₫ → 210.000.000\u00A0₫ (+5,0%)")
        text("Ghi nạp 10.000.000\u00A0₫")
        text("Quỹ mở C")
        text("Đã trừ 5.000.000\u00A0₫ bạn ghi nạp ngày 15/11. Phần còn lại: +3.000.000\u00A0₫.")
        text("Ghi nạp 3.000.000\u00A0₫")
        text("Tiền chờ đầu tư – Công ty CK B")
        text("20.000.000\u00A0₫ → 15.250.000\u00A0₫ (−23,8%)")
        text("Có phải bạn rút tiền ra ngoài?")
        text("Ghi rút 4.750.000\u00A0₫")
    }

    @Test
    fun theButtonsOfAQuestionGoToTheirActions() {
        show(listOf(bookAPrompt))

        text("Có phải bạn nạp tiền?")
        composeRule.onNodeWithText("Ghi nạp 10.000.000\u00A0₫").performClick()
        composeRule.onNodeWithText("Sửa số").performClick()
        composeRule.onNodeWithText("Không phải").performClick()

        assertEquals(listOf("record:so-a", "open:so-a", "dismiss:so-a"), calls)
    }

    @Test
    fun theFormShowsTheTypedAmountTheDateAndWhatStaysEarnings() {
        show(listOf(bookAPrompt), mapOf("so-a" to PromptState.Editing(PromptAnswer.Value("8000000", promptUpdateDate))))

        text("Số tiền nạp")
        text("10/12/2026")
        text("Phần còn lại +2.000.000\u00A0₫ sẽ tính là kiếm được.")
        composeRule.onNode(hasText("Ghi nạp") and !hasText("Ghi nạp 10.000.000\u00A0₫")).performClick()
        composeRule.onNodeWithText("Huỷ").performClick()

        assertEquals(listOf("record:so-a", "cancel:so-a"), calls)
    }

    @Test
    fun aWithdrawalFormSaysSo() {
        show(
            listOf(waitingCashPrompt),
            mapOf("cho" to PromptState.Editing(PromptAnswer.Value("4000000", promptUpdateDate))),
        )

        text("Số tiền rút")
        text("Phần còn lại −750.000\u00A0₫ sẽ tính là kiếm được.")
        text("Ghi rút")
    }

    @Test
    fun theErrorsShowUnderTheirFields() {
        val invalid = PromptAnswerResult.Invalid(setOf(TransactionError.AmountInvalid), promptPreviousDate)
        show(
            listOf(bookAPrompt),
            mapOf("so-a" to PromptState.Editing(PromptAnswer.Value("", LocalDate.of(2026, 11, 10)), invalid)),
        )

        text("Nhập số tiền lớn hơn 0.")
        text("Chọn ngày sau 10/11/2026 (lần định giá trước) và không sau ngày cập nhật.")
    }

    @Test
    fun aRecordedRowSaysSoAndCanBeUndone() {
        show(
            listOf(bookAPrompt, waitingCashPrompt),
            mapOf(
                "so-a" to PromptState.Recorded("tx-1", PromptAnswer.Value("8000000", promptUpdateDate)),
                "cho" to PromptState.Recorded("tx-2", PromptAnswer.Value("4750000", promptUpdateDate)),
            ),
        )

        text("✓ Đã ghi nạp 8.000.000\u00A0₫")
        text("✓ Đã ghi rút 4.750.000\u00A0₫")
        composeRule.onAllNodesWithText("Hoàn tác")[0].performClick()

        assertEquals(listOf("undo:so-a"), calls)
    }

    @Test
    fun aDismissedRowGoesAndNoRowLeftMeansNoCard() {
        show(states = mapOf("quy-c" to PromptState.Dismissed))

        composeRule.onNodeWithText("Quỹ mở C").assertDoesNotExist()
        text("Sổ tiết kiệm A")
    }

    @Test
    fun noQuestionMeansNoCard() {
        show(listOf(bookAPrompt), mapOf("so-a" to PromptState.Dismissed))

        composeRule.onNodeWithText("Có tiền vào hoặc ra không?").assertDoesNotExist()
    }

    @Test
    fun severalRecordedTransactionsAreSummedUp() {
        val second =
            testTransaction(
                TransactionType.WITHDRAW,
                "1000000",
                id = "w",
                assetId = "quy-c",
                date = LocalDate.of(2026, 11, 20),
            )
        show(
            listOf(
                fundCPrompt.copy(
                    explained = BigDecimal("4000000"),
                    explainedBy = listOf(fundCDeposit, second),
                    remaining = BigDecimal("4000000"),
                ),
            ),
        )

        text("Đã trừ 4.000.000\u00A0₫ bạn đã ghi. Phần còn lại: +4.000.000\u00A0₫.")
    }

    @Test
    fun aRowThatWasWorthNothingHasNoPercent() {
        show(
            listOf(
                bookAPrompt.copy(
                    before = sampleValuation("so-a", "0", date = promptPreviousDate),
                    after = BigDecimal("1000000"),
                    remaining = BigDecimal("1000000"),
                    percent = null,
                ),
            ),
        )

        text("0\u00A0₫ → 1.000.000\u00A0₫")
    }

    @Test
    fun hiddenAmountsAreMaskedButThePercentStays() {
        composeRule.setContent {
            AhaTheme {
                AmountKeypadHost {
                    CashFlowPromptCard(
                        listOf(bookAPrompt),
                        promptUpdateDate,
                        emptyMap(),
                        actions,
                    )
                }
            }
        }

        composeRule.onNodeWithText("(+5,0%)", substring = true).assertIsDisplayed()
        composeRule.assertNoAmountShown()
    }

    @Test
    fun hiddenAmountsAreMaskedOnARecordedRowToo() {
        composeRule.setContent {
            AhaTheme {
                AmountKeypadHost {
                    CashFlowPromptCard(
                        listOf(bookAPrompt),
                        promptUpdateDate,
                        mapOf("so-a" to PromptState.Recorded("tx-1", PromptAnswer.Value("8000000", promptUpdateDate))),
                        actions,
                    )
                }
            }
        }

        composeRule.onNodeWithText("✓ Đã ghi nạp", substring = true).assertIsDisplayed()
        composeRule.assertNoAmountShown()
    }
}
