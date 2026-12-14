package com.aha.wealth.presentation.history.report

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.aha.wealth.core.designsystem.AhaTheme
import com.aha.wealth.domain.analytics.holding.HoldingsReport
import com.aha.wealth.domain.asset.Asset
import com.aha.wealth.domain.portfolio.PortfolioFixtureA
import com.aha.wealth.domain.transaction.AssetTransaction
import com.aha.wealth.domain.transaction.TransactionType
import com.aha.wealth.domain.transaction.testTransaction
import com.aha.wealth.testing.AmountsVisible
import com.aha.wealth.testing.assertNoAmountShown
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.text.Collator
import java.util.Locale

/** S-209: the "Lãi / lỗ theo tài sản" card on sample A of F-101, seen on 15/12/2026. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class HoldingsProfitLossCardTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val fixture = PortfolioFixtureA
    private val opened = mutableListOf<String>()

    private fun report(
        extra: List<AssetTransaction> = emptyList(),
        assets: List<Asset> = fixture.assets,
    ) = HoldingsReport.of(
        fixture.ledger(transactions = fixture.transactions + extra, assets = assets),
        fixture.today,
        Collator.getInstance(Locale.forLanguageTag("vi-VN")),
    )

    private fun show(
        report: HoldingsReport,
        visible: Boolean = true,
    ) = composeRule.setContent {
        if (visible) {
            AmountsVisible { HoldingsProfitLossCard(report) { opened += it } }
        } else {
            AhaTheme { HoldingsProfitLossCard(report) { opened += it } }
        }
    }

    private fun text(value: String) = composeRule.onNodeWithText(value, useUnmergedTree = true)

    private fun count(value: String) =
        composeRule.onAllNodesWithText(value, substring = true, useUnmergedTree = true).fetchSemanticsNodes().size

    private fun top(value: String) =
        text(value)
            .fetchSemanticsNode()
            .boundsInRoot.top

    @Test
    fun sampleAShowsTheSublineTheTotalsAndThreeGroupsByValue() {
        show(report())

        text("Lãi / lỗ theo tài sản").assertIsDisplayed()
        text(
            "Tính từ lúc mua, theo giá vốn bình quân. Không theo kỳ đang chọn. 3 / 6 tài sản trong danh mục có " +
                "giá vốn.",
        ).assertIsDisplayed()
        text("Chưa thực hiện").assertIsDisplayed()
        text("+11.500.000\u00A0₫").assertIsDisplayed()
        text("Đã thực hiện").assertIsDisplayed()
        text("—").assertIsDisplayed()
        text("Vốn 208.000.000\u00A0₫ · Giá trị 210.000.000\u00A0₫").assertIsDisplayed()
        text("+2.000.000\u00A0₫ (+1,0%)").assertIsDisplayed()
        text("Vốn 50.000.000\u00A0₫ · Giá trị 58.000.000\u00A0₫").assertIsDisplayed()
        text("+8.000.000\u00A0₫ (+16,0%)").assertIsDisplayed()
        text("Vốn 12.750.000\u00A0₫ · Giá trị 14.250.000\u00A0₫").assertIsDisplayed()
        text("+1.500.000\u00A0₫ (+11,8%)").assertIsDisplayed()
        composeRule.onAllNodesWithText("Đã TH —", useUnmergedTree = true).assertCountEquals(3)
        assertTrue(top("Tiền gửi") < top("Quỹ mở") && top("Quỹ mở") < top("Cổ phiếu"))
        assertEquals(0, count("Tài sản đã ngừng theo dõi"))
        // Every group starts closed.
        assertEquals(0, count("Cổ phiếu ABC"))
    }

    @Test
    fun aGroupOpensToItsAssetsAndAnAssetOpensItsDetail() {
        show(report())

        text("Cổ phiếu").performClick()
        text("Cổ phiếu ABC").assertIsDisplayed()
        text("Bình quân 85.000\u00A0₫ / cổ phiếu").assertIsDisplayed()
        composeRule.onAllNodesWithText("+1.500.000\u00A0₫ (+11,8%)", useUnmergedTree = true).assertCountEquals(2)
        text("Cổ phiếu ABC").performClick()
        assertEquals(listOf("abc"), opened)

        text("Tiền gửi").performClick()
        text("Sổ tiết kiệm A").assertIsDisplayed()
        text("Vốn 208.000.000\u00A0₫").assertIsDisplayed()

        text("Cổ phiếu").performClick()
        assertEquals(0, count("Cổ phiếu ABC"))
    }

    @Test
    fun anAssetWithATransferAsksToCheckItsCost() {
        val transfer =
            testTransaction(
                TransactionType.TRANSFER,
                "10000000",
                id = "tr",
                assetId = "waiting",
                counterAssetId = "sav-a",
                date = fixture.q3,
            )
        show(report(listOf(transfer)))

        text("Tiền gửi").performClick()
        text("Có chuyển nội bộ, kiểm lại giá vốn").assertIsDisplayed()
        composeRule.onAllNodesWithText("Vốn 208.000.000\u00A0₫", useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun aStoppedAssetWithASaleHasItsOwnLineThatOpensItsList() {
        val sale =
            testTransaction(
                TransactionType.SELL,
                "50000000",
                id = "sell-b",
                assetId = "sav-b",
                date = fixture.dec1,
                costDelta = "-48000000",
            )
        show(report(listOf(sale)))

        composeRule.onAllNodesWithText("+2.000.000\u00A0₫", useUnmergedTree = true).assertCountEquals(1)
        text("Tài sản đã ngừng theo dõi · Đã TH +2.000.000\u00A0₫").assertIsDisplayed().performClick()
        text("Sổ tiết kiệm B").assertIsDisplayed().performClick()

        assertEquals(listOf("sav-b"), opened)
    }

    @Test
    fun withoutAnyCostTheCardSaysHowToGetOne() {
        show(report(assets = fixture.assets.map { it.copy(costBasis = null) }))

        text("Chưa có tài sản nào trong danh mục có giá vốn. Thêm giá vốn khi sửa tài sản để thấy lãi / lỗ.")
            .assertIsDisplayed()
        assertEquals(0, count("Chưa thực hiện"))
    }

    @Test
    fun hiddenAmountsKeepThePercents() {
        show(report(), visible = false)

        assertEquals(1, count("(+11,8%)"))
        composeRule.assertNoAmountShown()
        // Screen readers hear "Số tiền đã ẩn" in place of each masked amount, as MoneyText says it.
        spoken("Số tiền đã ẩn (+11,8%)").assertExists()
        // One subline per group, each masked the same way.
        composeRule
            .onAllNodesWithContentDescription("Vốn Số tiền đã ẩn · Giá trị Số tiền đã ẩn", useUnmergedTree = true)
            .assertCountEquals(3)
        spoken("Đã TH —").assertDoesNotExist()
        assertEquals(1, composeRule.onAllNodesWithContentDescription("Số tiền đã ẩn").fetchSemanticsNodes().size)
    }

    private fun spoken(value: String) = composeRule.onNodeWithContentDescription(value, useUnmergedTree = true)
}
