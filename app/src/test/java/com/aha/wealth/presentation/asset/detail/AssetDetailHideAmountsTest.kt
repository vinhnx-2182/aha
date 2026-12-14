package com.aha.wealth.presentation.asset.detail

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.aha.wealth.core.designsystem.AhaTheme
import com.aha.wealth.core.designsystem.MaskedAmount
import com.aha.wealth.domain.asset.AssetDetail
import com.aha.wealth.domain.asset.Valuation
import com.aha.wealth.domain.asset.ValuationSource
import com.aha.wealth.domain.asset.defaultCategory
import com.aha.wealth.domain.asset.storedAsset
import com.aha.wealth.domain.asset.testToday
import com.aha.wealth.testing.assertNoAmountShown
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal

/** F-009 on S7: every read-only amount is hidden; quantities, dates and the chart's shape stay. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class AssetDetailHideAmountsTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val actions =
        AssetDetailActions(
            onBack = {},
            onOpenPlatform = {},
            onEdit = {},
            onStop = {},
            onConfirmStop = {},
            onReopen = {},
            onDelete = {},
            onConfirmDelete = {},
            onDismissDialog = {},
        )

    private val fpt = storedAsset("fpt", "FPT").copy(costBasis = BigDecimal("80000000"))

    private fun stock(
        daysAgo: Long,
        price: String,
    ) = Valuation(
        "s$daysAgo",
        "fpt",
        testToday.minusDays(daysAgo),
        BigDecimal("1000"),
        BigDecimal(price),
        BigDecimal(price).multiply(BigDecimal("1000")),
        "VND",
        ValuationSource.MANUAL,
        1L,
    )

    /** Nothing provides the setting, so amounts are hidden as before it is read (H2). */
    private fun showHidden(message: ValuationMessage? = null) {
        val valuations = listOf(stock(0, "90000"), stock(5, "85000"))
        val detail =
            AssetDetail(fpt, valuations.first(), "TCBS", valuations, BigDecimal("80000"), defaultCategory("stock"))
        composeRule.setContent {
            AhaTheme {
                AssetDetailScreen(AssetDetailUiState.Loaded(detail), actions, message = message, onMessageShown = {})
            }
        }
    }

    @Test
    fun theValueValuationLineCostsAndHistoryAreHidden() {
        showHidden()

        composeRule.assertNoAmountShown()
        composeRule
            .onNodeWithText("1.000 cổ phiếu × ${MaskedAmount.TEXT} · định giá 06/12/2026 · nhập tay", substring = true)
            .assertExists()
        // Both history rows keep their quantity.
        assertEquals(
            2,
            composeRule
                .onAllNodesWithText("1.000 × ${MaskedAmount.TEXT}", useUnmergedTree = true)
                .fetchSemanticsNodes()
                .size,
        )
    }

    @Test
    fun theChartKeepsItsShapeAndDescribesOnlyItsDates() {
        showHidden()

        composeRule
            .onNodeWithContentDescription("Biểu đồ giá 1 cổ phiếu từ 01/12/2026 đến 06/12/2026")
            .assertExists()
    }

    @Test
    fun aSavedValuationIsAnnouncedWithItsAmountHidden() {
        showHidden(ValuationMessage.Saved(BigDecimal("90000000"), testToday))

        composeRule.waitUntil(5_000) {
            composeRule
                .onAllNodesWithText("Đã lưu giá trị ${MaskedAmount.TEXT} ngày 06/12/2026")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
    }
}
