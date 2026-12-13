package com.aha.wealth.presentation.dashboard

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.aha.wealth.core.designsystem.AhaSize
import com.aha.wealth.domain.analytics.GainBreakdown
import com.aha.wealth.domain.analytics.PeriodChoice
import com.aha.wealth.domain.asset.AssetGroup
import com.aha.wealth.domain.asset.AssetListItem
import com.aha.wealth.domain.asset.defaultCategory
import com.aha.wealth.domain.dashboard.Dashboard
import com.aha.wealth.domain.dashboard.DashboardSample
import com.aha.wealth.domain.dashboard.TotalChange
import com.aha.wealth.domain.goal.GoalShare
import com.aha.wealth.domain.goal.GoalShares
import com.aha.wealth.domain.goal.allocation.Progress
import com.aha.wealth.domain.goal.storedGoal
import com.aha.wealth.domain.history.HistoryPeriod
import com.aha.wealth.domain.history.WealthHistorySample
import com.aha.wealth.domain.portfolio.PortfolioFixtureA
import com.aha.wealth.domain.stale.StaleSummary
import com.aha.wealth.testing.AmountsVisible
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class DashboardScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var addClicks = 0
    private val day5 = DashboardSample.day(5)

    private val dashboard =
        Dashboard(
            total = BigDecimal("315000000"),
            lastValuationDate = DashboardSample.day(5),
            byCategory =
                listOf(
                    AssetGroup(
                        defaultCategory("deposit"),
                        listOf(
                            AssetListItem(DashboardSample.saving, DashboardSample.valuations.first(), "Vietcombank"),
                        ),
                        BigDecimal("200000000"),
                        BigDecimal("63.5"),
                    ),
                ),
            byPlatform = emptyList(),
            hasStoppedOnly = false,
        )

    private val openedCategories = mutableListOf<String>()
    private val pickedTabs = mutableListOf<AllocationTab>()
    private val openedGoals = mutableListOf<String>()
    private val openedPlatforms = mutableListOf<String>()
    private var totalClicks = 0
    private var quickUpdateClicks = 0
    private var settingsClicks = 0
    private var recordClicks = 0
    private var investmentClicks = 0
    private val pickedPeriods = mutableListOf<HistoryPeriod>()

    private fun show(state: DashboardUiState) {
        composeRule.setContent {
            AmountsVisible {
                DashboardScreen(
                    state = state,
                    onAddAsset = { addClicks++ },
                    onOpenCategory = { openedCategories += it },
                    onSelectTab = { pickedTabs += it },
                    onOpenPlatform = { openedPlatforms += it },
                    onOpenAssets = { totalClicks++ },
                    onOpenQuickUpdate = { quickUpdateClicks++ },
                    onOpenSettings = { settingsClicks++ },
                    onSelectPeriod = { pickedPeriods += it },
                    onOpenGoal = { openedGoals += it },
                    onRecordTransaction = { recordClicks++ },
                    onOpenInvestment = { investmentClicks++ },
                )
            }
        }
    }

    @Test
    fun theTotalCardShowsTheTotalAndItsLatestDateUnderTheWordmark() {
        show(DashboardUiState.Content(dashboard))

        composeRule.onNodeWithText("aha.").assertIsDisplayed()
        composeRule.onNodeWithText("Tổng tài sản").assertIsDisplayed()
        composeRule.onNodeWithText("315.000.000\u00A0₫").assertIsDisplayed()
        composeRule.onNodeWithText("Cập nhật 05/12/2026").assertIsDisplayed()
        composeRule.onNodeWithText("Tài sản ròng").assertDoesNotExist()
        composeRule.onNodeWithText("Tổng nợ").assertDoesNotExist()
    }

    @Test
    fun theWholeTotalCardOpensTheAssets() {
        show(
            DashboardUiState.Content(
                dashboard.copy(change = TotalChange(BigDecimal("5000000"), BigDecimal("1.6"), day5)),
            ),
        )

        composeRule.onNode(hasClickAction() and hasText("Tổng tài sản")).assertHasClickAction().performClick()

        assertEquals(1, totalClicks)
    }

    @Test
    fun aRiseSinceTheQuickUpdateShowsItsAmountPercentAndDay() {
        show(
            DashboardUiState.Content(
                dashboard.copy(change = TotalChange(BigDecimal("5000000"), BigDecimal("1.6"), day5)),
            ),
        )

        composeRule
            .onNodeWithText("▲ +5.000.000\u00A0₫ (+1,6%) so với trước lần cập nhật nhanh 05/12/2026")
            .assertIsDisplayed()
        composeRule.onNodeWithText("trong 30 ngày", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("lãi", substring = true).assertDoesNotExist()
    }

    @Test
    fun aFallShowsItsMinusSignAndAZeroTotalThenHasNoPercent() {
        show(
            DashboardUiState.Content(
                dashboard.copy(change = TotalChange(BigDecimal("-80000000"), BigDecimal("-25.8"), day5)),
            ),
        )
        composeRule
            .onNodeWithText("▼ −80.000.000\u00A0₫ (−25,8%) so với trước lần cập nhật nhanh 05/12/2026")
            .assertIsDisplayed()
    }

    @Test
    fun aRiseFromZeroHasNoPercent() {
        show(DashboardUiState.Content(dashboard.copy(change = TotalChange(BigDecimal("100"), null, day5))))

        composeRule.onNodeWithText("▲ +100\u00A0₫ so với trước lần cập nhật nhanh 05/12/2026").assertIsDisplayed()
    }

    @Test
    fun nothingMovedSaysSo() {
        show(DashboardUiState.Content(dashboard.copy(change = TotalChange(BigDecimal.ZERO, BigDecimal("0.0"), day5))))

        composeRule.onNodeWithText("Không đổi so với trước lần cập nhật nhanh 05/12/2026").assertIsDisplayed()
    }

    @Test
    fun noQuickUpdateYetHasNoChangeLine() {
        show(DashboardUiState.Content(dashboard))

        composeRule.onNodeWithText("so với trước lần cập nhật nhanh", substring = true).assertDoesNotExist()
    }

    @Test
    fun theGroupTabListsEachGroupLargestFirstWithItsCountAmountAndShare() {
        show(DashboardUiState.Content(DashboardSample.dashboard()))

        composeRule.onNodeWithText("Phân bổ tài sản").performScrollTo().assertIsDisplayed()
        composeRule.onNode(hasText("Nhóm") and isSelectable()).assertIsSelected()
        composeRule.onNode(hasText("Nền tảng") and isSelectable()).assertIsNotSelected()
        assertEquals(3, composeRule.onAllNodes(isSelectable()).fetchSemanticsNodes().size)
        val rows =
            composeRule
                .onAllNodes(hasClickAction() and hasText("tài sản", substring = true) and !hasText("Tổng tài sản"))
                .fetchSemanticsNodes()
                .map { node -> node.config[SemanticsProperties.Text].joinToString(" | ") }
        assertEquals(
            listOf(
                "Tiền gửi | 1 tài sản | 200.000.000\u00A0₫ | 63,5%",
                "Cổ phiếu | 1 tài sản | 85.000.000\u00A0₫ | 27,0%",
                "Vàng | 1 tài sản | 15.000.000\u00A0₫ | 4,8%",
                "ETF | 1 tài sản | 15.000.000\u00A0₫ | 4,8%",
            ),
            rows,
        )
    }

    @Test
    fun theBarIsDecorationOnlyAndARowOpensItsGroup() {
        show(DashboardUiState.Content(DashboardSample.dashboard()))

        composeRule.onNodeWithTag("allocation_bar").assertExists()
        assertEquals(
            0,
            composeRule
                .onNodeWithTag("allocation_bar")
                .fetchSemanticsNode()
                .children.size,
        )
        composeRule.onNode(hasClickAction() and hasText("Vàng")).performScrollTo().performClick()
        composeRule.onNode(hasText("Nền tảng") and isSelectable()).performClick()

        assertEquals(listOf("gold"), openedCategories)
        assertEquals(listOf(AllocationTab.PLATFORM), pickedTabs)
    }

    @Test
    fun theGoalTabListsTheGoalsAndOpensOne() {
        val shares =
            GoalShares(
                listOf(
                    GoalShare(
                        storedGoal(),
                        Progress(BigDecimal("170000000"), 85, BigDecimal("30000000")),
                        BigDecimal("54.0"),
                    ),
                ),
                BigDecimal("145000000"),
                BigDecimal("46.0"),
            )
        show(DashboardUiState.Content(DashboardSample.dashboard(), AllocationTab.GOAL, goalShares = shares))

        composeRule.onNode(hasText("Mục tiêu") and isSelectable()).assertIsSelected()
        composeRule.onNodeWithTag("allocation_bar").assertDoesNotExist()
        composeRule.onNodeWithText("Quỹ khẩn cấp").performScrollTo().performClick()
        composeRule.onNode(hasText("Nền tảng") and isSelectable()).performClick()

        assertEquals(listOf("emergency"), openedGoals)
        assertEquals(listOf(AllocationTab.PLATFORM), pickedTabs)
    }

    @Test
    fun thePlatformTabListsEachPlatformWithItsGroupsAndNoBar() {
        show(DashboardUiState.Content(DashboardSample.dashboard(), AllocationTab.PLATFORM))

        composeRule.onNode(hasText("Nền tảng") and isSelectable()).assertIsSelected()
        composeRule.onNodeWithTag("allocation_bar").assertDoesNotExist()
        val rows =
            composeRule
                .onAllNodes(hasClickAction() and hasText("tài sản", substring = true) and !hasText("Tổng tài sản"))
                .fetchSemanticsNodes()
                .map { node -> node.config[SemanticsProperties.Text].joinToString(" | ") }
        assertEquals(
            listOf(
                "Vietcombank | 1 tài sản · Tiền gửi | 200.000.000\u00A0₫ | 63,5%",
                "TCBS | 2 tài sản · Cổ phiếu, ETF | 100.000.000\u00A0₫ | 31,7%",
                "Két nhà | 1 tài sản · Vàng | 15.000.000\u00A0₫ | 4,8%",
            ),
            rows,
        )
        composeRule.onNode(hasClickAction() and hasText("TCBS")).performScrollTo().performClick()
        assertEquals(listOf("tcbs"), openedPlatforms)
    }

    @Test
    fun staleAssetsShowTheirCountAndShareUnderTheTotalCardAndOpenTheQuickUpdate() {
        show(
            DashboardUiState.Content(
                dashboard.copy(stale = StaleSummary(1, BigDecimal("60000000"), BigDecimal("14.3"))),
            ),
        )

        val label = "1 tài sản số liệu cũ, 14,3 phần trăm tổng tài sản. Mở cập nhật nhanh"
        composeRule.onNodeWithText("1 tài sản số liệu cũ · 14,3% tổng tài sản").assertIsDisplayed()
        val banner = composeRule.onNodeWithContentDescription(label).assertHasClickAction()
        val bannerBounds = banner.fetchSemanticsNode().boundsInRoot
        val totalBounds =
            composeRule
                .onNode(hasClickAction() and hasText("Tổng tài sản"))
                .fetchSemanticsNode()
                .boundsInRoot
        assertTrue(bannerBounds.top >= totalBounds.bottom)
        assertTrue(bannerBounds.height >= with(composeRule.density) { AhaSize.touchTarget.toPx() })

        banner.performClick()

        assertEquals(1, quickUpdateClicks)
    }

    @Test
    fun noStaleAssetHasNoStaleBanner() {
        show(DashboardUiState.Content(dashboard))

        composeRule.onNodeWithText("số liệu cũ", substring = true).assertDoesNotExist()
    }

    @Test
    fun theGearOpensTheSettings() {
        show(DashboardUiState.Content(dashboard))

        composeRule.onNodeWithContentDescription("Cài đặt").assertHasClickAction().performClick()

        assertEquals(1, settingsClicks)
    }

    @Test
    fun theGearIsThereWithNoAssetToo() {
        show(DashboardUiState.Empty(stoppedOnly = false))

        composeRule.onNodeWithContentDescription("Cài đặt").assertIsDisplayed()
    }

    @Test
    fun theAddButtonOpensTheAddNewSheetWithBothChoices() {
        show(DashboardUiState.Content(dashboard))

        composeRule.onNodeWithContentDescription("Thêm mới").performClick()
        composeRule.onNodeWithText("Sổ tiết kiệm, vàng, cổ phiếu…").assertIsDisplayed()
        composeRule.onNodeWithText("Mua, bán, nạp, rút cho tài sản đã có").assertIsDisplayed()
        composeRule.onNodeWithText("Thêm tài sản").performClick()
        composeRule.onNodeWithContentDescription("Thêm mới").performClick()
        composeRule.onNodeWithText("Ghi giao dịch").performClick()

        assertEquals(1 to 1, addClicks to recordClicks)
    }

    @Test
    fun noAssetAsksForTheFirstOneWithoutTheFloatingButton() {
        show(DashboardUiState.Empty(stoppedOnly = false))

        composeRule.onNodeWithText("Chưa có tài sản nào").assertIsDisplayed()
        composeRule.onNodeWithText("Thêm tài sản đầu tiên để thấy tổng tài sản của bạn.").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Thêm mới").assertDoesNotExist()
        composeRule.onNodeWithText("Tổng tài sản").assertDoesNotExist()
        composeRule.onNodeWithText("Thêm tài sản đầu tiên").performClick()
        assertEquals(1, addClicks)
    }

    @Test
    fun onlyStoppedAssetsHaveTheirOwnTitle() {
        show(DashboardUiState.Empty(stoppedOnly = true))

        composeRule.onNodeWithText("Chưa có tài sản đang theo dõi").assertIsDisplayed()
        composeRule.onNodeWithText("Thêm tài sản đầu tiên để thấy tổng tài sản của bạn.").assertIsDisplayed()
    }

    @Test
    fun loadingShowsNothingYet() {
        show(DashboardUiState.Loading)

        assertEquals(0, composeRule.onAllNodes(hasText("Chưa có", substring = true)).fetchSemanticsNodes().size)
        composeRule.onNodeWithText("Tổng tài sản").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Thêm mới").assertDoesNotExist()
    }

    @Test
    fun theHistoryCardSitsBetweenTheTotalAndTheAllocationAndPicksAPeriod() {
        // F-010: under the total card (and F-008's banner), above "Phân bổ tài sản".
        show(DashboardUiState.Content(dashboard, history = WealthHistorySample.expected))

        val total = composeRule.onNodeWithText("Tổng tài sản").getUnclippedBoundsInRoot()
        val history = composeRule.onNodeWithText("Biến động tổng tài sản").getUnclippedBoundsInRoot()
        val allocation = composeRule.onNodeWithText("Phân bổ tài sản").getUnclippedBoundsInRoot()
        assertTrue(total.bottom <= history.top && history.bottom <= allocation.top)

        composeRule.onNodeWithText("Tất cả").performScrollTo().performClick()
        assertEquals(listOf(HistoryPeriod.ALL), pickedPeriods)
    }

    @Test
    fun theEmptyStateHasNoHistoryCard() {
        show(DashboardUiState.Empty(stoppedOnly = false))

        composeRule.onNodeWithText("Biến động tổng tài sản").assertDoesNotExist()
    }

    private val investment =
        GainBreakdown.of(
            PortfolioFixtureA.ledger(),
            PeriodChoice.LastUpdate,
            PortfolioFixtureA.today,
        )

    @Test
    fun theInvestmentCardSitsBetweenTheTotalAndTheAllocation() {
        show(DashboardUiState.Content(dashboard, investment = investment))

        val total = composeRule.onNodeWithText("Tổng tài sản").getUnclippedBoundsInRoot().top
        val card =
            composeRule
                .onNodeWithContentDescription(
                    "Phần đầu tư",
                    substring = true,
                ).getUnclippedBoundsInRoot()
                .top
        val allocation = composeRule.onNodeWithText("Phân bổ tài sản").getUnclippedBoundsInRoot().top
        assertTrue("$total < $card < $allocation", total < card && card < allocation)
    }

    @Test
    fun withoutAnInvestmentThereIsNoCard() {
        show(DashboardUiState.Content(dashboard, investment = null))

        composeRule.onNodeWithContentDescription("Phần đầu tư", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Phần đầu tư", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun touchingTheInvestmentCardOpensTheReport() {
        show(DashboardUiState.Content(dashboard, investment = investment))

        composeRule.onNodeWithContentDescription("Phần đầu tư", substring = true).performClick()

        assertEquals(1, investmentClicks)
    }
}
