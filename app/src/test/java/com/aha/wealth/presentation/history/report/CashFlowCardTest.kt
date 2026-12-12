package com.aha.wealth.presentation.history.report

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.aha.wealth.core.designsystem.AhaTheme
import com.aha.wealth.domain.report.CashFlowReport
import com.aha.wealth.domain.report.MonthlyCashFlow
import com.aha.wealth.domain.report.ReportPeriod
import com.aha.wealth.testing.AmountsVisible
import com.aha.wealth.testing.assertNoAmountShown
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class CashFlowCardTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val periods = mutableListOf<ReportPeriod>()

    private fun month(
        month: Int,
        deposits: String = "0",
        withdrawals: String = "0",
    ) = MonthlyCashFlow(YearMonth.of(2026, month), BigDecimal(deposits), BigDecimal(withdrawals))

    /** The spec's sample over "6 tháng". */
    private val sample =
        CashFlowReport(
            ReportPeriod.SIX_MONTHS,
            listOf(
                month(7),
                month(8),
                month(9),
                month(10, deposits = "30000000"),
                month(11, deposits = "29013500", withdrawals = "5000000"),
                month(12),
            ),
            dataSince = YearMonth.of(2026, 10),
        )

    private fun show(
        report: CashFlowReport,
        visible: Boolean = true,
    ) = composeRule.setContent {
        if (visible) {
            AmountsVisible { CashFlowCard(report) { periods += it } }
        } else {
            AhaTheme { CashFlowCard(report) { periods += it } }
        }
    }

    @Test
    fun aLineUnderThePeriodSaysWhatTheCardCounts() {
        show(sample)

        composeRule
            .onNodeWithText(
                "Chỉ tính tài sản trong danh mục. Tài sản mới thêm tính là nạp, " +
                    "tài sản ngừng theo dõi tính là rút.",
            ).assertIsDisplayed()
    }

    @Test
    fun theSampleShowsItsThreeTotalsAndWhenTheDataStarts() {
        show(sample)

        composeRule.onNodeWithText("Dòng tiền nạp và rút").assertIsDisplayed()
        composeRule.onNodeWithText("6 tháng").assertIsSelected()
        composeRule.onNodeWithText("Có dữ liệu từ 10/2026, khi bắt đầu ghi giao dịch").assertIsDisplayed()
        composeRule.onNodeWithText("Nạp vào").assertIsDisplayed()
        composeRule.onNodeWithText("+59.013.500\u00A0₫").assertIsDisplayed()
        composeRule.onNodeWithText("Rút ra").assertIsDisplayed()
        composeRule.onNodeWithText("−5.000.000\u00A0₫").assertIsDisplayed()
        composeRule.onNodeWithText("Ròng").assertIsDisplayed()
        composeRule.onNodeWithText("+54.013.500\u00A0₫").assertIsDisplayed()
    }

    @Test
    fun thePeriodsArePillsAsWideAsTheirLabelNotHalvesOfTheRow() {
        show(sample)

        // The dashboard's period chips hug their label; a segmented row would give each half of the 411dp screen.
        val sixMonths = composeRule.onNodeWithText("6 tháng").getBoundsInRoot()
        val twelveMonths = composeRule.onNodeWithText("12 tháng").getBoundsInRoot()
        assertTrue(sixMonths.right - sixMonths.left < 150.dp)
        assertTrue(twelveMonths.right - twelveMonths.left < 150.dp)
        assertTrue(twelveMonths.left > sixMonths.right)
    }

    @Test
    fun zeroTotalsCarryNoSign() {
        show(CashFlowReport(ReportPeriod.SIX_MONTHS, (7..12).map { month(it) }, YearMonth.of(2026, 7)))

        composeRule.onAllNodesWithText("0\u00A0₫").assertCountEquals(3)
    }

    @Test
    fun aNetWithdrawalShowsAMinus() {
        show(
            CashFlowReport(
                ReportPeriod.SIX_MONTHS,
                (7..11).map { month(it) } + month(12, deposits = "1000000", withdrawals = "3000000"),
                YearMonth.of(2026, 12),
            ),
        )

        composeRule.onNodeWithText("−2.000.000\u00A0₫").assertIsDisplayed()
    }

    @Test
    fun choosingTwelveMonthsAsksForThatPeriod() {
        show(sample)

        composeRule.onNodeWithText("12 tháng").performClick()

        assertEquals(listOf(ReportPeriod.TWELVE_MONTHS), periods)
    }

    @Test
    fun noDataSinceLineWhenTheDataCoversThePeriod() {
        show(sample.copy(dataSince = YearMonth.of(2025, 1)))

        composeRule.onNodeWithText("Có dữ liệu từ", substring = true).assertDoesNotExist()
    }

    @Test
    fun withoutAnyDepositOrWithdrawalTheCardExplainsHowToGetOne() {
        show(CashFlowReport(ReportPeriod.SIX_MONTHS, (7..12).map { month(it) }, dataSince = null))

        composeRule
            .onNodeWithText(
                "Chưa có nạp / rút nào. Ghi giao dịch Nạp tiền, Rút tiền, chuyển nội bộ giữa tiền mặt và đầu tư, " +
                    "hoặc bật \"Tiền mới từ ngoài vào\" khi mua để thấy dòng tiền.",
            ).assertIsDisplayed()
        composeRule.onNodeWithText("Nạp vào").assertDoesNotExist()
        composeRule.onNodeWithText("6 tháng").assertIsDisplayed()
    }

    @Test
    fun hiddenAmountsAreMaskedWithoutASign() {
        show(sample, visible = false)

        composeRule.onNodeWithText("Nạp vào").assertIsDisplayed()
        composeRule.onAllNodesWithText("••••••\u00A0₫").assertCountEquals(3)
        composeRule.assertNoAmountShown()
    }
}
