package com.aha.wealth.presentation.dashboard

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.aha.wealth.MainActivity
import com.aha.wealth.domain.asset.AssetRepository
import com.aha.wealth.domain.asset.Valuation
import com.aha.wealth.domain.asset.ValuationMethod
import com.aha.wealth.domain.asset.ValuationSource
import com.aha.wealth.domain.asset.storedAsset
import com.aha.wealth.domain.asset.testPlatform
import com.aha.wealth.domain.dashboard.DashboardSample
import com.aha.wealth.domain.platform.PlatformRepository
import com.aha.wealth.domain.quickupdate.QuickUpdate
import com.aha.wealth.domain.quickupdate.QuickUpdateRepository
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
import java.math.BigDecimal
import java.time.LocalDate
import javax.inject.Inject

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class DashboardFlowTest {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Inject lateinit var platforms: PlatformRepository

    @Inject lateinit var assets: AssetRepository

    @Inject lateinit var quickUpdates: QuickUpdateRepository

    private val today = LocalDate.now()

    private val tabRole = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    @Before
    fun addAPlatform() {
        hiltRule.inject()
        runBlocking { platforms.insert(testPlatform("vcb", "Vietcombank")) }
    }

    private fun waitFor(
        matcher: SemanticsMatcher,
        unmerged: Boolean = true,
    ) = composeRule.waitUntil(timeoutMillis = 5_000) {
        composeRule.onAllNodes(matcher, useUnmergedTree = unmerged).fetchSemanticsNodes().isNotEmpty()
    }

    private fun pressBack() {
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
    }

    @Test
    fun theAppOpensOnTheEmptyOverviewAndItsFirstAssetBringsTheTotal() {
        composeRule.onNode(hasText("Tổng quan") and isSelectable() and tabRole).assertIsSelected()
        waitFor(hasText("Thêm tài sản đầu tiên để thấy tổng tài sản của bạn."))
        composeRule.onNode(hasText("Thêm tài sản đầu tiên"), useUnmergedTree = true).performClick()

        // The categories load after the title, so wait for the row itself.
        waitFor(hasText("Tiền gửi"))
        composeRule.onNodeWithText("Tiền gửi", useUnmergedTree = true).performClick()
        waitFor(hasText("Vietcombank"))
        composeRule.onNode(hasSetTextAction() and hasText("Tên tài sản")).performTextInput("Sổ tiết kiệm 12 tháng")
        composeRule.onNodeWithText("Vietcombank", useUnmergedTree = true).performClick()
        composeRule.onNode(hasSetTextAction() and hasText("Số dư gốc")).performTextInput("200000000")
        composeRule.onNodeWithText("Tiếp tục").performClick()
        waitFor(hasText("Xem lại và lưu"))
        composeRule.onNodeWithText("Lưu tài sản").performClick()
        waitFor(hasText("Đã thêm tài sản"))

        composeRule.onNodeWithText("Về Tổng quan").performClick()

        waitFor(hasText("Tổng tài sản"))
        composeRule.onNode(hasText("Tổng tài sản") and hasText("200.000.000\u00A0₫")).assertExists()
        composeRule.onNode(hasText("Tổng quan") and isSelectable() and tabRole).assertIsSelected()
    }

    @Test
    fun aQuickUpdateFromTheAssetsTabBringsTheChangeLineToTheOverview() {
        runBlocking {
            assets.create(
                storedAsset("sav", "Sổ tiết kiệm", platformId = "vcb")
                    .copy(categoryId = "deposit", valuationMethod = ValuationMethod.TOTAL_VALUE, unit = null),
                Valuation(
                    "sav-v",
                    "sav",
                    today.minusDays(30),
                    null,
                    null,
                    BigDecimal("200000000"),
                    "VND",
                    ValuationSource.MANUAL,
                    1L,
                ),
            )
        }
        waitFor(hasText("Tổng tài sản"))
        composeRule.onNodeWithText("so với trước lần cập nhật nhanh", substring = true).assertDoesNotExist()

        composeRule.onNode(hasText("Tài sản") and isSelectable() and tabRole).performClick()
        waitFor(hasText("Sổ tiết kiệm"))
        composeRule.onNode(hasText("Cập nhật nhanh") and hasClickAction()).performClick()
        waitFor(hasText("Ngày cập nhật: ${AssetFormat.date(today)}"))
        composeRule.onNode(hasSetTextAction() and hasText("Số dư gốc")).performTextReplacement("210000000")
        composeRule.onNodeWithText("Lưu (1)").performClick()
        waitFor(hasText("Đã cập nhật 1 tài sản"))
        composeRule.onNodeWithText("Xong").performClick()

        composeRule.onNode(hasText("Tổng quan") and isSelectable() and tabRole).performClick()
        val line = "▲ +10.000.000\u00A0₫ (+5,0%) so với trước lần cập nhật nhanh ${AssetFormat.date(today)}"
        waitFor(hasText(line))
        composeRule.onNode(hasText("Tổng tài sản") and hasText("210.000.000\u00A0₫")).assertExists()
    }

    @Test
    fun aGroupRowOpensItsAssetsAndBackReturnsToTheGroupTab() {
        runBlocking {
            assets.create(
                storedAsset("sav", "Sổ tiết kiệm 12 tháng", platformId = "vcb")
                    .copy(categoryId = "deposit", valuationMethod = ValuationMethod.TOTAL_VALUE, unit = null),
                Valuation(
                    "sav-v",
                    "sav",
                    today,
                    null,
                    null,
                    BigDecimal("200000000"),
                    "VND",
                    ValuationSource.MANUAL,
                    1L,
                ),
            )
        }
        waitFor(hasText("Phân bổ tài sản"))
        composeRule.onNode(hasClickAction() and hasText("Tiền gửi")).performScrollTo().performClick()

        waitFor(hasText("1 tài sản · 100,0% tổng tài sản"))
        composeRule.onNodeWithText("Sổ tiết kiệm 12 tháng", useUnmergedTree = true).performClick()
        waitFor(hasText("Lịch sử định giá"))

        pressBack()
        waitFor(hasText("1 tài sản · 100,0% tổng tài sản"))
        pressBack()

        waitFor(hasText("Phân bổ tài sản"))
        composeRule.onNode(hasText("Nhóm") and isSelectable()).assertIsSelected()
    }

    @Test
    fun aPlatformRowOpensItsDetailAndBackKeepsThePlatformTab() {
        runBlocking {
            assets.create(
                storedAsset("sav", "Sổ tiết kiệm 12 tháng", platformId = "vcb")
                    .copy(categoryId = "deposit", valuationMethod = ValuationMethod.TOTAL_VALUE, unit = null),
                Valuation(
                    "sav-v",
                    "sav",
                    today,
                    null,
                    null,
                    BigDecimal("200000000"),
                    "VND",
                    ValuationSource.MANUAL,
                    1L,
                ),
            )
        }
        waitFor(hasText("Phân bổ tài sản"))
        composeRule.onNode(hasText("Nền tảng") and isSelectable()).performScrollTo().performClick()
        composeRule.onNode(hasClickAction() and hasText("Vietcombank")).performScrollTo().performClick()

        waitFor(hasText("Ngân hàng"))
        composeRule.onNodeWithText("Phân bổ tài sản").assertDoesNotExist()

        pressBack()
        waitFor(hasText("Phân bổ tài sản"))
        composeRule.onNode(hasText("Nền tảng") and isSelectable()).assertIsSelected()
    }

    private fun addASaving() =
        runBlocking {
            assets.create(
                storedAsset("sav", "Sổ tiết kiệm 12 tháng", platformId = "vcb")
                    .copy(categoryId = "deposit", valuationMethod = ValuationMethod.TOTAL_VALUE, unit = null),
                Valuation(
                    "sav-v",
                    "sav",
                    today,
                    null,
                    null,
                    BigDecimal("200000000"),
                    "VND",
                    ValuationSource.MANUAL,
                    1L,
                ),
            )
        }

    private fun section(label: String) = composeRule.onNode(hasText(label) and isSelectable() and !tabRole)

    @Test
    fun theTotalOpensTheAssetsSectionEvenWhenPlatformsWasLeftOpen() {
        addASaving()
        waitFor(hasText("Tổng tài sản"))
        composeRule.onNode(hasText("Tài sản") and isSelectable() and tabRole).performClick()
        section("Nền tảng").performClick()
        waitFor(hasText("1 tài sản · Tiền gửi"))
        composeRule.onNode(hasText("Tổng quan") and isSelectable() and tabRole).performClick()
        waitFor(hasText("Tổng tài sản"))

        composeRule.onNode(hasClickAction() and hasText("Tổng tài sản")).performClick()

        waitFor(hasText("Sổ tiết kiệm 12 tháng"))
        composeRule.onNode(hasText("Tài sản") and isSelectable() and tabRole).assertIsSelected()
        section("Tài sản").assertIsSelected()
        section("Nền tảng").assertIsNotSelected()
    }

    @Test
    fun theBottomBarKeepsTheSectionLastChosenOnTheAssetsTab() {
        addASaving()
        waitFor(hasText("Tổng tài sản"))
        composeRule.onNode(hasText("Tài sản") and isSelectable() and tabRole).performClick()
        section("Nền tảng").performClick()
        composeRule.onNode(hasText("Tổng quan") and isSelectable() and tabRole).performClick()
        waitFor(hasText("Tổng tài sản"))

        composeRule.onNode(hasText("Tài sản") and isSelectable() and tabRole).performClick()

        waitFor(hasText("1 tài sản · Tiền gửi"))
        section("Nền tảng").assertIsSelected()
    }

    /**
     * The spec's sample: Vietcombank's saving 200M, TCBS's FPT 85M (80M before the quick update of 05/12/2026) and
     * E1VFVN30 15M, the gold ring in Két nhà 15M. Vietcombank is already there from [addAPlatform].
     */
    private fun addTheSample() =
        runBlocking {
            platforms.insert(DashboardSample.tcbs)
            platforms.insert(DashboardSample.home)
            val first = DashboardSample.valuations.filter { it.quickUpdateId == null }.associateBy { it.assetId }
            DashboardSample.assets.forEach { assets.create(it, first.getValue(it.id)) }
            quickUpdates.save(
                QuickUpdate("q1", DashboardSample.day(5), 1L, 1, 0),
                listOf(DashboardSample.fptNow),
                emptyList(),
            )
        }

    private fun stopTheOpenAsset() {
        waitFor(hasText("Lịch sử định giá"))
        composeRule.onNodeWithContentDescription("Thêm lựa chọn").performClick()
        composeRule.onNodeWithText("Ngừng theo dõi").performClick()
        composeRule.onNode(hasText("Ngừng theo dõi") and hasClickAction()).performClick()
        waitFor(hasText("Đã ngừng theo dõi.", substring = true))
    }

    @Test
    fun stoppingFptTakesItOutOfTheTotalTheGroupsAndItsPlatform() {
        addTheSample()
        waitFor(hasText("315.000.000\u00A0₫"))
        composeRule.onNode(hasClickAction() and hasText("Cổ phiếu")).performScrollTo().performClick()
        waitFor(hasText("FPT"))
        composeRule.onNodeWithText("FPT", useUnmergedTree = true).performClick()

        stopTheOpenAsset()
        pressBack()
        waitFor(hasText("Nhóm này không còn tài sản đang theo dõi."))
        pressBack()

        waitFor(hasText("230.000.000\u00A0₫"))
        composeRule
            .onNode(
                hasText("Tổng tài sản") and
                    hasText("230.000.000\u00A0₫") and
                    hasText("▼ −80.000.000\u00A0₫ (−25,8%) so với trước lần cập nhật nhanh 05/12/2026") and
                    hasText("Cập nhật 03/12/2026"),
            ).assertExists()
        composeRule.onNode(hasClickAction() and hasText("Cổ phiếu")).assertDoesNotExist()
        composeRule.onNode(hasText("Nền tảng") and isSelectable()).performScrollTo().performClick()
        composeRule
            .onNode(
                hasClickAction() and hasText("TCBS") and hasText("1 tài sản · ETF") and hasText("15.000.000\u00A0₫"),
            ).performScrollTo()
            .assertExists()
    }

    @Test
    fun stoppingTheLastGoldWhileOnItsGroupLeavesTheGroupEmpty() {
        addTheSample()
        waitFor(hasText("315.000.000\u00A0₫"))
        composeRule.onNode(hasClickAction() and hasText("Vàng")).performScrollTo().performClick()
        waitFor(hasText("Vàng nhẫn"))
        composeRule.onNodeWithText("Vàng nhẫn", useUnmergedTree = true).performClick()

        stopTheOpenAsset()
        pressBack()

        waitFor(hasText("Nhóm này không còn tài sản đang theo dõi."))
        composeRule.onNodeWithText("0\u00A0₫", useUnmergedTree = true).assertExists()
        pressBack()
        waitFor(hasText("300.000.000\u00A0₫"))
        composeRule.onNode(hasClickAction() and hasText("Vàng")).assertDoesNotExist()
    }

    @Test
    fun theFloatingButtonAddsAnAssetAndBringsANewTotal() {
        addTheSample()
        waitFor(hasText("315.000.000\u00A0₫"))

        composeRule.onNodeWithContentDescription("Thêm mới").performClick()
        composeRule.onNodeWithText("Thêm tài sản").performClick()
        waitFor(hasText("Chọn loại tài sản"))
        composeRule.onNodeWithText("Tiền gửi", useUnmergedTree = true).performClick()
        waitFor(hasText("Vietcombank"))
        composeRule.onNode(hasSetTextAction() and hasText("Tên tài sản")).performTextInput("Sổ tiết kiệm 6 tháng")
        composeRule.onNodeWithText("Vietcombank", useUnmergedTree = true).performClick()
        composeRule.onNode(hasSetTextAction() and hasText("Số dư gốc")).performTextInput("50000000")
        composeRule.onNodeWithText("Tiếp tục").performClick()
        waitFor(hasText("Xem lại và lưu"))
        composeRule.onNodeWithText("315.000.000\u00A0₫ → 365.000.000\u00A0₫").assertExists()
        composeRule.onNodeWithText("Lưu tài sản").performClick()
        waitFor(hasText("Đã thêm tài sản"))

        pressBack()

        waitFor(hasText("365.000.000\u00A0₫"))
        composeRule.onNode(hasText("Tổng tài sản") and hasText("365.000.000\u00A0₫")).assertExists()
        composeRule.onNode(hasText("Tổng quan") and isSelectable() and tabRole).assertIsSelected()
    }

    @Test
    fun aStaleAssetBringsTheBannerToTheOverviewAndItOpensTheQuickUpdate() {
        runBlocking {
            assets.create(
                storedAsset("fundD", "Quỹ trái phiếu D", platformId = "vcb")
                    .copy(categoryId = "fund", valuationMethod = ValuationMethod.TOTAL_VALUE, unit = null),
                Valuation(
                    "fundD-v",
                    "fundD",
                    today.minusDays(38),
                    null,
                    null,
                    BigDecimal("60000000"),
                    "VND",
                    ValuationSource.MANUAL,
                    1L,
                ),
            )
        }
        waitFor(hasText("1 tài sản số liệu cũ · 100,0% tổng tài sản"))

        composeRule
            .onNodeWithContentDescription("1 tài sản số liệu cũ, 100,0 phần trăm tổng tài sản. Mở cập nhật nhanh")
            .performClick()

        waitFor(hasText("Ngày cập nhật: ${AssetFormat.date(today)}"))
        composeRule.onNodeWithText("Số liệu cũ 38 ngày", useUnmergedTree = true).assertExists()
    }

    @Test
    fun theGearOpensTheSettingsWhoseRowsOpenTheThresholdsAndTheGroups() {
        waitFor(hasText("Thêm tài sản đầu tiên để thấy tổng tài sản của bạn."))
        composeRule.onNodeWithContentDescription("Cài đặt").performClick()

        waitFor(hasText("Cấu trúc dữ liệu"))
        composeRule.onNode(hasText("Phiên bản") and hasText("1.0.0")).assertExists()
        composeRule.onNode(hasText("Cấu trúc dữ liệu") and hasText("v9")).assertExists()
        composeRule.onNode(hasText("Tổng quan") and tabRole).assertDoesNotExist()
        composeRule.onNode(hasText("Ngưỡng số liệu cũ") and hasClickAction()).performScrollTo().performClick()
        waitFor(hasText("Tài sản chưa có mốc định giá mới quá số ngày này sẽ được đánh dấu số liệu cũ."))

        pressBack()
        waitFor(hasText("Cấu trúc dữ liệu"))
        composeRule.onNode(hasText("Nhóm tài sản") and hasClickAction()).performScrollTo().performClick()
        waitFor(hasText("Chưa có nhóm nào của bạn"))

        pressBack()
        waitFor(hasText("Cấu trúc dữ liệu"))
        pressBack()
        waitFor(hasText("Thêm tài sản đầu tiên để thấy tổng tài sản của bạn."))
        composeRule.onNode(hasText("Tổng quan") and isSelectable() and tabRole).assertIsSelected()
    }
}
