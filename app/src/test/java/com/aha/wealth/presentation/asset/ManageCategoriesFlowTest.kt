package com.aha.wealth.presentation.asset

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.aha.wealth.MainActivity
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** F-004 S8: the owner's groups, reached from the group picker. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class ManageCategoriesFlowTest {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val tabRole = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    @Before
    fun openTheGroupList() {
        hiltRule.inject()
        composeRule.onNode(hasText("Tài sản") and isSelectable() and tabRole).performClick()
        waitFor(hasText("Thêm tài sản đầu tiên"))
        composeRule.onNode(hasText("Thêm tài sản đầu tiên"), useUnmergedTree = true).performClick()
        waitFor(hasText("Chọn loại tài sản"))
        composeRule.onNodeWithText("Quản lý nhóm").performClick()
        waitFor(hasText("Nhóm tài sản"))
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
    fun aGroupCreatedFromTheEmptyListComesBackToTheList() {
        waitFor(hasText("Chưa có nhóm nào của bạn"))
        composeRule.onNodeWithText("Tạo nhóm").performClick()
        waitFor(hasSetTextAction() and hasText("Tên nhóm"), unmerged = false)
        composeRule.onNode(hasSetTextAction() and hasText("Tên nhóm")).performTextInput("Bảo hiểm")
        composeRule.onNodeWithText("Lưu").performClick()

        waitFor(hasText("0 tài sản · Tổng giá trị · Tính vào phần đầu tư"))
        composeRule.onNodeWithText("Bảo hiểm", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("Chưa có nhóm nào của bạn").assertDoesNotExist()

        pressBack()

        waitFor(hasText("Chọn loại tài sản"))
        composeRule.onNodeWithText("Bảo hiểm", useUnmergedTree = true).assertExists()
    }
}
