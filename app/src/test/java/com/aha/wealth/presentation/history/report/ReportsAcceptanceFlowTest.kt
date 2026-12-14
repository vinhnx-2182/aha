package com.aha.wealth.presentation.history.report

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.aha.wealth.MainActivity
import com.aha.wealth.domain.asset.AssetRepository
import com.aha.wealth.domain.platform.PlatformRepository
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
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import javax.inject.Inject

/** F-014's Success Criteria end to end on [ReportsFlowSample]. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class ReportsAcceptanceFlowTest {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Inject lateinit var assets: AssetRepository

    @Inject lateinit var platforms: PlatformRepository

    @Inject lateinit var transactions: TransactionRepository

    private val month = DateTimeFormatter.ofPattern("MM/yyyy")

    @Before
    fun addTheSample() {
        hiltRule.inject()
        runBlocking { ReportsFlowSample.add(platforms, assets, transactions) }
    }

    private fun waitFor(
        text: String,
        substring: Boolean = false,
    ) = composeRule.waitUntil(timeoutMillis = 5_000) {
        composeRule.onAllNodes(hasText(text, substring)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitGone(text: String) =
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(hasText(text)).fetchSemanticsNodes().isEmpty()
        }

    private fun tab(label: String) =
        composeRule.onNode(
            hasText(label) and isSelectable() and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab),
        )

    private fun pressBack() {
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
    }

    private fun openReports() {
        tab("Lịch sử").performClick()
        waitFor("Báo cáo")
        composeRule.onNodeWithText("Báo cáo").performClick()
        waitFor("Dòng tiền nạp và rút")
    }

    /** S-209 (F-106) sits below the gain card; scrolled to so the lazy list composes it. */
    private fun showHoldings() {
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Lãi / lỗ theo tài sản"))
        waitFor("Chưa thực hiện")
    }

    private fun openAsset(name: String) {
        tab("Tài sản").performClick()
        waitFor(name)
        composeRule.onNodeWithText(name).performClick()
        waitFor("Lịch sử định giá")
    }

    @Test
    fun theSixMonthsAndTheHoldingsShowTheSpecTotals() {
        openReports()

        waitFor("+59.013.500\u00A0₫")
        composeRule.onNodeWithText("−5.000.000\u00A0₫").assertExists()
        composeRule.onNodeWithText("+54.013.500\u00A0₫").assertExists()
        val since = YearMonth.now().minusMonths(2).format(month)
        composeRule.onNodeWithText("Có dữ liệu từ $since, khi bắt đầu ghi giao dịch").assertExists()

        showHoldings()
        composeRule.onNodeWithText("+5.000.000\u00A0₫ (+6,3%)").assertExists()
        composeRule.onNodeWithText("+5.000.000\u00A0₫ (+11,1%)").assertExists()
        composeRule.onNodeWithText("+10.000.000\u00A0₫").assertExists()
    }

    @Test
    fun aDepositRecordedNowShowsUnderThisMonth() {
        openAsset("Quỹ mở B")
        composeRule.onNode(hasText("Ghi giao dịch") and hasClickAction()).performScrollTo().performClick()
        waitFor("Nạp tiền")
        composeRule.onNodeWithText("Nạp tiền").performClick()
        composeRule.onNode(hasSetTextAction() and hasText("Số tiền")).performTextInput("10000000")
        composeRule.onNodeWithText("Xem trước tác động").performClick()
        waitFor("Ghi giao dịch · Bước 3/3")
        composeRule.onNodeWithText("Ghi giao dịch").performClick()
        waitFor("Đã ghi giao dịch")
        composeRule.onNodeWithText("Về chi tiết tài sản").performClick()
        waitFor("Lịch sử định giá")
        pressBack()

        openReports()
        waitFor("+69.013.500\u00A0₫")
        composeRule.onNodeWithText("Xem từng tháng").performScrollTo().performClick()
        val thisMonth = YearMonth.now().format(month)
        waitFor("$thisMonth · Nạp +10.000.000\u00A0₫ · Rút 0\u00A0₫ · Ròng +10.000.000\u00A0₫")
    }

    @Test
    fun cancelingTheFptBuyLeavesFiftyMillionDeposited() {
        tab("Lịch sử").performClick()
        waitFor("Mua · FPT")
        composeRule.onNodeWithText("Mua · FPT").performClick()
        waitFor("Phân loại")
        composeRule.onNodeWithText("Huỷ giao dịch").performClick()
        waitFor("Huỷ giao dịch này?")
        // The sheet is a dialog window too; the confirmation sits on top of it.
        composeRule.onAllNodes(hasText("Huỷ giao dịch") and hasClickAction()).onLast().performClick()
        waitFor("Đã huỷ giao dịch")

        composeRule.onNodeWithText("Báo cáo").performClick()
        waitFor("+50.000.000\u00A0₫")
        composeRule.onNodeWithText("+59.013.500\u00A0₫").assertDoesNotExist()
    }

    @Test
    fun stoppingFptTakesItOutOfTheHoldings() {
        openAsset("FPT")
        composeRule.onNodeWithContentDescription("Thêm lựa chọn").performClick()
        composeRule.onNodeWithText("Ngừng theo dõi").performClick()
        composeRule.onNode(hasText("Ngừng theo dõi") and hasClickAction()).performClick()
        waitFor("Đã ngừng theo dõi.", substring = true)
        pressBack()

        openReports()
        showHoldings()
        waitFor("1 / 1 tài sản trong danh mục có giá vốn.", substring = true)
        composeRule.onNodeWithText("Cổ phiếu").assertDoesNotExist()
        composeRule.onNodeWithText("(+6,3%)", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("+5.000.000\u00A0₫ (+11,1%)").assertExists()
    }

    @Test
    fun anAssetOpenedFromTheHoldingsReturnsToTheReports() {
        openReports()
        showHoldings()
        composeRule.onNodeWithText("Quỹ mở").performClick()
        waitFor("Quỹ mở B")
        composeRule.onNodeWithText("Quỹ mở B").performClick()
        waitFor("Lịch sử định giá")

        pressBack()
        waitGone("Lịch sử định giá")
        waitFor("Dòng tiền nạp và rút")
        composeRule.onNodeWithText("Báo cáo").assertIsSelected()
    }
}
