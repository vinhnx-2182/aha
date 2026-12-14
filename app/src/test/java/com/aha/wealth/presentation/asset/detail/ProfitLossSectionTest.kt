package com.aha.wealth.presentation.asset.detail

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.aha.wealth.core.designsystem.AhaTheme
import com.aha.wealth.core.designsystem.MaskedAmount
import com.aha.wealth.domain.analytics.holding.HoldingProfitLoss
import com.aha.wealth.domain.analytics.holding.Realized
import com.aha.wealth.domain.analytics.holding.Sale
import com.aha.wealth.domain.asset.Asset
import com.aha.wealth.domain.asset.AssetDetail
import com.aha.wealth.domain.asset.AssetStatus
import com.aha.wealth.domain.asset.AssetUnit
import com.aha.wealth.domain.asset.Valuation
import com.aha.wealth.domain.asset.ValuationMethod
import com.aha.wealth.domain.asset.ValuationSource
import com.aha.wealth.domain.asset.defaultCategory
import com.aha.wealth.testing.AmountsVisible
import com.aha.wealth.testing.assertNoAmountShown
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal
import java.time.LocalDate

/** S-208: the "Lãi / lỗ" part of S7 in each of its states, with the spec's example XYZ. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ProfitLossSectionTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val edited = mutableListOf<String>()

    private val actions =
        AssetDetailActions(
            onBack = {},
            onOpenPlatform = {},
            onEdit = { edited += it },
            onStop = {},
            onConfirmStop = {},
            onReopen = {},
            onDelete = {},
            onConfirmDelete = {},
            onDismissDialog = {},
        )

    private val xyz =
        Asset(
            id = "xyz",
            name = "Cổ phiếu XYZ",
            categoryId = "stock",
            platformId = "tcbs",
            valuationMethod = ValuationMethod.QUANTITY_PRICE,
            unit = AssetUnit.SHARE,
            currency = "VND",
            costBasis = BigDecimal("86000000"),
            note = "Mua đợt 1",
            status = AssetStatus.TRACKED,
            stoppedAt = null,
            createdAt = 1L,
            updatedAt = 1L,
        )

    private val current =
        Valuation(
            "v1",
            "xyz",
            LocalDate.of(2026, 12, 10),
            BigDecimal("2000"),
            BigDecimal("49000"),
            BigDecimal("98000000"),
            "VND",
            ValuationSource.MANUAL,
            1L,
        )

    private val detail =
        AssetDetail(xyz, current, "TCBS", listOf(current), BigDecimal("43000"), defaultCategory("stock"))

    private val sold =
        Realized(BigDecimal("3500000"), 1, Sale(BigDecimal("500"), LocalDate.of(2026, 8, 15)), 0)

    private val noSale = Realized(null, 0, null, 0)

    private val figures =
        HoldingProfitLoss(
            costBasis = BigDecimal("86000000"),
            value = BigDecimal("98000000"),
            unrealized = BigDecimal("12000000"),
            percent = BigDecimal("14.0"),
            averageCost = BigDecimal("43000"),
            realized = sold,
            transfer = null,
        )

    private val withoutCost =
        figures.copy(costBasis = null, unrealized = null, percent = null, averageCost = null, realized = noSale)

    private fun show(
        profitLoss: HoldingProfitLoss?,
        shown: AssetDetail = detail,
    ) {
        composeRule.setContent {
            AmountsVisible {
                AssetDetailScreen(AssetDetailUiState.Loaded(shown), actions, profitLoss = profitLoss)
            }
        }
    }

    private fun text(value: String) = composeRule.onNodeWithText(value, useUnmergedTree = true)

    private fun count(value: String) =
        composeRule.onAllNodesWithText(value, useUnmergedTree = true).fetchSemanticsNodes().size

    @Test
    fun theXyzExampleShowsEveryLineOfTheSpec() {
        show(figures)

        text("2.000 cổ phiếu × 49.000\u00A0₫ · định giá 10/12/2026 · nhập tay").assertIsDisplayed()
        text("Lãi / lỗ").performScrollTo().assertIsDisplayed()
        text("Chưa thực hiện (đang giữ)").performScrollTo().assertIsDisplayed()
        text("▲ +12.000.000\u00A0₫").performScrollTo().assertIsDisplayed()
        text("(+14,0%)").performScrollTo().assertIsDisplayed()
        text("Giá vốn còn lại").performScrollTo().assertIsDisplayed()
        text("86.000.000\u00A0₫").performScrollTo().assertIsDisplayed()
        text("Giá vốn bình quân").performScrollTo().assertIsDisplayed()
        text("43.000\u00A0₫ / cổ phiếu").performScrollTo().assertIsDisplayed()
        text("Đã thực hiện (từ lệnh bán)").performScrollTo().assertIsDisplayed()
        text("▲ +3.500.000\u00A0₫").performScrollTo().assertIsDisplayed()
        text(
            "Đã thực hiện = tiền bán thực nhận − giá vốn của số cổ phiếu đã bán. 1 lệnh bán: 500 cổ phiếu ngày " +
                "15/08/2026.",
        ).performScrollTo().assertIsDisplayed()
        assertEquals(0, count("Có chuyển nội bộ", substring = true))
    }

    @Test
    fun aPortfolioAssetDropsTheTwoCostTilesThePartAlreadyShows() {
        show(figures)

        text("Số lượng").assertIsDisplayed()
        assertEquals(0, count("Giá vốn trung bình"))
        assertEquals(0, count("Tổng giá vốn"))
    }

    @Test
    fun anAssetOutsideThePortfolioHasNoPartAndKeepsItsTiles() {
        show(null)

        assertEquals(0, count("Lãi / lỗ"))
        text("Giá vốn trung bình").assertIsDisplayed()
        text("Tổng giá vốn").assertIsDisplayed()
    }

    @Test
    fun aLossIsWrittenWithItsArrowAndSignAndNoSaleGivesADash() {
        show(figures.copy(unrealized = BigDecimal("-1000000"), percent = BigDecimal("-2.0"), realized = noSale))

        text("▼ −1.000.000\u00A0₫").performScrollTo().assertIsDisplayed()
        text("(−2,0%)").performScrollTo().assertIsDisplayed()
        text("—").performScrollTo().assertIsDisplayed()
        assertEquals(0, count("Đã thực hiện = ", substring = true))
    }

    @Test
    fun severalSalesNameTheLatestAndSalesWithoutCostAreCounted() {
        val realized = Realized(BigDecimal("5000000"), 3, Sale(BigDecimal("200"), LocalDate.of(2026, 10, 1)), 2)
        show(figures.copy(realized = realized))

        text("3 lệnh bán: 200 cổ phiếu ngày 01/10/2026…", substring = true).performScrollTo().assertIsDisplayed()
        text("2 lệnh bán chưa tính được vì lúc bán chưa có giá vốn.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aTransferShowsTheWarningAndItsButtonOpensTheEditForm() {
        show(figures.copy(transfer = LocalDate.of(2026, 12, 5)))

        text(
            "Có chuyển nội bộ ngày 05/12/2026. Chuyển nội bộ không mang giá vốn theo, nên giá vốn có thể chưa " +
                "chính xác.",
        ).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Sửa giá vốn").performScrollTo().performClick()

        assertEquals(listOf("xyz"), edited)
    }

    @Test
    fun anAssetWithoutCostSaysSoAndOffersToAddOne() {
        show(withoutCost, detail.copy(asset = xyz.copy(costBasis = null), averageCost = null))

        text("Chưa có giá vốn. Thêm giá vốn để thấy lãi / lỗ của tài sản này.").performScrollTo().assertIsDisplayed()
        assertEquals(0, count("Chưa thực hiện (đang giữ)"))
        assertEquals(0, count("Đã thực hiện (từ lệnh bán)"))
        composeRule.onNodeWithText("Thêm giá vốn").performScrollTo().performClick()

        assertEquals(listOf("xyz"), edited)
    }

    @Test
    fun anAssetWithoutCostStillShowsWhatItsEarlierSalesLockedIn() {
        show(withoutCost.copy(realized = sold), detail.copy(asset = xyz.copy(costBasis = null), averageCost = null))

        text("Chưa có giá vốn. Thêm giá vốn để thấy lãi / lỗ của tài sản này.").performScrollTo().assertIsDisplayed()
        text("Đã thực hiện (từ lệnh bán)").performScrollTo().assertIsDisplayed()
        text("▲ +3.500.000\u00A0₫").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aStoppedAssetShowsOnlyWhatItsSalesLockedIn() {
        val stopped = detail.copy(asset = xyz.copy(status = AssetStatus.STOPPED, stoppedAt = 2L))
        show(figures.copy(unrealized = null, percent = null, averageCost = null), stopped)

        text("Đã thực hiện (từ lệnh bán)").performScrollTo().assertIsDisplayed()
        text("▲ +3.500.000\u00A0₫").performScrollTo().assertIsDisplayed()
        assertEquals(0, count("Chưa thực hiện (đang giữ)"))
        assertEquals(0, count("Giá vốn còn lại"))
        assertEquals(0, count("Thêm giá vốn"))
    }

    @Test
    fun aStoppedAssetHidesTheUnknownSalesAndTheTransferNotice() {
        val stopped = detail.copy(asset = xyz.copy(status = AssetStatus.STOPPED, stoppedAt = 2L))
        val figures =
            figures.copy(
                unrealized = null,
                percent = null,
                averageCost = null,
                realized = sold.copy(unknownSales = 2),
                transfer = LocalDate.of(2026, 12, 5),
            )
        show(figures, stopped)

        text("Đã thực hiện (từ lệnh bán)").performScrollTo().assertIsDisplayed()
        assertEquals(0, count("chưa tính được", substring = true))
        assertEquals(0, count("Có chuyển nội bộ", substring = true))
        assertEquals(0, count("Sửa giá vốn"))
    }

    @Test
    fun aStoppedAssetWithoutSalesHasNoPart() {
        val stopped = detail.copy(asset = xyz.copy(status = AssetStatus.STOPPED, stoppedAt = 2L))
        show(withoutCost, stopped)

        assertEquals(0, count("Lãi / lỗ"))
    }

    @Test
    fun hiddenAmountsKeepThePercent() {
        composeRule.setContent {
            AhaTheme {
                AssetDetailScreen(AssetDetailUiState.Loaded(detail), actions, profitLoss = figures)
            }
        }

        text("(+14,0%)").performScrollTo().assertIsDisplayed()
        assertEquals(0, count("12.000.000", substring = true))
        text("Giá vốn còn lại").performScrollTo().assertIsDisplayed()
        assertEquals(true, count(MaskedAmount.TEXT, substring = true) > 0)
        composeRule.assertNoAmountShown()
        // Screen readers hear "Số tiền đã ẩn" in place of each masked amount, as MoneyText says it.
        spoken("Số tiền đã ẩn / cổ phiếu").assertExists()
        assertEquals(
            true,
            composeRule.onAllNodesWithContentDescription("Số tiền đã ẩn").fetchSemanticsNodes().size >= 3,
        )
    }

    @Test
    fun aStoppedAssetKeepsItsCostTilesSinceThePartDoesNotShowThem() {
        val stopped = detail.copy(asset = xyz.copy(status = AssetStatus.STOPPED, stoppedAt = 2L))
        show(figures.copy(unrealized = null, percent = null, averageCost = null, realized = noSale), stopped)

        assertEquals(0, count("Lãi / lỗ"))
        text("Giá vốn trung bình").assertIsDisplayed()
        text("Tổng giá vốn").assertIsDisplayed()
    }

    private fun spoken(value: String) = composeRule.onNodeWithContentDescription(value, useUnmergedTree = true)

    private fun text(
        value: String,
        substring: Boolean,
    ) = composeRule.onNodeWithText(value, substring = substring, useUnmergedTree = true)

    private fun count(
        value: String,
        substring: Boolean,
    ) = composeRule.onAllNodesWithText(value, substring = substring, useUnmergedTree = true).fetchSemanticsNodes().size
}
