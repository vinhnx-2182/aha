package com.aha.wealth.presentation.dashboard

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.aha.wealth.core.designsystem.AhaTheme
import com.aha.wealth.domain.analytics.GainBreakdown
import com.aha.wealth.domain.analytics.GainResult
import com.aha.wealth.domain.analytics.PeriodChoice
import com.aha.wealth.domain.analytics.PeriodGap
import com.aha.wealth.domain.analytics.noDataStatus
import com.aha.wealth.domain.portfolio.PortfolioFixtureA
import com.aha.wealth.domain.portfolio.PortfolioLedger
import com.aha.wealth.testing.AmountsVisible
import com.aha.wealth.testing.assertNoAmountShown
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal

/** S-201's "Phần đầu tư" card on sample data A. The texts are read from the unmerged tree: the card speaks as one. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class InvestmentCardTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var opened = 0

    private fun lastUpdate() =
        GainBreakdown.of(PortfolioFixtureA.ledger(), PeriodChoice.LastUpdate, PortfolioFixtureA.today)

    private fun show(
        gain: GainResult,
        visible: Boolean = true,
    ) = composeRule.setContent {
        if (visible) {
            AmountsVisible { InvestmentCard(gain) { opened++ } }
        } else {
            AhaTheme { InvestmentCard(gain) { opened++ } }
        }
    }

    private fun text(value: String) = composeRule.onNodeWithText(value, useUnmergedTree = true)

    @Test
    fun theLastUpdateShowsTheGainTheChangeAndWhatTheOwnerPutIn() {
        show(lastUpdate())

        text("Phần đầu tư").assertIsDisplayed()
        text("Từ lần cập nhật 10/11 đến 10/12/2026").assertIsDisplayed()
        text("Đầu tư kiếm được").assertIsDisplayed()
        text("▲ +5.500.000 ₫").assertIsDisplayed()
        text("Thay đổi phần đầu tư").assertIsDisplayed()
        text("+18.500.000 ₫").assertIsDisplayed()
        text("Bạn bỏ thêm").assertIsDisplayed()
        text("+13.000.000 ₫").assertIsDisplayed()
    }

    @Test
    fun theWholeCardReadsAsOneSentence() {
        show(lastUpdate())

        composeRule
            .onNodeWithContentDescription(
                "Phần đầu tư, từ 10/11 đến 10/12/2026: đầu tư kiếm được +5.500.000 ₫, " +
                    "thay đổi +18.500.000 ₫, bạn bỏ thêm +13.000.000 ₫. 14,7% giá trị đang là số liệu cũ",
            ).assertIsDisplayed()
    }

    @Test
    fun aSingleUpdateSaysThereIsNoFigureYetAndHidesTheDates() {
        val ledger = PortfolioFixtureA.ledger()
        val single =
            PortfolioLedger(ledger.categories, ledger.assets, ledger.transactions, listOf(PortfolioFixtureA.q3))

        show(GainBreakdown.of(single, PeriodChoice.LastUpdate, PortfolioFixtureA.today))

        text("Phần đầu tư").assertIsDisplayed()
        text("Chưa tính được").assertIsDisplayed()
        text("Cần ít nhất 2 lần cập nhật nhanh. Sau lần cập nhật tới, bạn sẽ thấy phần đầu tư kiếm được bao nhiêu.")
            .assertIsDisplayed()
        text("Từ lần cập nhật").assertDoesNotExist()
        text("Đầu tư kiếm được").assertDoesNotExist()
    }

    @Test
    fun withoutAnyQuickUpdateItSaysTheSame() {
        show(GainResult.Unavailable(PeriodGap.NoUpdates, null, noDataStatus))

        text("Chưa tính được").assertIsDisplayed()
        text("Cần ít nhất 2 lần cập nhật nhanh. Sau lần cập nhật tới, bạn sẽ thấy phần đầu tư kiếm được bao nhiêu.")
            .assertIsDisplayed()
    }

    @Test
    fun hiddenAmountsKeepTheDatesAndShowNoNumber() {
        show(lastUpdate(), visible = false)

        composeRule.assertNoAmountShown()
        text("Từ lần cập nhật 10/11 đến 10/12/2026").assertIsDisplayed()
        text("Đầu tư kiếm được").assertIsDisplayed()
        composeRule
            .onNodeWithContentDescription("Phần đầu tư, từ 10/11 đến 10/12/2026. 14,7% giá trị đang là số liệu cũ")
            .assertIsDisplayed()
    }

    @Test
    fun theStaleShareOfTheEndShowsUnderTheFigures() {
        show(lastUpdate())

        text("14,7% giá trị đang là số liệu cũ").assertIsDisplayed()
    }

    @Test
    fun aGoldValuationOnTheLastDayTakesTheStaleLineAway() {
        val fresh =
            PortfolioFixtureA.valuations +
                PortfolioFixtureA.valuations
                    .first { it.assetId == "gold" }
                    .copy(id = "gold-last", valuationDate = PortfolioFixtureA.q3, value = BigDecimal("61000000"))

        show(
            GainBreakdown.of(
                PortfolioFixtureA.ledger(valuations = fresh),
                PeriodChoice.LastUpdate,
                PortfolioFixtureA.today,
            ),
        )

        text("Đầu tư kiếm được").assertIsDisplayed()
        composeRule.onNode(hasText("số liệu cũ", substring = true), useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun hiddenAmountsKeepTheStalePercent() {
        show(lastUpdate(), visible = false)

        text("14,7% giá trị đang là số liệu cũ").assertIsDisplayed()
    }

    @Test
    fun anUnavailableGainHasNoStaleLine() {
        show(GainResult.Unavailable(PeriodGap.NoUpdates, null, noDataStatus))

        composeRule.onNode(hasText("số liệu cũ", substring = true), useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun touchingTheCardOpensTheReport() {
        show(lastUpdate())

        composeRule.onNodeWithContentDescription("Phần đầu tư", substring = true).performClick()

        assertEquals(1, opened)
    }
}
