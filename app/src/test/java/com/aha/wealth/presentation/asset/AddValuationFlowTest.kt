package com.aha.wealth.presentation.asset

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import com.aha.wealth.MainActivity
import com.aha.wealth.domain.asset.AssetRepository
import com.aha.wealth.domain.asset.Valuation
import com.aha.wealth.domain.asset.ValuationSource
import com.aha.wealth.domain.asset.storedAsset
import com.aha.wealth.domain.asset.testPlatform
import com.aha.wealth.domain.platform.PlatformRepository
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

/** F-006 S8: a new valuation from S7 reaches S7, S4 and S1. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class AddValuationFlowTest {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Inject lateinit var assets: AssetRepository

    @Inject lateinit var platforms: PlatformRepository

    private val tabRole = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
    private val today = LocalDate.now()

    @Before
    fun openTheAsset() {
        hiltRule.inject()
        runBlocking {
            platforms.insert(testPlatform("tcbs", "TCBS"))
            assets.create(
                storedAsset("fpt", "FPT", platformId = "tcbs"),
                Valuation(
                    "v",
                    "fpt",
                    today.minusDays(5),
                    BigDecimal("1000"),
                    BigDecimal("85000"),
                    BigDecimal("85000000"),
                    "VND",
                    ValuationSource.MANUAL,
                    1L,
                ),
            )
        }
        composeRule.onNode(hasText("Tài sản") and isSelectable() and tabRole).performClick()
        waitFor(hasText("FPT"))
        composeRule.onNodeWithText("FPT").performClick()
        waitFor(hasText("Lịch sử định giá"))
    }

    private fun waitFor(
        matcher: SemanticsMatcher,
        unmerged: Boolean = true,
    ) = composeRule.waitUntil(timeoutMillis = 5_000) {
        composeRule.onAllNodes(matcher, useUnmergedTree = unmerged).fetchSemanticsNodes().isNotEmpty()
    }

    private fun pressBack() = composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }

    /** Opens the S7 menu, checks "Xoá", and closes the menu through "Sửa" and back (a popup ignores the activity's back). */
    private fun checkTheMenu(offersDelete: Boolean) {
        composeRule.onNodeWithContentDescription("Thêm lựa chọn").performClick()
        composeRule.onNodeWithText("Ngừng theo dõi").assertExists()
        if (offersDelete) {
            composeRule.onNodeWithText("Xoá").assertExists()
        } else {
            composeRule.onNodeWithText("Xoá").assertDoesNotExist()
        }
        composeRule.onNodeWithText("Sửa").performClick()
        waitFor(hasText("Sửa tài sản"))
        pressBack()
        waitFor(hasText("Lịch sử định giá"))
    }

    private fun openTheSheet() {
        composeRule.onNode(hasText("Cập nhật giá") and hasClickAction()).performClick()
        waitFor(hasText("Lưu giá mới"))
    }

    private fun typePrice(price: String) =
        composeRule.onNode(hasSetTextAction() and hasText("Giá 1 cổ phiếu")).performTextReplacement(price)

    @Test
    fun aNewPriceBecomesTheValueOnTheDetailTheListAndThePlatform() {
        checkTheMenu(offersDelete = true)
        openTheSheet()
        typePrice("90000")
        composeRule.onNodeWithText("Lưu giá mới").performScrollTo().performClick()

        waitFor(hasText("Đã lưu giá trị 90.000.000\u00A0₫ ngày ${AssetFormat.date(today)}"))
        composeRule.onNodeWithText("Lưu giá mới").assertDoesNotExist()
        waitFor(hasText("1.000 cổ phiếu × 90.000\u00A0₫ · định giá ${AssetFormat.date(today)} · nhập tay"))
        runBlocking { assertEquals(2, assets.observeValuations("fpt").first().size) }

        // A2: with history the asset can only be stopped, so "Xoá" leaves the menu.
        checkTheMenu(offersDelete = false)

        pressBack()
        waitFor(hasText("90.000.000\u00A0₫"))
        composeRule.onNodeWithText("Nền tảng").performClick()
        waitFor(hasText("TCBS") and hasText("90.000.000\u00A0₫"), unmerged = false)
    }

    @Test
    fun closingTheSheetAfterTypingAsksBeforeDiscarding() {
        openTheSheet()
        typePrice("1")

        composeRule.onNodeWithText("Lưu giá mới").performTouchInput { swipeDown() }

        waitFor(hasText("Bỏ thay đổi?"))
        composeRule.onNodeWithText("Bỏ").performClick()
        waitFor(hasText("Lịch sử định giá"))
        composeRule.onNodeWithText("Lưu giá mới").assertDoesNotExist()
        runBlocking { assertEquals(1, assets.observeValuations("fpt").first().size) }
    }

    @Test
    fun aNewQuantityBecomesTheQuantityAndTheAverageCostOnTheDetail() {
        runBlocking {
            assets.update(storedAsset("fpt", "FPT", platformId = "tcbs").copy(costBasis = BigDecimal("90000000")))
        }
        // FPT is in the portfolio, so its average cost sits in "Lãi / lỗ" (S-208 of F-106).
        waitFor(hasText("90.000\u00A0₫ / cổ phiếu"))
        openTheSheet()
        composeRule.onNode(hasSetTextAction() and hasText("Số lượng")).performTextReplacement("1500")
        composeRule.onNodeWithText("Lưu giá mới").performScrollTo().performClick()

        waitFor(hasText("Đã lưu giá trị 127.500.000\u00A0₫ ngày ${AssetFormat.date(today)}"))
        waitFor(hasText("1.500 cổ phiếu"))
        waitFor(hasText("60.000\u00A0₫ / cổ phiếu"))
        runBlocking {
            assertEquals(
                BigDecimal("1500"),
                assets
                    .observeById("fpt")
                    .first()
                    ?.current
                    ?.quantity,
            )
        }
    }
}
