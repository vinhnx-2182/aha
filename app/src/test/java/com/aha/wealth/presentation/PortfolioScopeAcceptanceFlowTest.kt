package com.aha.wealth.presentation

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.aha.wealth.MainActivity
import com.aha.wealth.domain.asset.AssetRepository
import com.aha.wealth.domain.platform.PlatformRepository
import com.aha.wealth.domain.portfolio.PortfolioSampleA
import com.aha.wealth.domain.quickupdate.QuickUpdateRepository
import com.aha.wealth.domain.transaction.TransactionRepository
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import javax.inject.Inject

/**
 * F-101 end to end on sample data A moved to the real clock: the cash-flow report counts new and stopped assets, and
 * turning real estate in and out of the portfolio recalculates the past (S-207).
 */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class PortfolioScopeAcceptanceFlowTest {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Inject lateinit var platforms: PlatformRepository

    @Inject lateinit var assets: AssetRepository

    @Inject lateinit var transactions: TransactionRepository

    @Inject lateinit var quickUpdates: QuickUpdateRepository

    private val tabRole = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
    private val month = DateTimeFormatter.ofPattern("MM/yyyy")

    /** Sample A's "10/12" is the 10th of this month, or of last month before the 10th, so no flow is in the future. */
    private val sample =
        PortfolioSampleA(
            LocalDate.now().let {
                if (it.dayOfMonth >=
                    10
                ) {
                    it.withDayOfMonth(10)
                } else {
                    it.minusMonths(1).withDayOfMonth(10)
                }
            },
        )
    private val october = YearMonth.from(sample.q1).format(month)
    private val november = YearMonth.from(sample.q2).format(month)
    private val december = YearMonth.from(sample.q3).format(month)

    @Before
    fun addSampleA() {
        hiltRule.inject()
        runBlocking { sample.load(platforms, assets, transactions, quickUpdates) }
    }

    private fun waitFor(
        text: String,
        substring: Boolean = false,
    ) = composeRule.waitUntil(timeoutMillis = 5_000) {
        composeRule.onAllNodes(hasText(text, substring), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }

    private fun tab(label: String) = composeRule.onNode(hasText(label) and isSelectable() and tabRole)

    private fun pressBack() {
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
    }

    /** The month list of H-S2, newest first; opened once and read again after each change. */
    private fun openMonths() {
        tab("Lịch sử").performClick()
        waitFor("Báo cáo")
        composeRule.onNodeWithText("Báo cáo").performClick()
        // The cash flow card comes after the period, the gain and the cost cards, so it is off screen: scroll to it
        // once the list has loaded, wherever an earlier visit left it.
        composeRule.waitUntil(timeoutMillis = 5_000) {
            runCatching {
                composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Dòng tiền nạp và rút"))
            }.isSuccess
        }
        waitFor("Dòng tiền nạp và rút")
        if (composeRule.onAllNodesWithText("Ẩn từng tháng").fetchSemanticsNodes().isEmpty()) {
            composeRule.onNodeWithText("Xem từng tháng").performScrollTo().performClick()
        }
        waitFor("$december · ", substring = true)
    }

    private fun openRealEstateInTheGroupList() {
        tab("Tổng quan").performClick()
        composeRule.onNodeWithContentDescription("Cài đặt").performClick()
        waitFor("Cấu trúc dữ liệu")
        composeRule.onNode(hasText("Nhóm tài sản") and hasClickAction()).performScrollTo().performClick()
        waitFor("Nhóm có sẵn")
        composeRule.onNodeWithText("Bất động sản", useUnmergedTree = true).performClick()
        waitFor("Sửa nhóm")
    }

    private fun flipTheSwitchAndConfirm(confirm: String) {
        composeRule.onNode(hasText("Tính vào phần đầu tư") and isToggleable()).performClick()
        composeRule.onNodeWithText("Lưu").performClick()
        waitFor("Tính lại số liệu đầu tư?")
        composeRule.onNode(hasText(confirm) and hasClickAction()).performClick()
        waitFor("Nhóm có sẵn")
        pressBack()
        waitFor("Cấu trúc dữ liệu")
        pressBack()
    }

    @Test
    fun theSixMonthsCountNewAndStoppedAssetsAndLeaveTheApartmentOut() {
        openMonths()

        composeRule.onNodeWithText("$october · Không có nạp / rút").assertExists()
        composeRule
            .onNodeWithText(
                "$november · Nạp +5.000.000\u00A0₫ · Rút 0\u00A0₫ · Ròng +5.000.000\u00A0₫",
            ).assertExists()
        composeRule
            .onNodeWithText(
                "$december · Nạp +58.000.000\u00A0₫ · Rút −50.000.000\u00A0₫ · Ròng +8.000.000\u00A0₫",
            ).assertExists()
        composeRule
            .onNodeWithText(
                "Chỉ tính tài sản trong danh mục. Tài sản mới thêm tính là nạp, tài sản ngừng theo dõi tính là rút.",
            ).assertExists()
    }

    @Test
    fun turningRealEstateOnBringsItsDepositIntoThePastAndTurningItOffTakesItAway() {
        openRealEstateInTheGroupList()
        composeRule.onNode(hasText("Tính vào phần đầu tư") and isToggleable()).performClick()
        composeRule.onNodeWithText("Lưu").performClick()
        waitFor("Tính lại số liệu đầu tư?")
        composeRule
            .onNodeWithText("Nhóm \"Bất động sản\" có 1 tài sản đang theo dõi (2.500.000.000\u00A0₫).")
            .assertExists()
        composeRule.onNode(hasText("Bật và tính lại") and hasClickAction()).performClick()
        waitFor("Nhóm có sẵn")
        pressBack()
        waitFor("Cấu trúc dữ liệu")
        pressBack()

        openMonths()
        waitFor("$october · Nạp +100.000.000\u00A0₫ · Rút 0\u00A0₫ · Ròng +100.000.000\u00A0₫")

        openRealEstateInTheGroupList()
        flipTheSwitchAndConfirm("Tắt và tính lại")

        openMonths()
        waitFor("$october · Không có nạp / rút")
    }
}
