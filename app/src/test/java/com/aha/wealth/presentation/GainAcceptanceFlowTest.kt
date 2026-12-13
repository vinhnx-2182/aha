package com.aha.wealth.presentation

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
import java.time.format.DateTimeFormatter
import javax.inject.Inject

/**
 * F-102 end to end on sample data A moved to the real clock: S-201's card opens S-202 on "Lần trước", whose figures
 * can be traced in S-203. Dates are the sample's own, so only the day of the month is fixed (the 10th).
 */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class GainAcceptanceFlowTest {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Inject lateinit var platforms: PlatformRepository

    @Inject lateinit var assets: AssetRepository

    @Inject lateinit var transactions: TransactionRepository

    @Inject lateinit var quickUpdates: QuickUpdateRepository

    private val tabRole = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
    private val day = DateTimeFormatter.ofPattern("dd/MM/yyyy")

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
    private val lastUpdateRange =
        "Từ lần cập nhật ${sample.q2.format(day)} đến ${sample.q3.format(day)} · 2 lần cập nhật"

    @Before
    fun addSampleA() {
        hiltRule.inject()
        runBlocking { sample.load(platforms, assets, transactions, quickUpdates) }
    }

    private fun waitForCard() =
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule
                .onAllNodes(hasContentDescription("Phần đầu tư", substring = true))
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

    private fun waitFor(text: String) =
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(hasText(text), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }

    private fun tab(label: String) = composeRule.onNode(hasText(label) and isSelectable() and tabRole)

    private fun openReportFromTheCard() {
        waitForCard()
        composeRule.onNodeWithContentDescription("Phần đầu tư", substring = true).performClick()
        waitFor("Kỳ")
    }

    @Test
    fun touchingTheInvestmentCardOpensTheReportOnTheLastUpdate() {
        openReportFromTheCard()

        composeRule.onNodeWithText("Báo cáo").assertIsSelected()
        composeRule.onNodeWithText("Lần trước").assertIsSelected()
        waitFor(lastUpdateRange)
        waitFor("= Kiếm được")
        waitFor("+5.500.000 ₫")
    }

    @Test
    fun openingTheReportFromTheCardAgainStartsOnTheLastUpdateAgain() {
        openReportFromTheCard()
        composeRule.onNodeWithText("Toàn bộ").performClick()
        waitFor("Từ lần cập nhật ${sample.q1.format(day)} đến ${sample.q3.format(day)} · 3 lần cập nhật")

        tab("Tổng quan").performClick()
        waitForCard()
        composeRule.onNodeWithContentDescription("Phần đầu tư", substring = true).performClick()

        waitFor(lastUpdateRange)
        composeRule.onNodeWithText("Lần trước").assertIsSelected()
    }

    @Test
    fun theCalculationOfTheReportOpensOnItsOwnScreenAndBackReturnsToTheReport() {
        openReportFromTheCard()
        waitFor("= Kiếm được")

        composeRule.onNodeWithText("Xem cách tính").performClick()

        waitFor("Kiếm được = cuối kỳ − đầu kỳ − bỏ thêm")
        waitFor("407.500.000 − 389.000.000 − 13.000.000 = +5.500.000\u00A0₫")
        waitFor("Kỳ từ lần cập nhật ${sample.q2.format(day)} đến ${sample.q3.format(day)}")
        composeRule.onNodeWithText("Tổng quan").assertDoesNotExist()

        composeRule.onNodeWithContentDescription("Quay lại").performClick()

        waitFor(lastUpdateRange)
        composeRule.onNodeWithText("Lần trước").assertIsSelected()
    }

    @Test
    fun cancelingTheNovemberDepositFromTheCalculationMovesEveryScreen() {
        openReportFromTheCard()
        waitFor("= Kiếm được")
        composeRule.onNodeWithText("Xem cách tính").performClick()
        waitFor("Kiếm được = cuối kỳ − đầu kỳ − bỏ thêm")

        waitFor("Quỹ mở C · Nạp")
        composeRule.onNodeWithText("Quỹ mở C · Nạp").performScrollTo().performClick()
        waitFor("Huỷ giao dịch")
        composeRule.onNodeWithText("Huỷ giao dịch").performClick()
        waitFor("Huỷ giao dịch này?")
        composeRule.onAllNodes(hasText("Huỷ giao dịch") and hasClickAction()).onLast().performClick()

        waitFor("407.500.000 − 389.000.000 − 8.000.000 = +10.500.000\u00A0₫")
        composeRule.onNodeWithContentDescription("Quay lại").performClick()
        waitFor("▲ +10.500.000\u00A0₫")
        tab("Tổng quan").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule
                .onAllNodes(hasContentDescription("bạn bỏ thêm +8.000.000", substring = true))
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule
            .onNodeWithContentDescription("đầu tư kiếm được +10.500.000", substring = true)
            .assertExists()
    }
}
