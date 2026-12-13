package com.aha.wealth.presentation.asset.category.form

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.aha.wealth.core.designsystem.AhaTheme
import com.aha.wealth.core.designsystem.MaskedAmount
import com.aha.wealth.domain.asset.AssetCategoryStatus
import com.aha.wealth.domain.asset.CategoryError
import com.aha.wealth.domain.asset.ValuationMethod
import com.aha.wealth.testing.AmountsVisible
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class CategoryFormScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val calls = mutableListOf<String>()

    private fun show(state: CategoryFormUiState = CategoryFormUiState()) {
        composeRule.setContent {
            AhaTheme {
                CategoryFormScreen(
                    state = state,
                    onNameChange = { calls += "name:$it" },
                    onMethodChange = { calls += "method:$it" },
                    onSave = { calls += "save" },
                    onBack = { calls += "back" },
                    onConfirmDiscard = { calls += "discard" },
                    onDismissDiscard = { calls += "keep" },
                    onCountsAsInvestmentChange = { calls += "invest:$it" },
                )
            }
        }
    }

    private fun nameField() = composeRule.onNode(hasSetTextAction() and hasText("Tên nhóm"))

    @Test
    fun theInvestmentSwitchIsOnForANewGroupAndTurnsOff() {
        show()

        composeRule
            .onNodeWithText(
                "Tắt cho tiền mặt, tài khoản thanh toán, ví. Dùng để phân loại nạp / rút.",
            ).assertIsDisplayed()
        composeRule.onNode(hasText("Tính vào phần đầu tư") and isToggleable()).assertIsOn().performClick()

        assertEquals(listOf("invest:false"), calls)
    }

    @Test
    fun aGroupOutOfTheInvestedMoneyShowsTheSwitchOff() {
        show(CategoryFormUiState(countsAsInvestment = false))

        composeRule.onNode(hasText("Tính vào phần đầu tư") and isToggleable()).assertIsOff()
    }

    @Test
    fun aNewGroupShowsItsFieldsHintAndCounter() {
        show()

        composeRule.onNodeWithText("Nhóm mới").assertIsDisplayed()
        composeRule.onNodeWithText("0/30").assertIsDisplayed()
        composeRule.onNodeWithText("Cách định giá mặc định").assertIsDisplayed()
        composeRule.onNodeWithText("Tổng giá trị").assertIsSelected()
        composeRule.onNodeWithText("Áp dụng khi thêm tài sản mới vào nhóm.").assertIsDisplayed()
        composeRule.onNodeWithText("Lưu").assertIsDisplayed()

        nameField().performClick()
        composeRule.onNodeWithText("Ví dụ: Tiền điện tử").assertIsDisplayed()
    }

    @Test
    fun typingChoosingAndSavingReachTheCallbacks() {
        show()

        nameField().performTextInput("Tiền điện tử")
        composeRule.onNodeWithText("Số lượng × giá").performClick()
        composeRule.onNodeWithText("Lưu").performClick()
        composeRule.onNodeWithContentDescription("Đóng").performClick()

        assertEquals(listOf("name:Tiền điện tử", "method:${ValuationMethod.QUANTITY_PRICE}", "save", "back"), calls)
    }

    @Test
    fun theCounterFollowsTheName() {
        show(CategoryFormUiState(name = "Tiền điện tử"))

        composeRule.onNodeWithText("12/30").assertIsDisplayed()
    }

    @Test
    fun eachNameErrorShowsItsMessage() {
        var state by mutableStateOf(CategoryFormUiState())
        composeRule.setContent {
            AhaTheme {
                CategoryFormScreen(state, {}, {}, {}, {}, {}, {})
            }
        }

        listOf(
            CategoryError.NameEmpty to "Nhập tên nhóm",
            CategoryError.NameTooLong to "Tên tối đa 30 ký tự",
            CategoryError.NameTaken to "Đã có nhóm tên này",
            CategoryError.NameArchived("c1", "Bảo hiểm") to "Nhóm «Bảo hiểm» đang được lưu trữ",
        ).forEach { (error, message) ->
            composeRule.runOnIdle { state = CategoryFormUiState(name = "x", nameError = error) }
            composeRule.onNodeWithText(message).assertIsDisplayed()
        }
    }

    @Test
    fun leavingWithChangesAsksToDiscard() {
        show(CategoryFormUiState(name = "x", showDiscardDialog = true))

        composeRule.onNodeWithText("Bỏ thay đổi?").assertIsDisplayed()
        composeRule.onNodeWithText("Tiếp tục sửa").performClick()
        composeRule.onNodeWithText("Bỏ").performClick()

        assertEquals(listOf("keep", "discard"), calls)
    }

    @Test
    fun editingShowsItsOwnTitle() {
        show(CategoryFormUiState(name = "Tiền điện tử", isEditing = true))

        composeRule.onNodeWithText("Sửa nhóm").assertIsDisplayed()
        composeRule.onNodeWithText("Nhóm mới").assertDoesNotExist()
    }

    private val lifecycle =
        CategoryLifecycleActions(
            onArchive = { calls += "archive" },
            onRestore = { calls += "restore" },
            onDelete = { calls += "delete" },
            onConfirmArchive = { calls += "confirm-archive" },
            onConfirmDelete = { calls += "confirm-delete" },
            onDismissDialog = { calls += "dismiss" },
            onRestoreArchived = { calls += "restore-archived" },
            onConfirmRecalculate = { calls += "recalculate" },
        )

    private fun showEditing(state: CategoryFormUiState) {
        composeRule.setContent {
            AhaTheme {
                CategoryFormScreen(
                    state = state,
                    onNameChange = {},
                    onMethodChange = {},
                    onSave = {},
                    onBack = {},
                    onConfirmDiscard = {},
                    onDismissDiscard = {},
                    lifecycle = lifecycle,
                )
            }
        }
    }

    private val editingCrypto =
        CategoryFormUiState(name = "Crypto", initialName = "Crypto", isEditing = true, canDelete = true)

    @Test
    fun anActiveGroupOffersArchiveAndDeleteWhenAllowed() {
        showEditing(editingCrypto)

        composeRule.onNodeWithText("Đã lưu trữ.").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Thêm lựa chọn").performClick()
        composeRule.onNodeWithText("Khôi phục").assertDoesNotExist()
        composeRule.onNodeWithText("Xoá").assertIsDisplayed()
        composeRule.onNodeWithText("Lưu trữ").performClick()

        assertEquals(listOf("archive"), calls)
    }

    @Test
    fun anArchivedGroupShowsTheBannerAndOffersRestoreButNoDeleteAfterAssets() {
        showEditing(editingCrypto.copy(status = AssetCategoryStatus.ARCHIVED, canDelete = false))

        composeRule.onNodeWithText("Đã lưu trữ.").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Thêm lựa chọn").performClick()
        composeRule.onNodeWithText("Xoá").assertDoesNotExist()
        composeRule.onNodeWithText("Lưu trữ").assertDoesNotExist()
        composeRule.onNodeWithText("Khôi phục").performClick()

        assertEquals(listOf("restore"), calls)
    }

    @Test
    fun aNewGroupHasNoMenu() {
        showEditing(CategoryFormUiState())

        composeRule.onNodeWithContentDescription("Thêm lựa chọn").assertDoesNotExist()
    }

    @Test
    fun archivingAsksFirstWithTheStoredName() {
        showEditing(editingCrypto.copy(name = "Crypto mới", dialog = CategoryFormDialog.ConfirmArchive))

        composeRule.onNodeWithText("Lưu trữ «Crypto»?").assertIsDisplayed()
        composeRule
            .onNodeWithText("Nhóm sẽ ẩn khỏi danh sách chọn, tài sản đã ngừng trong nhóm vẫn giữ tên nhóm.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Huỷ").performClick()
        composeRule.onNodeWithText("Lưu trữ").performClick()

        assertEquals(listOf("dismiss", "confirm-archive"), calls)
    }

    @Test
    fun deletingAsksFirst() {
        showEditing(editingCrypto.copy(dialog = CategoryFormDialog.ConfirmDelete))

        composeRule.onNodeWithText("Xoá vĩnh viễn «Crypto»?").assertIsDisplayed()
        composeRule.onNodeWithText("Xoá").performClick()

        assertEquals(listOf("confirm-delete"), calls)
    }

    @Test
    fun trackedAssetsBlockArchivingWithTheirCount() {
        showEditing(editingCrypto.copy(dialog = CategoryFormDialog.ArchiveBlocked(1)))

        composeRule
            .onNodeWithText(
                "Còn 1 tài sản đang theo dõi. Hãy chuyển chúng sang nhóm khác hoặc ngừng theo dõi trước.",
            ).assertIsDisplayed()
        composeRule.onNodeWithText("Đã hiểu").performClick()

        assertEquals(listOf("dismiss"), calls)
    }

    @Test
    fun theArchivedNamesakeErrorOffersToRestoreIt() {
        showEditing(CategoryFormUiState(name = "crypto", nameError = CategoryError.NameArchived("c1", "Crypto")))

        composeRule.onNodeWithText("Nhóm «Crypto» đang được lưu trữ").assertIsDisplayed()
        composeRule.onNodeWithText("Khôi phục").performClick()

        assertEquals(listOf("restore-archived"), calls)
    }

    private val realEstate =
        CategoryFormUiState(
            isEditing = true,
            isDefault = true,
            categoryId = "real_estate",
            method = ValuationMethod.TOTAL_VALUE,
            countsAsInvestment = false,
            initialCountsAsInvestment = false,
        )

    @Test
    fun aDefaultGroupShowsItsNameAndMethodReadOnlyAndOnlyTheSwitchChanges() {
        show(realEstate)

        composeRule.onNodeWithText("Sửa nhóm").assertIsDisplayed()
        composeRule.onNodeWithText("Bất động sản").assertIsDisplayed()
        composeRule.onNodeWithText("Tổng giá trị").assertIsDisplayed()
        composeRule.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        composeRule.onNode(hasText("Tính vào phần đầu tư") and isToggleable()).assertIsOff().performClick()
        composeRule.onNodeWithText("Lưu").performClick()

        assertEquals(listOf("invest:true", "save"), calls)
    }

    @Test
    fun aDefaultGroupHasNoArchiveOrDeleteMenu() {
        show(realEstate.copy(canDelete = false))

        composeRule.onNodeWithContentDescription("Thêm lựa chọn").assertDoesNotExist()
    }

    // ---- S-207 ----

    private fun showRecalculate(
        dialog: CategoryFormDialog.ConfirmRecalculate,
        visible: Boolean = true,
    ) {
        val state = realEstate.copy(countsAsInvestment = dialog.turningOn, dialog = dialog)
        composeRule.setContent {
            val content = @androidx.compose.runtime.Composable {
                CategoryFormScreen(
                    state = state,
                    onNameChange = {},
                    onMethodChange = {},
                    onSave = {},
                    onBack = {},
                    onConfirmDiscard = {},
                    onDismissDiscard = {},
                    lifecycle = lifecycle,
                )
            }
            if (visible) AmountsVisible { content() } else AhaTheme { content() }
        }
    }

    private val turnOn = CategoryFormDialog.ConfirmRecalculate(1, BigDecimal("2500000000"), turningOn = true)

    @Test
    fun turningOnNamesTheGroupItsTrackedAssetsAndTheirTotalThenWarnsAboutEveryPeriod() {
        showRecalculate(turnOn)

        composeRule.onNodeWithText("Tính lại số liệu đầu tư?").assertIsDisplayed()
        composeRule
            .onNodeWithText("Nhóm \"Bất động sản\" có 1 tài sản đang theo dõi (2.500.000.000\u00A0₫).")
            .assertIsDisplayed()
        composeRule
            .onNodeWithText(
                "Bật công tắc thì nhóm này được tính vào phần đầu tư cho mọi kỳ, kể cả quá khứ: " +
                    "số \"Đầu tư kiếm được\", nạp / rút của các kỳ trước đều đổi theo.",
            ).assertIsDisplayed()
        composeRule.onNodeWithText("Huỷ").assertIsDisplayed()
        composeRule.onNodeWithText("Bật và tính lại").assertIsDisplayed()
    }

    @Test
    fun turningOffSaysSoAndOffersToTurnOffAndRecalculate() {
        showRecalculate(turnOn.copy(turningOn = false))

        composeRule
            .onNodeWithText(
                "Tắt công tắc thì nhóm này không còn được tính vào phần đầu tư cho mọi kỳ, kể cả quá khứ: " +
                    "số \"Đầu tư kiếm được\", nạp / rút của các kỳ trước đều đổi theo.",
            ).assertIsDisplayed()
        composeRule.onNodeWithText("Tắt và tính lại").performClick()

        assertEquals(listOf("recalculate"), calls)
    }

    @Test
    fun aGroupWithOnlyStoppedAssetsLeavesOutTheFirstSentence() {
        showRecalculate(turnOn.copy(trackedCount = 0, trackedTotal = BigDecimal.ZERO))

        composeRule.onNodeWithText("Nhóm \"Bất động sản\"", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Bật công tắc thì", substring = true).assertIsDisplayed()
    }

    @Test
    fun cancelLeavesTheDialogAndConfirmRecalculates() {
        showRecalculate(turnOn)

        composeRule.onNodeWithText("Huỷ").performClick()
        composeRule.onNodeWithText("Bật và tính lại").performClick()

        assertEquals(listOf("dismiss", "recalculate"), calls)
    }

    @Test
    fun hiddenAmountsMaskTheTotal() {
        showRecalculate(turnOn, visible = false)

        composeRule
            .onNodeWithText("Nhóm \"Bất động sản\" có 1 tài sản đang theo dõi (${MaskedAmount.TEXT}).")
            .assertIsDisplayed()
        composeRule.onNodeWithText("2.500.000.000", substring = true).assertDoesNotExist()
    }
}
