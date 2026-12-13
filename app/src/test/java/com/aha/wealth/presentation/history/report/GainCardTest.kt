package com.aha.wealth.presentation.history.report

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.aha.wealth.core.designsystem.AhaTheme
import com.aha.wealth.domain.analytics.AnalysisPeriod
import com.aha.wealth.domain.analytics.GainBreakdown
import com.aha.wealth.domain.analytics.GainResult
import com.aha.wealth.domain.analytics.PeriodChoice
import com.aha.wealth.domain.analytics.PeriodGap
import com.aha.wealth.domain.analytics.noDataStatus
import com.aha.wealth.domain.asset.DefaultAssetCategories
import com.aha.wealth.domain.portfolio.PortfolioFixtureA
import com.aha.wealth.domain.portfolio.PortfolioLedger
import com.aha.wealth.domain.portfolio.PortfolioValueOn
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

/** S-202's "Đầu tư kiếm được" card on sample data A. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class GainCardTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val fixture = PortfolioFixtureA
    private val opened = mutableListOf<Pair<LocalDate, LocalDate>>()

    private fun show(
        gain: GainResult,
        visible: Boolean = true,
    ) = composeRule.setContent {
        if (visible) {
            AmountsVisible { GainCard(gain) { start, end -> opened += start to end } }
        } else {
            AhaTheme { GainCard(gain) { start, end -> opened += start to end } }
        }
    }

    private fun lastUpdate() = GainBreakdown.of(fixture.ledger(), PeriodChoice.LastUpdate, fixture.today)

    private fun amountsOf(
        start: String,
        end: String,
    ): GainResult.Available {
        val period = AnalysisPeriod(fixture.q2, fixture.q3, PeriodChoice.LastUpdate, false, 2)
        return GainResult.Available(
            period,
            PortfolioValueOn(fixture.q2, BigDecimal(start), emptyList()),
            PortfolioValueOn(fixture.q3, BigDecimal(end), emptyList()),
            emptyList(),
            BigDecimal.ZERO,
            BigDecimal.ZERO,
            noDataStatus,
        )
    }

    @Test
    fun theLastUpdateShowsTheGainAndTheFourLinesBehindIt() {
        show(lastUpdate())

        composeRule.onNodeWithText("Đầu tư kiếm được").assertIsDisplayed()
        composeRule.onNodeWithText("▲ +5.500.000 ₫").assertIsDisplayed()
        composeRule.onNodeWithText("Đã trừ tiền bạn tự bỏ thêm. Không phải %.").assertIsDisplayed()
        composeRule.onNodeWithText("Giá trị cuối kỳ (10/12/2026)").assertIsDisplayed()
        composeRule.onNodeWithText("407.500.000 ₫").assertIsDisplayed()
        composeRule.onNodeWithText("− Giá trị đầu kỳ (10/11/2026)").assertIsDisplayed()
        composeRule.onNodeWithText("389.000.000 ₫").assertIsDisplayed()
        composeRule.onNodeWithText("− Bạn bỏ thêm (nạp ròng)").assertIsDisplayed()
        composeRule.onNodeWithText("+13.000.000 ₫").assertIsDisplayed()
        composeRule
            .onNodeWithText("Nạp vào 63.000.000 ₫ · Rút ra 50.000.000 ₫")
            .assertIsDisplayed()
        composeRule.onNodeWithText("= Kiếm được").assertIsDisplayed()
        composeRule.onNodeWithText("+5.500.000 ₫").assertIsDisplayed()
    }

    @Test
    fun aLossIsMarkedWithADownArrowAndAMinusSign() {
        show(amountsOf(start = "100000000", end = "90000000"))

        composeRule.onNodeWithText("▼ −10.000.000 ₫").assertIsDisplayed()
        composeRule.onNodeWithText("−10.000.000 ₫").assertIsDisplayed()
    }

    @Test
    fun noGainIsAZeroWithoutAnArrowOrASign() {
        show(amountsOf(start = "100000000", end = "100000000"))

        // The headline, the net put in and the closing row.
        composeRule.onAllNodesWithText("0\u00A0₫").assertCountEquals(3)
        composeRule.onNodeWithText("▲", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("▼", substring = true).assertDoesNotExist()
    }

    @Test
    fun theLinkOpensTheCalculationOfThePeriod() {
        show(lastUpdate())

        composeRule.onNodeWithText("Xem cách tính").performClick()

        assertEquals(listOf(fixture.q2 to fixture.q3), opened)
    }

    @Test
    fun withoutAnyQuickUpdateItSaysSoAndShowsNoFigure() {
        show(GainResult.Unavailable(PeriodGap.NoUpdates, null, noDataStatus))

        composeRule.onNodeWithText("Chưa tính được").assertIsDisplayed()
        composeRule
            .onNodeWithText(
                "Chưa có lần cập nhật nhanh nào. Làm cập nhật nhanh ở tab Tài sản; " +
                    "từ lần thứ hai, bạn sẽ thấy phần đầu tư kiếm được bao nhiêu.",
            ).assertIsDisplayed()
        assertNoFigure()
    }

    @Test
    fun withASingleUpdateItNamesThatDay() {
        val ledger = fixture.ledger()
        val single = PortfolioLedger(ledger.categories, ledger.assets, ledger.transactions, listOf(fixture.q3))

        show(GainBreakdown.of(single, PeriodChoice.All, fixture.today))

        composeRule
            .onNodeWithText(
                "Kỳ này chỉ có 1 lần cập nhật nhanh (10/12/2026). Cần một lần cập nhật ở đầu kỳ và một lần " +
                    "ở cuối kỳ. Chọn kỳ dài hơn, hoặc chờ lần cập nhật tới.",
            ).assertIsDisplayed()
        assertNoFigure()
    }

    @Test
    fun withNoPortfolioAssetItPointsAtTheGroupSwitch() {
        val none = DefaultAssetCategories.all.map { it.copy(countsAsInvestment = false) }

        show(GainBreakdown.of(fixture.ledger(categories = none), PeriodChoice.LastUpdate, fixture.today))

        composeRule
            .onNodeWithText(
                "Danh mục chưa có tài sản nào trong kỳ này. " +
                    "Kiểm tra công tắc \"Tính vào phần đầu tư\" ở Cài đặt › Nhóm tài sản.",
            ).assertIsDisplayed()
        assertNoFigure()
    }

    @Test
    fun aCustomPeriodEndingBeforeTheFirstUpdateNamesItsLastDay() {
        show(GainResult.Unavailable(PeriodGap.BeforeFirstUpdate(LocalDate.of(2026, 10, 5)), null, noDataStatus))

        composeRule
            .onNodeWithText("Chưa có lần cập nhật nhanh nào tại hoặc trước 05/10/2026.")
            .assertIsDisplayed()
    }

    @Test
    fun hiddenAmountsShowNoNumberButStillShowTheDates() {
        show(lastUpdate(), visible = false)

        composeRule.assertNoAmountShown()
        composeRule.onNodeWithText("Giá trị cuối kỳ (10/12/2026)").assertIsDisplayed()
        composeRule.onNodeWithText("− Giá trị đầu kỳ (10/11/2026)").assertIsDisplayed()
    }

    private fun assertNoFigure() {
        listOf("Giá trị cuối kỳ", "Giá trị đầu kỳ", "Bạn bỏ thêm", "= Kiếm được", "Xem cách tính").forEach {
            composeRule.onNodeWithText(it, substring = true).assertDoesNotExist()
        }
        composeRule.assertNoAmountShown()
    }
}
