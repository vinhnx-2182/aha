package com.aha.wealth.presentation.history.report

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.aha.wealth.domain.analytics.GainBreakdown
import com.aha.wealth.domain.analytics.PeriodChoice
import com.aha.wealth.domain.portfolio.PortfolioFixtureA
import com.aha.wealth.testing.AmountsVisible
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** S-202's order of blocks (spec): the period first, then what the period earned, then how far to trust the data. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ReportsSectionTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun show(state: ReportsUiState) =
        composeRule.setContent { AmountsVisible { ReportsSection(state, ReportsActions()) } }

    private fun top(text: String) = composeRule.onNodeWithText(text).getBoundsInRoot().top

    @Test
    fun thePeriodComesFirstThenTheGainThenTheDataStatus() {
        val gain = GainBreakdown.of(PortfolioFixtureA.ledger(), PeriodChoice.LastUpdate, PortfolioFixtureA.today)

        show(ReportsUiState(gain = gain))

        val period = top("Kỳ")
        val trust = top("Độ tin cậy của số liệu")
        val earned = top("Đầu tư kiếm được")
        assertTrue("$period < $earned", period < earned)
        assertTrue("$earned < $trust", earned < trust)
        composeRule.onNodeWithText("Đây là số liệu quản lý", substring = true).assertDoesNotExist()
    }

    @Test
    fun beforeTheGainIsWorkedOutThePeriodIsThereAndTheCardIsNot() {
        show(ReportsUiState(gain = null))

        composeRule.onNodeWithText("Kỳ").assertIsDisplayed()
        composeRule.onNodeWithText("Đầu tư kiếm được").assertDoesNotExist()
    }
}
