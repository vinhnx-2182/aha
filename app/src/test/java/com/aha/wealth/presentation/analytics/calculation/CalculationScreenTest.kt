package com.aha.wealth.presentation.analytics.calculation

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.aha.wealth.core.designsystem.AhaTheme
import com.aha.wealth.domain.analytics.FlowLine
import com.aha.wealth.domain.analytics.GainBreakdown
import com.aha.wealth.domain.analytics.GainResult
import com.aha.wealth.domain.analytics.PeriodChoice
import com.aha.wealth.domain.analytics.PeriodGap
import com.aha.wealth.domain.analytics.noDataStatus
import com.aha.wealth.domain.portfolio.PortfolioFixtureA
import com.aha.wealth.testing.AmountsVisible
import com.aha.wealth.testing.assertNoAmountShown
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal

/** S-203's formula and portfolio value cards on sample data A. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class CalculationScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val fixture = PortfolioFixtureA
    private var backs = 0
    private var canceledShown = 0

    private fun show(
        gain: GainResult?,
        visible: Boolean = true,
        lines: List<FlowLine>? = emptyList(),
        canceled: Boolean = false,
    ) = composeRule.setContent {
        val actions = CalculationActions(onBack = { backs++ }, onCanceledShown = { canceledShown++ })
        if (visible) {
            AmountsVisible { CalculationScreen(gain, lines, actions, canceled = canceled) }
        } else {
            AhaTheme { CalculationScreen(gain, lines, actions, canceled = canceled) }
        }
    }

    private fun lastUpdate() = GainBreakdown.of(fixture.ledger(), PeriodChoice.LastUpdate, fixture.today)

    private fun assetRows() = composeRule.onAllNodesWithTag(ASSET_ROW_TAG)

    @Test
    fun theLastUpdateShowsThePeriodAndTheSumWithRealFigures() {
        show(lastUpdate())

        composeRule.onNodeWithText("Cách tính").assertIsDisplayed()
        composeRule.onNodeWithText("Kỳ từ lần cập nhật 10/11/2026 đến 10/12/2026").assertIsDisplayed()
        composeRule.onNodeWithText("Kiếm được = cuối kỳ − đầu kỳ − bỏ thêm").assertIsDisplayed()
        composeRule
            .onNodeWithText("407.500.000 − 389.000.000 − 13.000.000 = +5.500.000 ₫")
            .assertIsDisplayed()
    }

    @Test
    fun aNegativeNetPutInIsWrittenWithABracketedMinus() {
        val ledger = lastUpdate() as GainResult.Available
        show(ledger.copy(deposits = BigDecimal.ZERO, withdrawals = BigDecimal("10000000")))

        composeRule
            .onNodeWithText("407.500.000 − 389.000.000 − (−10.000.000) = +28.500.000 ₫")
            .assertIsDisplayed()
    }

    @Test
    fun aLossIsWrittenWithAMinusSign() {
        val ledger = lastUpdate() as GainResult.Available
        show(ledger.copy(deposits = BigDecimal("100000000"), withdrawals = BigDecimal.ZERO))

        composeRule
            .onNodeWithText("407.500.000 − 389.000.000 − 100.000.000 = −81.500.000 ₫")
            .assertIsDisplayed()
    }

    @Test
    fun theTwoEndsCountTheirAssetsAndStartCollapsed() {
        show(lastUpdate())

        composeRule.onNodeWithText("Giá trị danh mục").assertIsDisplayed()
        composeRule.onNodeWithText("Đầu kỳ · 10/11/2026").assertIsDisplayed()
        composeRule.onNodeWithText("6 tài sản · mốc định giá gần nhất tính đến ngày này").assertIsDisplayed()
        composeRule.onNodeWithText("389.000.000 ₫").assertIsDisplayed()
        composeRule.onNodeWithText("Cuối kỳ · 10/12/2026").assertIsDisplayed()
        composeRule.onNodeWithText("6 tài sản").assertIsDisplayed()
        composeRule.onNodeWithText("407.500.000 ₫").assertIsDisplayed()
        assetRows().assertCountEquals(0)
    }

    @Test
    fun theEndOfThePeriodOpensItsAssetsLargestFirst() {
        show(lastUpdate())

        composeRule.onNodeWithText("Cuối kỳ · 10/12/2026").performClick()

        assetRows().assertCountEquals(6)
        assetRows()[0].assert(hasText("Sổ tiết kiệm A"))
        assetRows()[0].assert(hasText("Mốc 10/12/2026"))
        assetRows()[0].assert(hasText("210.000.000 ₫"))
    }

    @Test
    fun touchingTheRowAgainClosesTheList() {
        show(lastUpdate())

        composeRule.onNodeWithText("Đầu kỳ · 10/11/2026").performClick()
        assetRows().assertCountEquals(6)
        composeRule.onNodeWithText("Đầu kỳ · 10/11/2026").performClick()

        assetRows().assertCountEquals(0)
    }

    @Test
    fun withoutAFigureItGivesTheTitleAndTheReasonOnly() {
        show(GainResult.Unavailable(PeriodGap.NoUpdates, null, noDataStatus))

        composeRule.onNodeWithText("Cách tính").assertIsDisplayed()
        composeRule.onNodeWithText("Chưa tính được").assertIsDisplayed()
        composeRule
            .onNodeWithText(
                "Chưa có lần cập nhật nhanh nào. Làm cập nhật nhanh ở tab Tài sản; " +
                    "từ lần thứ hai, bạn sẽ thấy phần đầu tư kiếm được bao nhiêu.",
            ).assertIsDisplayed()
        composeRule.onNodeWithText("Kiếm được = cuối kỳ − đầu kỳ − bỏ thêm").assertDoesNotExist()
        composeRule.onNodeWithText("Giá trị danh mục").assertDoesNotExist()
    }

    @Test
    fun theFlowTotalsFollowTheGainWhileTheLinesAreStillLoading() {
        show(lastUpdate(), lines = null)

        composeRule.onNodeWithText("Nạp vào").assertIsDisplayed()
        composeRule.onNodeWithText("+63.000.000\u00A0₫").assertIsDisplayed()
        composeRule.onNodeWithText("−50.000.000\u00A0₫").assertIsDisplayed()
        composeRule.onNodeWithText("Không có khoản nạp nào trong kỳ.").assertDoesNotExist()
    }

    @Test
    fun whileLoadingOnlyTheBarShows() {
        show(null)

        composeRule.onNodeWithText("Cách tính").assertIsDisplayed()
        composeRule.onNodeWithText("Giá trị danh mục").assertDoesNotExist()
    }

    @Test
    fun hiddenAmountsShowNoNumberButStillShowTheDates() {
        show(lastUpdate(), visible = false)

        composeRule.onNodeWithText("Cuối kỳ · 10/12/2026").performClick()

        composeRule.assertNoAmountShown()
        composeRule.onNodeWithText("Kỳ từ lần cập nhật 10/11/2026 đến 10/12/2026").assertIsDisplayed()
        composeRule.onNodeWithText("Đầu kỳ · 10/11/2026").assertIsDisplayed()
        composeRule.onNodeWithText("Sổ tiết kiệm A", substring = true).assertIsDisplayed()
    }

    @Test
    fun aCanceledTransactionIsConfirmedOnceThenForgotten() {
        show(lastUpdate(), canceled = true)

        composeRule.onNodeWithText("Đã huỷ giao dịch").assertIsDisplayed()
        composeRule.waitUntil(timeoutMillis = 10_000) { canceledShown == 1 }
    }

    @Test
    fun withoutACancelThereIsNoConfirmation() {
        show(lastUpdate())

        composeRule.onNodeWithText("Đã huỷ giao dịch").assertDoesNotExist()
        assertEquals(0, canceledShown)
    }

    @Test
    fun theBackButtonLeaves() {
        show(lastUpdate())

        composeRule.onNodeWithContentDescription("Quay lại").performClick()

        assertEquals(1, backs)
    }
}
