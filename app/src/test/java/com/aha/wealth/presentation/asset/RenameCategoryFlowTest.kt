package com.aha.wealth.presentation.asset

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.aha.wealth.MainActivity
import com.aha.wealth.domain.asset.AssetCategoryRepository
import com.aha.wealth.domain.asset.AssetRepository
import com.aha.wealth.domain.asset.AssetUnit
import com.aha.wealth.domain.asset.Valuation
import com.aha.wealth.domain.asset.ValuationSource
import com.aha.wealth.domain.asset.customCategory
import com.aha.wealth.domain.asset.storedAsset
import com.aha.wealth.domain.asset.testPlatform
import com.aha.wealth.domain.asset.testToday
import com.aha.wealth.domain.platform.PlatformRepository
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
import javax.inject.Inject

/** F-004 G4: a renamed group reads the new name everywhere. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class RenameCategoryFlowTest {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Inject lateinit var categories: AssetCategoryRepository

    @Inject lateinit var assets: AssetRepository

    @Inject lateinit var platforms: PlatformRepository

    private val tabRole = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    @Before
    fun addBitcoinInItsGroup() {
        hiltRule.inject()
        runBlocking {
            platforms.insert(testPlatform("vcb", "Vietcombank"))
            categories.insert(customCategory("c1", "Tiền điện tử").copy(createdAt = 1L, updatedAt = 1L))
            assets.create(
                storedAsset("btc", "Bitcoin").copy(categoryId = "c1", unit = AssetUnit.UNIT),
                Valuation(
                    "v",
                    "btc",
                    testToday,
                    BigDecimal("2"),
                    BigDecimal("1000000"),
                    BigDecimal("2000000"),
                    "VND",
                    ValuationSource.MANUAL,
                    1L,
                ),
            )
        }
        composeRule.onNode(hasText("Tài sản") and isSelectable() and tabRole).performClick()
        waitFor(hasText("Tiền điện tử · 1"))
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
    fun theNewNameReachesTheGroupListThePickerTheAssetListTheDetailAndThePlatformList() {
        composeRule.onNodeWithContentDescription("Thêm tài sản").performClick()
        waitFor(hasText("Chọn loại tài sản"))
        composeRule.onNodeWithText("Quản lý nhóm").performClick()
        waitFor(hasText("1 tài sản · Tổng giá trị · Tính vào phần đầu tư"))
        composeRule.onNodeWithText("Tiền điện tử", useUnmergedTree = true).performClick()

        // The title shows before the stored group loads; wait for the filled name field.
        waitFor(hasSetTextAction() and hasText("Tiền điện tử"), unmerged = false)
        composeRule.onNode(hasSetTextAction() and hasText("Tiền điện tử")).performTextReplacement("Crypto")
        composeRule.onNodeWithText("Lưu").performClick()

        waitFor(hasText("Nhóm tài sản"))
        waitFor(hasText("Crypto"))
        pressBack()
        waitFor(hasText("Chọn loại tài sản"))
        composeRule.onNodeWithText("Crypto", useUnmergedTree = true).assertExists()
        pressBack()

        waitFor(hasText("Crypto · 1"))
        composeRule.onNodeWithText("Bitcoin", useUnmergedTree = true).performClick()
        waitFor(hasText("Crypto · Vietcombank"))
        pressBack()

        waitFor(hasText("Crypto · 1"))
        composeRule.onNodeWithText("Nền tảng").performClick()
        waitFor(hasText("1 tài sản · Crypto"))
    }
}
