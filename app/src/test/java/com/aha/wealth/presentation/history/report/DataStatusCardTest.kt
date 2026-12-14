package com.aha.wealth.presentation.history.report

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.aha.wealth.core.designsystem.AhaTheme
import com.aha.wealth.core.designsystem.MaskedAmount
import com.aha.wealth.domain.analytics.GainBreakdown
import com.aha.wealth.domain.analytics.GainResult
import com.aha.wealth.domain.analytics.PeriodChoice
import com.aha.wealth.domain.portfolio.PortfolioFixtureA
import com.aha.wealth.domain.portfolio.PortfolioLedger
import com.aha.wealth.testing.AmountsVisible
import com.aha.wealth.testing.assertNoAmountShown
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal
import java.time.LocalDate

/** S-202's "Độ tin cậy của số liệu" (DS2–DS7) on sample data A, today 15/12/2026. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class DataStatusCardTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val fixture = PortfolioFixtureA
    private val calculations = mutableListOf<Pair<LocalDate, LocalDate>>()
    private var categoriesOpened = 0

    private fun show(
        gain: GainResult,
        visible: Boolean = true,
    ) = composeRule.setContent {
        val card: @Composable () -> Unit = {
            DataStatusCard(gain, { start, end -> calculations += start to end }, { categoriesOpened++ })
        }
        if (visible) AmountsVisible { card() } else AhaTheme { card() }
    }

    private fun of(
        choice: PeriodChoice,
        ledger: PortfolioLedger = fixture.ledger(),
    ) = GainBreakdown.of(ledger, choice, fixture.today)

    private fun top(text: String) = composeRule.onNodeWithText(text).getBoundsInRoot().top

    private val staleMain = "14,7% giá trị đang là số liệu cũ"
    private val staleSub =
        "1 tài sản quá ngưỡng của nhóm. Số cuối kỳ có thể lệch giá thật. Ảnh hưởng: Kiếm được."
    private val startedMain = "1 tài sản mới, 1 tài sản ngừng theo dõi trong kỳ"
    private val costMain = "3 tài sản chưa có giá vốn"
    private val excludedMain = "Không tính: Tiền mặt, Bất động sản"
    private val excludedSub = "Nhóm tắt \"Tính vào phần đầu tư\". 2.540.000.000 ₫ nằm ngoài danh mục."

    @Test
    fun theLastUpdateShowsFourItemsInTheOrderOfTheSpec() {
        show(of(PeriodChoice.LastUpdate))

        composeRule.onNodeWithText("Độ tin cậy của số liệu").assertIsDisplayed()
        composeRule.onNodeWithText(staleMain).assertIsDisplayed()
        composeRule.onNodeWithText("$staleSub Đầu kỳ: 15,4% (1 tài sản).").assertIsDisplayed()
        composeRule.onNodeWithText(startedMain).assertIsDisplayed()
        composeRule
            .onNodeWithText("Giá trị ban đầu tính là nạp, giá trị lúc ngừng tính là rút. Xem trong \"Xem cách tính\".")
            .assertIsDisplayed()
        composeRule.onNodeWithText(costMain).assertIsDisplayed()
        composeRule.onNodeWithText("Không ảnh hưởng Kiếm được. Ảnh hưởng: Lãi / lỗ theo tài sản.").assertIsDisplayed()
        composeRule.onNodeWithText(excludedMain).assertIsDisplayed()
        composeRule.onNodeWithText(excludedSub).assertIsDisplayed()
        val tops = listOf(staleMain, startedMain, costMain, excludedMain).map(::top)
        assertEquals(tops.sorted(), tops)
        assertEquals(4, tops.distinct().size)
    }

    @Test
    fun theWholeHistoryHasNoStartOfPeriodClause() {
        show(of(PeriodChoice.All))

        composeRule.onNodeWithText(staleSub).assertIsDisplayed()
        composeRule.onNode(hasText("Đầu kỳ:", substring = true)).assertDoesNotExist()
    }

    @Test
    fun whenOnlyTheStartIsStaleTheItemSpeaksOfTheStart() {
        val fresh =
            fixture.valuations +
                fixture.valuations
                    .first { it.assetId == "gold" }
                    .copy(id = "gold-last", valuationDate = fixture.q3, value = BigDecimal("61000000"))

        show(of(PeriodChoice.LastUpdate, fixture.ledger(valuations = fresh)))

        composeRule.onNodeWithText("15,4% giá trị đầu kỳ là số liệu cũ").assertIsDisplayed()
        composeRule
            .onNodeWithText("1 tài sản quá ngưỡng của nhóm. Số đầu kỳ có thể lệch giá thật. Ảnh hưởng: Kiếm được.")
            .assertIsDisplayed()
        composeRule.onNodeWithText(staleMain).assertDoesNotExist()
    }

    @Test
    fun aZeroPartOfTheStartedAndStoppedItemIsLeftOut() {
        val withoutStopped = fixture.assets.filter { it.id != "sav-b" }

        show(of(PeriodChoice.LastUpdate, fixture.ledger(assets = withoutStopped)))

        composeRule.onNodeWithText("1 tài sản mới trong kỳ").assertIsDisplayed()
    }

    @Test
    fun withoutAFigureOnlyTheCostBasisAndTheGroupsOutsideRemain() {
        val ledger = fixture.ledger()
        val single = PortfolioLedger(ledger.categories, ledger.assets, ledger.transactions, listOf(fixture.q3))

        show(of(PeriodChoice.LastUpdate, single))

        composeRule.onNodeWithText(costMain).assertIsDisplayed()
        composeRule.onNodeWithText(excludedMain).assertIsDisplayed()
        composeRule.onNode(hasText("quá ngưỡng", substring = true)).assertDoesNotExist()
        composeRule.onNode(hasText("tài sản mới", substring = true)).assertDoesNotExist()
    }

    @Test
    fun aCompletePortfolioSaysNothingIsWrong() {
        val costed =
            fixture.assets.filter { it.id != "gold" }.map {
                it.copy(
                    costBasis = it.costBasis ?: BigDecimal.ONE,
                )
            }
        val inPortfolio = fixture.ledger(assets = costed).categories.map { it.copy(countsAsInvestment = true) }

        show(of(PeriodChoice.Custom(fixture.q1, fixture.q2), fixture.ledger(assets = costed, categories = inPortfolio)))

        composeRule.onNodeWithText("Không thấy vấn đề nào với số liệu của kỳ này.").assertIsDisplayed()
        composeRule.onNode(hasText("chưa có giá vốn", substring = true)).assertDoesNotExist()
    }

    @Test
    fun theStaleAndTheStartedItemsOpenTheCalculation() {
        show(of(PeriodChoice.LastUpdate))

        composeRule.onNodeWithText(staleMain).performClick()
        composeRule.onNodeWithText(startedMain).performClick()

        assertEquals(listOf(fixture.q2 to fixture.q3, fixture.q2 to fixture.q3), calculations)
    }

    @Test
    fun theGroupsItemOpensTheGroupList() {
        show(of(PeriodChoice.LastUpdate))

        composeRule.onNodeWithText(excludedMain).performClick()

        assertEquals(1, categoriesOpened)
    }

    @Test
    fun theCostBasisItemOpensNothing() {
        show(of(PeriodChoice.LastUpdate))

        composeRule.onNodeWithText(costMain).performClick()

        assertEquals(0, categoriesOpened)
        assertTrue(calculations.isEmpty())
    }

    @Test
    fun hiddenAmountsKeepThePercentAndMaskTheTotal() {
        show(of(PeriodChoice.LastUpdate), visible = false)

        composeRule.assertNoAmountShown()
        composeRule.onNodeWithText(staleMain).assertIsDisplayed()
        composeRule
            .onNodeWithText("Nhóm tắt \"Tính vào phần đầu tư\". ${MaskedAmount.TEXT} nằm ngoài danh mục.")
            .assertIsDisplayed()
    }
}
