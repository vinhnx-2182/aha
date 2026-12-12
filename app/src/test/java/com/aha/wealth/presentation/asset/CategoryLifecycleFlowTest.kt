package com.aha.wealth.presentation.asset

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.aha.wealth.MainActivity
import com.aha.wealth.domain.asset.AssetCategoryRepository
import com.aha.wealth.domain.asset.AssetRepository
import com.aha.wealth.domain.asset.AssetStatus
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

/** F-004 G3, G5–G7 from the group list. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class CategoryLifecycleFlowTest {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Inject lateinit var categories: AssetCategoryRepository

    @Inject lateinit var assets: AssetRepository

    @Inject lateinit var platforms: PlatformRepository

    private val tabRole = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    @Before
    fun inject() {
        hiltRule.inject()
        runBlocking {
            platforms.insert(testPlatform("vcb", "Vietcombank"))
            categories.insert(customCategory("c1", "Crypto").copy(createdAt = 1L, updatedAt = 1L))
        }
    }

    private fun addBitcoin(status: AssetStatus) =
        runBlocking {
            assets.create(
                storedAsset("btc", "Bitcoin", status = status).copy(categoryId = "c1", unit = AssetUnit.UNIT),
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

    private fun waitFor(
        matcher: SemanticsMatcher,
        unmerged: Boolean = true,
    ) = composeRule.waitUntil(timeoutMillis = 5_000) {
        composeRule.onAllNodes(matcher, useUnmergedTree = unmerged).fetchSemanticsNodes().isNotEmpty()
    }

    private fun exists(matcher: SemanticsMatcher) =
        composeRule.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun pressBack() {
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
    }

    private fun openCrypto() {
        composeRule.onNode(hasText("Tài sản") and isSelectable() and tabRole).performClick()
        waitFor(hasText("Thêm tài sản đầu tiên") or hasContentDescription("Thêm tài sản"))
        if (exists(hasContentDescription("Thêm tài sản"))) {
            composeRule.onNodeWithContentDescription("Thêm tài sản").performClick()
        } else {
            composeRule.onNode(hasText("Thêm tài sản đầu tiên"), useUnmergedTree = true).performClick()
        }
        waitFor(hasText("Chọn loại tài sản"))
        composeRule.onNodeWithText("Quản lý nhóm").performClick()
        waitFor(hasText("Crypto"))
        composeRule.onNodeWithText("Crypto", useUnmergedTree = true).performClick()
        // The menu depends on the stored group, which loads after the title shows.
        waitFor(hasSetTextAction() and hasText("Crypto"), unmerged = false)
    }

    private fun menu() = composeRule.onNodeWithContentDescription("Thêm lựa chọn").performClick()

    @Test
    fun aTrackedAssetBlocksArchivingWithItsCount() {
        addBitcoin(AssetStatus.TRACKED)
        openCrypto()

        menu()
        composeRule.onNodeWithText("Xoá").assertDoesNotExist()
        composeRule.onNodeWithText("Lưu trữ").performClick()

        waitFor(hasText("Còn 1 tài sản đang theo dõi. Hãy chuyển chúng sang nhóm khác hoặc ngừng theo dõi trước."))
        composeRule.onNodeWithText("Đã hiểu").performClick()
        composeRule.onNodeWithText("Sửa nhóm").assertExists()
    }

    @Test
    fun aGroupWithOnlyAStoppedAssetIsArchivedAndItsNameRestoresIt() {
        addBitcoin(AssetStatus.STOPPED)
        openCrypto()

        menu()
        composeRule.onNodeWithText("Xoá").assertDoesNotExist()
        composeRule.onNodeWithText("Lưu trữ").performClick()
        waitFor(hasText("Lưu trữ «Crypto»?"))
        composeRule.onNodeWithText("Lưu trữ").performClick()

        waitFor(hasText("Đã lưu trữ (1)"))
        composeRule.onNodeWithText("Nhóm mới").performClick()
        waitFor(hasSetTextAction() and hasText("Tên nhóm"), unmerged = false)
        composeRule.onNode(hasSetTextAction() and hasText("Tên nhóm")).performTextInput("crypto")
        composeRule.onNodeWithText("Lưu").performClick()
        waitFor(hasText("Nhóm «Crypto» đang được lưu trữ"))
        composeRule.onNodeWithText("Khôi phục").performClick()

        waitFor(hasText("0 tài sản · Tổng giá trị · Tính vào phần đầu tư"))
        composeRule.onNodeWithText("Đã lưu trữ (1)").assertDoesNotExist()
    }

    @Test
    fun aGroupThatNeverHeldAnAssetIsDeletedFromTheListAndThePicker() {
        openCrypto()

        menu()
        composeRule.onNodeWithText("Xoá").performClick()
        waitFor(hasText("Xoá vĩnh viễn «Crypto»?"))
        composeRule.onNodeWithText("Xoá").performClick()

        waitFor(hasText("Chưa có nhóm nào của bạn"))
        pressBack()
        waitFor(hasText("Chọn loại tài sản"))
        composeRule.onNodeWithText("Crypto", useUnmergedTree = true).assertDoesNotExist()
    }
}
