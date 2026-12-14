package com.aha.wealth.presentation

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import com.aha.wealth.MainActivity
import com.aha.wealth.domain.asset.AssetRepository
import com.aha.wealth.domain.platform.PlatformRepository
import com.aha.wealth.domain.portfolio.PortfolioSampleA
import com.aha.wealth.domain.quickupdate.QuickUpdateRepository
import com.aha.wealth.domain.transaction.TransactionRepository
import com.aha.wealth.domain.transaction.TransactionType
import com.aha.wealth.domain.transaction.testTransaction
import com.aha.wealth.presentation.asset.AssetFormat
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
import javax.inject.Inject

/**
 * F-106 end to end on sample data A moved to the real clock: S-209 opens S7 with its "Lãi / lỗ" part, a cost basis
 * added from S-208 through S6 shows the figures, and a transfer brings HP6's notice until it is canceled.
 */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class HoldingsAcceptanceFlowTest {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Inject lateinit var platforms: PlatformRepository

    @Inject lateinit var assets: AssetRepository

    @Inject lateinit var transactions: TransactionRepository

    @Inject lateinit var quickUpdates: QuickUpdateRepository

    private val tabRole = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    /** Sample A's "10/12" is the 10th of this month, or of last month before the 10th, so nothing is in the future. */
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

    private fun waitUntilGone(
        text: String,
        substring: Boolean = false,
    ) = composeRule.waitUntil(timeoutMillis = 5_000) {
        composeRule.onAllNodes(hasText(text, substring), useUnmergedTree = true).fetchSemanticsNodes().isEmpty()
    }

    private fun tab(label: String) = composeRule.onNode(hasText(label) and isSelectable() and tabRole)

    private fun openAsset(name: String) {
        tab("Tài sản").performClick()
        waitFor(name)
        composeRule.onNodeWithText(name).performClick()
        waitFor("Lịch sử định giá")
    }

    @Test
    fun aStockOpenedFromTheHoldingsCardShowsItsProfitOrLoss() {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule
                .onAllNodes(hasContentDescription("Phần đầu tư", substring = true))
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithContentDescription("Phần đầu tư", substring = true).performClick()
        waitFor("Độ tin cậy của số liệu")
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Lãi / lỗ theo tài sản"))
        waitFor("+1.500.000\u00A0₫ (+11,8%)")

        composeRule.onNodeWithText("Cổ phiếu").performClick()
        waitFor("Cổ phiếu ABC")
        composeRule.onNodeWithText("Cổ phiếu ABC").performClick()

        waitFor("Lịch sử định giá")
        composeRule.onNodeWithText("Chưa thực hiện (đang giữ)").performScrollTo()
        waitFor("▲ +1.500.000\u00A0₫")
        waitFor("85.000\u00A0₫ / cổ phiếu")
    }

    @Test
    fun aCostAddedFromTheDetailShowsTheFigures() {
        openAsset("Vàng miếng")
        composeRule.onNodeWithText("Thêm giá vốn").performScrollTo().performClick()
        waitFor("Sửa tài sản")
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule
                .onAllNodes(hasSetTextAction() and hasText("Giá vốn (tổng số tiền đã bỏ ra)"))
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

        composeRule
            .onNode(hasSetTextAction() and hasText("Giá vốn (tổng số tiền đã bỏ ra)"))
            .performScrollTo()
            .performTextReplacement("50000000")
        composeRule.onNodeWithText("Lưu").performClick()

        // 0,5 lượng worth 60.000.000 ₫ against a cost of 50.000.000 ₫.
        waitFor("▲ +10.000.000\u00A0₫")
        waitFor("(+20,0%)")
        waitFor("100.000.000\u00A0₫ / lượng")
        composeRule.onNodeWithText("Thêm giá vốn").assertDoesNotExist()
    }

    @Test
    fun aTransferBringsTheNoticeUntilItIsCanceled() {
        val notice = "Có chuyển nội bộ ngày ${AssetFormat.date(sample.q3)}."
        runBlocking {
            transactions.record(
                testTransaction(
                    TransactionType.TRANSFER,
                    "10000000",
                    id = "tr-d",
                    assetId = "waiting",
                    counterAssetId = "sav-d",
                    date = sample.q3,
                ),
                null,
            )
        }
        openAsset("Sổ tiết kiệm D")
        waitFor(notice, substring = true)
        composeRule.onNodeWithText("Sửa giá vốn").assertExists()

        composeRule
            .onNode(
                hasText("Chuyển nội bộ", substring = true) and hasClickAction(),
            ).performScrollTo()
            .performClick()
        waitFor("Huỷ giao dịch")
        composeRule.onNodeWithText("Huỷ giao dịch").performClick()
        waitFor("Huỷ giao dịch này?")
        composeRule.onAllNodes(hasText("Huỷ giao dịch") and hasClickAction()).onLast().performClick()

        waitUntilGone(notice, substring = true)
        composeRule.onNodeWithText("Sửa giá vốn").assertDoesNotExist()
    }
}
