package com.aha.wealth.presentation.history.report

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.aha.wealth.core.designsystem.AhaTheme
import com.aha.wealth.domain.analytics.GainBreakdown
import com.aha.wealth.domain.analytics.GainResult
import com.aha.wealth.domain.analytics.PeriodChoice
import com.aha.wealth.domain.analytics.PeriodGap
import com.aha.wealth.domain.analytics.noDataStatus
import com.aha.wealth.domain.portfolio.PortfolioFixtureA
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** S-202's "Kỳ" block on sample data A. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class PeriodSelectorTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val ledger = PortfolioFixtureA.ledger()
    private val picked = mutableListOf<PeriodChoice>()
    private var customOpened = 0

    private fun show(
        choice: PeriodChoice,
        gain: GainResult? = GainBreakdown.of(ledger, choice, PortfolioFixtureA.today),
    ) = composeRule.setContent {
        AhaTheme { PeriodSelector(choice, gain, { picked += it }, { customOpened++ }) }
    }

    @Test
    fun theLastUpdateIsChosenAndTheLineNamesBothDays() {
        show(PeriodChoice.LastUpdate)

        composeRule.onNodeWithText("Kỳ").assertIsDisplayed()
        composeRule.onNodeWithText("Lần trước").assertIsSelected()
        composeRule.onNodeWithText("Toàn bộ").assertIsNotSelected()
        composeRule.onNodeWithText("Tuỳ chọn").assertIsNotSelected()
        composeRule
            .onNodeWithText("Từ lần cập nhật 10/11/2026 đến 10/12/2026 · 2 lần cập nhật")
            .assertIsDisplayed()
    }

    @Test
    fun aPeriodLongerThanTheDataSaysWhereTheDataStarts() {
        show(PeriodChoice.Months(12))

        composeRule.onNodeWithText("1 năm").assertIsSelected()
        composeRule.onNodeWithText("Lần trước").assertIsNotSelected()
        composeRule
            .onNodeWithText("Từ lần cập nhật 10/10/2026 đến 10/12/2026 · 3 lần cập nhật")
            .assertIsDisplayed()
        composeRule
            .onNodeWithText("Dữ liệu chỉ có từ 10/10/2026 (lần cập nhật nhanh đầu tiên).")
            .assertIsDisplayed()
    }

    @Test
    fun allIsNotCutBecauseItStartsWhereTheDataStarts() {
        show(PeriodChoice.All)

        composeRule.onNodeWithText("Toàn bộ").assertIsSelected()
        composeRule
            .onNodeWithText("Từ lần cập nhật 10/10/2026 đến 10/12/2026 · 3 lần cập nhật")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Dữ liệu chỉ có từ", substring = true).assertDoesNotExist()
    }

    @Test
    fun aCustomPeriodSelectsTheCustomButtonAndNoChip() {
        show(PeriodChoice.Custom(LocalDate.of(2026, 10, 20), LocalDate.of(2026, 12, 5)))

        composeRule.onNodeWithText("Tuỳ chọn").assertIsSelected()
        listOf("Lần trước", "3 tháng", "6 tháng", "Từ đầu năm", "1 năm", "Toàn bộ").forEach {
            composeRule.onNodeWithText(it).assertIsNotSelected()
        }
    }

    @Test
    fun aSingleUpdateStillNamesItsDayOnBothEnds() {
        val day = PortfolioFixtureA.q3

        show(PeriodChoice.LastUpdate, GainResult.Unavailable(PeriodGap.SingleUpdate(day), null, noDataStatus))

        composeRule
            .onNodeWithText("Từ lần cập nhật 10/12/2026 đến 10/12/2026 · 1 lần cập nhật")
            .assertIsDisplayed()
    }

    @Test
    fun withoutAnyUpdateOrBeforeTheResultNoLineIsShown() {
        show(PeriodChoice.LastUpdate, GainResult.Unavailable(PeriodGap.NoUpdates, null, noDataStatus))

        composeRule.onNodeWithText("Từ lần cập nhật", substring = true).assertDoesNotExist()
    }

    @Test
    fun tappingAChipPicksItsPeriod() {
        show(PeriodChoice.LastUpdate)

        listOf("3 tháng", "6 tháng", "Từ đầu năm", "1 năm", "Toàn bộ").forEach {
            composeRule.onNodeWithText(it).performClick()
        }

        assertEquals(
            listOf(
                PeriodChoice.Months(3),
                PeriodChoice.Months(6),
                PeriodChoice.YearToDate,
                PeriodChoice.Months(12),
                PeriodChoice.All,
            ),
            picked,
        )
    }

    @Test
    fun theCustomButtonOpensThePicker() {
        show(PeriodChoice.LastUpdate)

        composeRule.onNodeWithText("Tuỳ chọn").performClick()

        assertEquals(1, customOpened)
        assertEquals(emptyList<PeriodChoice>(), picked)
    }
}
