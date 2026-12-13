package com.aha.wealth.presentation

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.aha.wealth.MainActivity
import com.aha.wealth.domain.asset.AssetRepository
import com.aha.wealth.domain.asset.AssetStatus
import com.aha.wealth.domain.platform.Platform
import com.aha.wealth.domain.platform.PlatformRepository
import com.aha.wealth.domain.platform.PlatformStatus
import com.aha.wealth.domain.platform.PlatformType
import com.aha.wealth.domain.portfolio.PortfolioSampleA
import com.aha.wealth.domain.quickupdate.QuickUpdate
import com.aha.wealth.domain.quickupdate.QuickUpdateRepository
import com.aha.wealth.domain.transaction.AssetTransaction
import com.aha.wealth.domain.transaction.TransactionRepository
import com.aha.wealth.domain.transaction.TransactionStatus
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal
import java.time.LocalDate
import javax.inject.Inject

/**
 * F-103 end to end: sample data A as it stood before its last quick update (only the two transactions of q1 and q2),
 * then that update done today on the screen and its four cash-flow questions answered as the spec says.
 */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class QuickUpdatePromptsAcceptanceFlowTest {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Inject lateinit var platforms: PlatformRepository

    @Inject lateinit var assets: AssetRepository

    @Inject lateinit var transactions: TransactionRepository

    @Inject lateinit var quickUpdates: QuickUpdateRepository

    private val sample = PortfolioSampleA(LocalDate.now())

    /** The cost bases before q3: q3's deposit into savings A and buy of ABC come from the questions. */
    private val costBeforeQ3 = mapOf("sav-a" to BigDecimal("200000000"), "abc" to BigDecimal("8000000"))

    @Before
    fun addSampleABeforeItsLastUpdate() {
        hiltRule.inject()
        runBlocking {
            platforms.insert(
                Platform("vcb", "Vietcombank", PlatformType.BANK, null, PlatformStatus.ACTIVE, null, 1L, 1L),
            )
            listOf(sample.q1, sample.q2).forEachIndexed { index, day ->
                quickUpdates.save(QuickUpdate("q${index + 1}", day, 1L, 0, 0), emptyList(), emptyList())
            }
            sample.assets.forEach { asset ->
                val own = sample.valuations.filter { it.assetId == asset.id && it.quickUpdateId != "q3" }
                val start = asset.copy(costBasis = costBeforeQ3[asset.id] ?: asset.costBasis)
                assets.create(start.copy(status = AssetStatus.TRACKED, stoppedAt = null), own.first())
                own.drop(1).forEach { assets.addValuation(it, null) }
                if (asset.status == AssetStatus.STOPPED) assets.update(start)
            }
            sample.transactions.take(2).forEach { tx ->
                transactions.record(tx, sample.assets.first { it.id == tx.assetId }.costBasis)
            }
        }
    }

    /** Matches a text whatever space sits before "₫". */
    private fun shows(text: String) =
        SemanticsMatcher("shows $text") { node ->
            node.config
                .getOrElse(SemanticsProperties.Text) { emptyList() }
                .any { it.text.replace(' ', ' ') == text }
        }

    private fun waitFor(matcher: SemanticsMatcher) =
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }

    private fun waitFor(text: String) = waitFor(shows(text))

    private fun tab(label: String) =
        composeRule.onNode(
            hasText(label) and isSelectable() and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab),
        )

    private fun fields(label: String) = composeRule.onAllNodes(hasSetTextAction() and hasText(label))

    private fun button(text: String) = composeRule.onAllNodes(hasText(text) and hasClickAction())

    private fun pressBack() {
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
    }

    /** q3 of sample A typed in; rows run by value, so savings A and fund C come before D and the waiting cash. */
    private fun doQ3() {
        tab("Tài sản").performClick()
        waitFor("Sổ tiết kiệm A")
        composeRule.onNode(hasText("Cập nhật nhanh") and hasClickAction()).performClick()
        waitFor("Quỹ mở C")
        fields("Số dư")[0].performTextReplacement("40000000")
        fields("Số dư gốc")[0].performTextReplacement("210000000")
        fields("Giá trị hiện tại")[0].performTextReplacement("58000000")
        fields("Giá trị hiện tại")[1].performTextReplacement("15250000")
        fields("Số lượng (cổ phiếu)")[0].performTextReplacement("150")
        fields("Giá 1 cổ phiếu")[0].performTextReplacement("95000")
        composeRule.onNodeWithText("Các khoản còn lại không đổi").performScrollTo().performClick()
        composeRule.onNode(hasText("Lưu", substring = true) and hasClickAction()).performClick()
        waitFor("Có tiền vào hoặc ra không?")
    }

    private fun buyAbcWithMoneyAlreadyInThePortfolio() {
        composeRule.onNode(isSelectable() and hasText("Tiền có sẵn trong danh mục")).performScrollTo().performClick()
        composeRule.onNodeWithText("Ghi lệnh mua").performScrollTo().performClick()
        waitFor("✓ Đã ghi mua 50 cổ phiếu")
    }

    private fun AssetTransaction.line() =
        listOf(
            assetId,
            type,
            date,
            amount.plain(),
            quantity?.plain(),
            unitPrice?.plain(),
            note,
        )

    private fun BigDecimal.plain() = stripTrailingZeros().toPlainString()

    private fun costOf(assetId: String) =
        runBlocking {
            assets
                .observeById(assetId)
                .first()!!
                .asset.costBasis
        }

    @Test
    fun answeringTheFourQuestionsRecordsSampleAAndTheOverviewShowsItsGain() {
        doQ3()
        waitFor("Ghi nạp 10.000.000 ₫")
        waitFor("Ghi nạp 3.000.000 ₫")
        waitFor("Ghi rút 4.750.000 ₫")

        button("Sửa số")[0].performScrollTo().performClick()
        fields("Số tiền nạp")[0].performTextReplacement("8000000")
        button("Ghi nạp")[0].performScrollTo().performClick()
        waitFor("✓ Đã ghi nạp 8.000.000 ₫")
        buyAbcWithMoneyAlreadyInThePortfolio()
        button("Không phải")[0].performScrollTo().performClick()
        button("Không phải")[0].performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) { button("Không phải").fetchSemanticsNodes().isEmpty() }

        val recorded =
            runBlocking {
                transactions.observeAll().first()
            }.filter { it.status == TransactionStatus.ACTIVE }
        assertEquals(sample.transactions.map { it.line() }.toSet(), recorded.map { it.line() }.toSet())
        assertEquals(0, BigDecimal("208000000").compareTo(costOf("sav-a")))
        assertEquals(0, BigDecimal("12750000").compareTo(costOf("abc")))

        composeRule.onNodeWithText("Xong").performScrollTo().performClick()
        tab("Tổng quan").performClick()
        waitFor(hasContentDescription("đầu tư kiếm được +5.500.000", substring = true))
    }

    @Test
    fun undoingTheBuyCancelsItAndGivesAbcItsCostBack() {
        doQ3()
        buyAbcWithMoneyAlreadyInThePortfolio()
        assertEquals(0, BigDecimal("12750000").compareTo(costOf("abc")))

        composeRule.onNodeWithText("Hoàn tác").performScrollTo().performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(hasText("Ghi lệnh mua")).fetchSemanticsNodes().isNotEmpty()
        }
        val buy = runBlocking { transactions.observeAll().first() }.single { it.assetId == "abc" }
        assertEquals(TransactionStatus.CANCELED, buy.status)
        assertEquals(0, BigDecimal("8000000").compareTo(costOf("abc")))
    }

    @Test
    fun atAFivePercentThresholdSavingsAIsNoLongerAsked() {
        waitFor("Tổng tài sản")
        composeRule.onNodeWithContentDescription("Cài đặt").performClick()
        waitFor("Hỏi tiền vào, ra")
        composeRule.onNode(hasText("Hỏi tiền vào, ra") and hasClickAction()).performScrollTo().performClick()
        waitFor("Hỏi khi giá trị thay đổi quá")
        fields("Hỏi khi giá trị thay đổi quá")[0].performTextReplacement("5")
        composeRule.onNodeWithText("Lưu").performClick()
        waitFor("5%")
        pressBack()

        doQ3()

        waitFor("Ghi nạp 3.000.000 ₫")
        assertEquals(0, composeRule.onAllNodes(shows("Ghi nạp 10.000.000 ₫")).fetchSemanticsNodes().size)
    }
}
