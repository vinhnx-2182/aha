package com.aha.wealth.presentation.history

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.presentation.history.report.ReportsActions
import com.aha.wealth.presentation.history.report.ReportsSection
import com.aha.wealth.presentation.history.report.ReportsUiState
import com.aha.wealth.testing.AmountsVisible
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class HistoryTabTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val chosen = mutableListOf<HistorySection>()

    private fun show(section: HistorySection) =
        composeRule.setContent {
            AmountsVisible {
                HistoryTab(
                    section = section,
                    onSectionChange = { chosen += it },
                    transactions = { Text("Danh sách giao dịch") },
                    reports = { ReportsSection(ReportsUiState(), ReportsActions()) },
                )
            }
        }

    @Test
    fun theTransactionsSectionShowsUnderTheTitleAndTheSwitch() {
        show(HistorySection.TRANSACTIONS)

        composeRule.onNodeWithText("Lịch sử").assertIsDisplayed()
        composeRule.onNodeWithText("Giao dịch").assertIsSelected()
        composeRule.onNodeWithText("Báo cáo").assertIsNotSelected()
        composeRule.onNodeWithText("Danh sách giao dịch").assertIsDisplayed()
    }

    @Test
    fun theOptionsSitInAPillTrackWithAGapBetweenThem() {
        show(HistorySection.TRANSACTIONS)

        // As on the dashboard: separate options on a track, not segments sharing one outline.
        val first = composeRule.onNodeWithText("Giao dịch").getBoundsInRoot()
        val second = composeRule.onNodeWithText("Báo cáo").getBoundsInRoot()
        assertEquals(AhaSpace.xs, second.left - first.right)
    }

    @Test
    fun tappingReportsAsksForThatSection() {
        show(HistorySection.TRANSACTIONS)

        composeRule.onNodeWithText("Báo cáo").performClick()

        assertEquals(listOf(HistorySection.REPORTS), chosen)
    }

    @Test
    fun theReportsSectionOpensWithoutTheOldManagementNotice() {
        show(HistorySection.REPORTS)

        composeRule.onNodeWithText("Báo cáo").assertIsSelected()
        composeRule.onNodeWithText("không phải báo cáo hiệu suất đầu tư", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Danh sách giao dịch").assertDoesNotExist()
    }
}
