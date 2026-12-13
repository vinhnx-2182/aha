package com.aha.wealth.presentation.analytics.calculation

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.aha.wealth.core.designsystem.AhaTheme
import com.aha.wealth.domain.analytics.FlowLine
import com.aha.wealth.domain.analytics.GainBreakdown
import com.aha.wealth.domain.analytics.GainResult
import com.aha.wealth.domain.analytics.PeriodChoice
import com.aha.wealth.domain.portfolio.FlowSource
import com.aha.wealth.domain.portfolio.PortfolioFixtureA
import com.aha.wealth.domain.portfolio.PortfolioFlow
import com.aha.wealth.domain.transaction.CashFlow
import com.aha.wealth.domain.transaction.TransactionType
import com.aha.wealth.testing.AmountsVisible
import com.aha.wealth.testing.assertNoAmountShown
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal

/** S-203's "Nạp vào" and "Rút ra" cards. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class FlowSectionTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val fixture = PortfolioFixtureA
    private val transactionsOpened = mutableListOf<String>()
    private val assetsOpened = mutableListOf<String>()

    private val actions =
        FlowActions(onOpenTransaction = { transactionsOpened += it }, onOpenAsset = { assetsOpened += it })

    private fun sumOf(
        lines: List<FlowLine>?,
        direction: CashFlow,
    ) = lines.orEmpty().filter { it.flow.direction == direction }.fold(BigDecimal.ZERO) { sum, it ->
        sum +
            it.flow.amount
    }

    /** [lines] null is "still loading"; the totals default to what the lines add up to. */
    private fun show(
        lines: List<FlowLine>?,
        visible: Boolean = true,
        deposits: BigDecimal = sumOf(lines, CashFlow.IN),
        withdrawals: BigDecimal = sumOf(lines, CashFlow.OUT),
    ) = composeRule.setContent {
        val content: @Composable () -> Unit = {
            Column {
                FlowSection(CashFlow.IN, deposits, lines, actions)
                FlowSection(CashFlow.OUT, withdrawals, lines, actions)
            }
        }
        if (visible) AmountsVisible(content) else AhaTheme { content() }
    }

    /** The totals come from the gain, as on the screen, and the lines from the flows behind it. */
    private fun showGain(
        choice: PeriodChoice,
        visible: Boolean = true,
    ) {
        val gain = GainBreakdown.of(fixture.ledger(), choice, fixture.today) as GainResult.Available
        show(linesOf(choice), visible, gain.deposits, gain.withdrawals)
    }

    private fun linesOf(choice: PeriodChoice): List<FlowLine> =
        (GainBreakdown.of(fixture.ledger(), choice, fixture.today) as GainResult.Available)
            .flows
            .map { flow ->
                FlowLine(flow, fixture.assets.first { it.id == flow.assetId }.name, null)
            }.sortedWith(compareBy({ it.flow.date }, { it.assetName }))

    private fun flow(
        direction: CashFlow,
        source: FlowSource,
        asset: String = fixture.fundC.id,
        amount: String = "3000000",
    ) = PortfolioFlow(fixture.q3, BigDecimal(amount), direction, asset, source)

    private fun line(
        flow: PortfolioFlow,
        other: String? = null,
    ) = FlowLine(flow, fixture.assets.first { it.id == flow.assetId }.name, other)

    @Test
    fun theLastUpdateListsWhatWentIn() {
        showGain(PeriodChoice.LastUpdate)

        composeRule.onNodeWithText("Nạp vào").assertIsDisplayed()
        composeRule.onNodeWithText("+63.000.000 ₫").assertIsDisplayed()
        composeRule.onNodeWithText("Quỹ mở C · Nạp").assertIsDisplayed()
        composeRule.onNodeWithText("15/11/2026 · giao dịch").assertIsDisplayed()
        composeRule.onNodeWithText("+5.000.000 ₫").assertIsDisplayed()
        composeRule.onNodeWithText("Sổ tiết kiệm D · Tài sản mới").assertIsDisplayed()
        composeRule.onNodeWithText("01/12/2026 · giá trị ban đầu, tính là nạp").assertIsDisplayed()
        composeRule.onNodeWithText("+50.000.000 ₫").assertIsDisplayed()
        composeRule.onNodeWithText("Sổ tiết kiệm A · Nạp").assertIsDisplayed()
        composeRule.onNodeWithText("10/12/2026 · giao dịch").assertIsDisplayed()
        composeRule.onNodeWithText("+8.000.000 ₫").assertIsDisplayed()
    }

    @Test
    fun theLastUpdateListsWhatCameOutAndWhyTheMoveCancels() {
        showGain(PeriodChoice.LastUpdate)

        composeRule.onNodeWithText("Rút ra").assertIsDisplayed()
        // The card's total and the line of the stopped asset.
        composeRule.onAllNodesWithText("−50.000.000 ₫").assertCountEquals(2)
        composeRule.onNodeWithText("Sổ tiết kiệm B · Ngừng theo dõi").assertIsDisplayed()
        composeRule.onNodeWithText("01/12/2026 · giá trị lúc ngừng, tính là rút").assertIsDisplayed()
        composeRule
            .onNodeWithText(
                "Tiền chuyển từ tài sản ngừng theo dõi sang tài sản mới (ví dụ sổ đáo hạn sang sổ mới) " +
                    "tự triệt tiêu, không làm đổi Kiếm được.",
            ).assertIsDisplayed()
    }

    @Test
    fun anEmptyPeriodSaysSoForBothCards() {
        showGain(PeriodChoice.Custom(fixture.q1, fixture.q2))

        composeRule.onNodeWithText("Không có khoản nạp nào trong kỳ.").assertIsDisplayed()
        composeRule.onNodeWithText("Không có khoản rút nào trong kỳ.").assertIsDisplayed()
        composeRule.onNodeWithText("Tiền chuyển từ", substring = true).assertDoesNotExist()
    }

    @Test
    fun whileTheLinesLoadTheTotalsShowAndNothingSaysTheListIsEmpty() {
        show(null, deposits = BigDecimal("63000000"), withdrawals = BigDecimal("50000000"))

        composeRule.onNodeWithText("+63.000.000\u00A0₫").assertIsDisplayed()
        composeRule.onNodeWithText("−50.000.000\u00A0₫").assertIsDisplayed()
        composeRule.onNodeWithText("Không có khoản nạp nào trong kỳ.").assertDoesNotExist()
        composeRule.onNodeWithText("Không có khoản rút nào trong kỳ.").assertDoesNotExist()
    }

    @Test
    fun withoutAStoppedAssetThereIsNothingToCancel() {
        show(linesOf(PeriodChoice.LastUpdate).filter { it.flow.source !is FlowSource.StoppedAsset })

        composeRule.onNodeWithText("Sổ tiết kiệm D · Tài sản mới").assertIsDisplayed()
        composeRule.onNodeWithText("Tiền chuyển từ", substring = true).assertDoesNotExist()
    }

    @Test
    fun everyKindOfTransactionHasItsOwnLabel() {
        show(
            listOf(
                line(flow(CashFlow.IN, FlowSource.Transaction("a", TransactionType.BUY))),
                line(
                    flow(
                        CashFlow.IN,
                        FlowSource.Transaction("b", TransactionType.TRANSFER),
                        asset = fixture.savingsA.id,
                    ),
                    other = "Tài khoản Vietcombank",
                ),
                line(flow(CashFlow.OUT, FlowSource.Transaction("c", TransactionType.SELL))),
                line(flow(CashFlow.OUT, FlowSource.Transaction("d", TransactionType.WITHDRAW), asset = fixture.abc.id)),
                line(
                    flow(
                        CashFlow.OUT,
                        FlowSource.Transaction("e", TransactionType.TRANSFER),
                        asset = fixture.waiting.id,
                    ),
                    other = "Tài khoản Vietcombank",
                ),
            ),
        )

        composeRule.onNodeWithText("Quỹ mở C · Mua bằng tiền mới").assertIsDisplayed()
        composeRule.onNodeWithText("Sổ tiết kiệm A · Chuyển từ Tài khoản Vietcombank").assertIsDisplayed()
        composeRule.onNodeWithText("Quỹ mở C · Bán, rút tiền ra ngoài").assertIsDisplayed()
        composeRule.onNodeWithText("${fixture.abc.name} · Rút").assertIsDisplayed()
        composeRule.onNodeWithText("${fixture.waiting.name} · Chuyển sang Tài khoản Vietcombank").assertIsDisplayed()
    }

    @Test
    fun aNewAssetPartlyRecordedAsADepositSaysHowMuchWasLeftOut() {
        show(
            listOf(
                line(
                    flow(
                        CashFlow.IN,
                        FlowSource.NewAsset(BigDecimal("50000000"), BigDecimal("20000000")),
                        asset = fixture.savingsD.id,
                        amount = "30000000",
                    ),
                ),
            ),
        )

        composeRule
            .onNodeWithText("10/12/2026 · giá trị ban đầu 50.000.000 ₫, trừ 20.000.000 ₫ đã ghi")
            .assertIsDisplayed()
        // The card's total and the line itself.
        composeRule.onAllNodesWithText("+30.000.000 ₫").assertCountEquals(2)
    }

    @Test
    fun touchingATransactionOpensItAndTouchingAnAssetOpensTheAsset() {
        showGain(PeriodChoice.LastUpdate)

        composeRule.onNodeWithText("Quỹ mở C · Nạp").performClick()
        composeRule.onNodeWithText("Sổ tiết kiệm D · Tài sản mới").performClick()
        composeRule.onNodeWithText("Sổ tiết kiệm B · Ngừng theo dõi").performClick()

        assertEquals(listOf("tx-fund"), transactionsOpened)
        assertEquals(listOf("sav-d", "sav-b"), assetsOpened)
    }

    @Test
    fun hiddenAmountsShowNoNumberButStillShowTheNames() {
        showGain(PeriodChoice.LastUpdate, visible = false)

        composeRule.assertNoAmountShown()
        composeRule.onNodeWithText("Quỹ mở C · Nạp").assertIsDisplayed()
        composeRule.onNodeWithText("15/11/2026 · giao dịch").assertIsDisplayed()
    }
}
