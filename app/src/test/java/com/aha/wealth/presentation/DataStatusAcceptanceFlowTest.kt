package com.aha.wealth.presentation

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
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
import java.math.BigDecimal
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.inject.Inject

/**
 * F-105 end to end on sample data A moved to the real clock: S-202's data status opens the calculation and the group
 * list, and a new gold valuation on the last update day clears the stale item and the line of S-201. The ages are
 * counted from the sample's own dates, which depend on the month, so they are worked out here.
 */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class DataStatusAcceptanceFlowTest {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Inject lateinit var platforms: PlatformRepository

    @Inject lateinit var assets: AssetRepository

    @Inject lateinit var transactions: TransactionRepository

    @Inject lateinit var quickUpdates: QuickUpdateRepository

    private val tabRole = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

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
    private val goldMarkedOn = sample.q1.minusDays(8)
    private val staleOnTheEnd = "14,7% giá trị đang là số liệu cũ"

    @Before
    fun addSampleA() {
        hiltRule.inject()
        runBlocking { sample.load(platforms, assets, transactions, quickUpdates) }
    }

    private fun waitFor(text: String) =
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(hasText(text), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }

    private fun waitUntilGone(text: String) =
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(hasText(text), useUnmergedTree = true).fetchSemanticsNodes().isEmpty()
        }

    private fun tab(label: String) = composeRule.onNode(hasText(label) and isSelectable() and tabRole)

    private fun openTheReport() {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule
                .onAllNodes(hasContentDescription("Phần đầu tư", substring = true))
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithContentDescription("Phần đầu tư", substring = true).performClick()
        waitFor("Độ tin cậy của số liệu")
    }

    @Test
    fun theGroupsItemOpensTheGroupList() {
        openTheReport()
        waitFor("Không tính: Tiền mặt, Bất động sản")

        composeRule.onNodeWithText("Không tính: Tiền mặt, Bất động sản").performScrollTo().performClick()

        waitFor("Nhóm tài sản")
        composeRule.onNodeWithText("Độ tin cậy của số liệu").assertDoesNotExist()
    }

    @Test
    fun theStaleItemOpensTheCalculationWithTheStaleCard() {
        openTheReport()
        waitFor(staleOnTheEnd)

        composeRule.onNodeWithText(staleOnTheEnd).performScrollTo().performClick()

        waitFor("Kiếm được = cuối kỳ − đầu kỳ − bỏ thêm")
        composeRule.onNodeWithText("Số liệu cũ ở cuối kỳ").performScrollTo()
        waitFor("Vàng miếng · ${ChronoUnit.DAYS.between(goldMarkedOn, sample.q3)} ngày")
        composeRule.onNodeWithText("Số liệu cũ ở đầu kỳ").assertExists()
        composeRule.onNodeWithText("Không tính vào danh mục").assertExists()
    }

    @Test
    fun aGoldValuationOnTheLastUpdateDayClearsTheStaleItemAndTheLineOfTheDashboard() {
        openTheReport()
        waitFor(staleOnTheEnd)

        runBlocking {
            val gold = sample.valuations.first { it.assetId == "gold" }
            assets.addValuation(
                gold.copy(
                    id = "gold-last-update",
                    valuationDate = sample.q3,
                    value = BigDecimal("61000000"),
                    createdAt = 99L,
                ),
                null,
            )
        }

        // Only the start of the period is left stale, so the item now speaks of the start alone.
        waitUntilGone(staleOnTheEnd)
        waitFor("15,4% giá trị đầu kỳ là số liệu cũ")
        tab("Tổng quan").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule
                .onAllNodes(hasContentDescription("Phần đầu tư", substring = true))
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule
            .onAllNodes(hasContentDescription("số liệu cũ", substring = true))
            .assertCountEquals(0)
    }
}
