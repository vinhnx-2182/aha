package com.aha.wealth.presentation.settings

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.aha.wealth.core.designsystem.AhaTheme
import com.aha.wealth.core.designsystem.AmountVisibility
import com.aha.wealth.core.designsystem.LocalAmountVisibility
import com.aha.wealth.domain.backup.AutoBackupPeriod
import com.aha.wealth.domain.lock.AutoLock
import com.aha.wealth.domain.settings.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class SettingsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val calls = mutableListOf<String>()

    private fun show(
        visibility: AmountVisibility = AmountVisibility.VISIBLE,
        pinChanged: Boolean = false,
        promptSaved: Boolean = false,
        promptPercent: BigDecimal = BigDecimal("2"),
        lastBackupDate: LocalDate? = null,
        autoBackupPeriod: AutoBackupPeriod = AutoBackupPeriod.OFF,
        themeMode: ThemeMode = ThemeMode.SYSTEM,
        reminder: ReminderRow = ReminderRow(days = 30, notificationsAllowed = true),
        security: SecuritySettings =
            SecuritySettings(FingerprintRow.Hidden, fingerprintOn = false, AutoLock.ONE_MINUTE),
    ) {
        composeRule.setContent {
            AhaTheme {
                CompositionLocalProvider(LocalAmountVisibility provides visibility) {
                    SettingsScreen(
                        versionName = "0.1.0",
                        databaseVersion = 5,
                        onBack = { calls += "back" },
                        onOpenStaleThresholds = { calls += "thresholds" },
                        onOpenCategories = { calls += "categories" },
                        onOpenChangePin = { calls += "change-pin" },
                        onOpenBackup = { calls += "backup" },
                        lastBackupDate = lastBackupDate,
                        autoBackupPeriod = autoBackupPeriod,
                        onOpenAutoBackup = { calls += "auto-backup" },
                        onOpenImportCsv = { calls += "import-csv" },
                        onExportCsv = { calls += "export-csv" },
                        reminder = reminder,
                        onReminderDaysChange = { calls += "reminder:$it" },
                        onOpenNotificationSettings = { calls += "notification-settings" },
                        pinChanged = pinChanged,
                        onPinChangedShown = { calls += "pin-changed-shown" },
                        cashFlowPromptPercent = promptPercent,
                        onOpenCashFlowPrompt = { calls += "cash-flow-prompt" },
                        promptSaved = promptSaved,
                        onPromptSavedShown = { calls += "prompt-saved-shown" },
                        security = security,
                        onFingerprintChange = { calls += "fingerprint:$it" },
                        onAutoLockChange = { calls += "auto-lock:${it.name}" },
                        onLockChange = { calls += "lock:$it" },
                        onHideAmounts = { calls += "hide:$it" },
                        themeMode = themeMode,
                        onThemeModeChange = { calls += "theme:${it.key}" },
                    )
                }
            }
        }
    }

    private fun top(text: String) =
        composeRule
            .onNodeWithText(text, useUnmergedTree = true)
            .fetchSemanticsNode()
            // Not clipped by the scrolling viewport, so rows below the fold keep their place.
            .positionInRoot.y

    @Test
    fun theDisplayDataAndAboutGroupsComeInOrderWithTheirRowsAndValues() {
        show()

        composeRule.onNodeWithText("Cài đặt").assertIsDisplayed()
        val order =
            listOf(
                "Hiển thị",
                "Ẩn số tiền",
                "Giao diện",
                "Bảo mật",
                "Đổi mã PIN",
                "Tự khoá sau",
                "Nhắc nhở",
                "Nhắc cập nhật",
                "Dữ liệu",
                "Sao lưu và khôi phục",
                "Sao lưu tự động",
                "Nhập tài sản từ CSV",
                "Xuất dữ liệu ra CSV",
                "Ngưỡng số liệu cũ",
                "Nhóm tài sản",
                "Hỏi tiền vào, ra",
                "Giới thiệu",
                "Phiên bản",
                "Cấu trúc dữ liệu",
            )
        assertEquals(order, order.sortedBy { top(it) })
        composeRule.onNode(hasText("Phiên bản") and hasText("0.1.0")).performScrollTo().assertIsDisplayed()
        composeRule.onNode(hasText("Cấu trúc dữ liệu") and hasText("v5")).performScrollTo().assertIsDisplayed()
        composeRule
            .onNodeWithText(
                "Dữ liệu chỉ nằm trên máy này. Aha dùng được khi không có mạng và không gửi số liệu của bạn đi đâu.",
            ).performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun noCurrencyLanguageOrFormatRow() {
        show()

        listOf("Tiền tệ", "Tỷ giá", "Ngôn ngữ", "Định dạng").forEach {
            composeRule.onNodeWithText(it, substring = true).assertDoesNotExist()
        }
    }

    private fun assertThemeRowShows(
        mode: ThemeMode,
        label: String,
    ) {
        show(themeMode = mode)
        composeRule.onNode(hasClickAction() and hasText("Giao diện") and hasText(label)).assertIsDisplayed()
        assertEquals(true, top("Ẩn số tiền") < top("Giao diện") && top("Giao diện") < top("Bảo mật"))
    }

    @Test
    fun theThemeRowSitsUnderHideAmountsAndShowsFollowSystemByDefault() =
        assertThemeRowShows(ThemeMode.SYSTEM, "Theo hệ thống")

    @Test
    fun theThemeRowShowsLight() = assertThemeRowShows(ThemeMode.LIGHT, "Sáng")

    @Test
    fun theThemeRowShowsDark() = assertThemeRowShows(ThemeMode.DARK, "Tối")

    @Test
    fun theThemeDialogStartsOnTheSavedModeAndSavesTheChosenOne() {
        show(themeMode = ThemeMode.LIGHT)
        composeRule.onNode(hasClickAction() and hasText("Giao diện")).performClick()

        composeRule.onNode(isSelectable() and hasText("Sáng")).assertIsSelected()
        composeRule.onNode(isSelectable() and hasText("Theo hệ thống")).assertIsNotSelected()
        composeRule.onNode(isSelectable() and hasText("Tối")).assertIsNotSelected()

        composeRule.onNode(isSelectable() and hasText("Tối")).performClick()
        assertEquals(emptyList<String>(), calls)
        composeRule.onNodeWithText("Lưu").performClick()

        assertEquals(listOf("theme:dark"), calls)
        composeRule.onNodeWithText("Lưu").assertDoesNotExist()
    }

    @Test
    fun cancellingTheThemeDialogChangesNothing() {
        show(themeMode = ThemeMode.SYSTEM)
        composeRule.onNode(hasClickAction() and hasText("Giao diện")).performClick()
        composeRule.onNode(isSelectable() and hasText("Tối")).performClick()

        composeRule.onNodeWithText("Huỷ").performClick()

        assertEquals(emptyList<String>(), calls)
        composeRule.onNodeWithText("Lưu").assertDoesNotExist()
    }

    @Test
    fun theReminderRowShowsItsDaysOrOff() {
        show(reminder = ReminderRow(days = 45, notificationsAllowed = true))
        composeRule.onNode(hasClickAction() and hasText("Nhắc cập nhật") and hasText("Sau 45 ngày")).assertIsDisplayed()
        composeRule.onNodeWithText("Chưa cho phép thông báo").assertDoesNotExist()
    }

    @Test
    fun theReminderRowSaysOffWhenItIsOff() {
        show(reminder = ReminderRow(days = 0, notificationsAllowed = false))

        composeRule.onNode(hasClickAction() and hasText("Nhắc cập nhật") and hasText("Tắt")).assertIsDisplayed()
        // Off needs no permission, so there is nothing to warn about.
        composeRule.onNodeWithText("Chưa cho phép thông báo").assertDoesNotExist()
    }

    @Test
    fun anOnReminderWithoutPermissionWarnsOnTheRow() {
        show(reminder = ReminderRow(days = 30, notificationsAllowed = false))

        composeRule.onNode(hasText("Nhắc cập nhật") and hasText("Chưa cho phép thông báo")).assertIsDisplayed()
    }

    @Test
    fun theReminderDialogOffersTheChoicesAndSavesThePickedOne() {
        show()

        composeRule.onNode(hasClickAction() and hasText("Nhắc cập nhật")).performClick()
        composeRule.onNodeWithText("Aha nhắc khi đã quá số ngày này mà bạn chưa cập nhật nhanh.").assertIsDisplayed()
        listOf(
            "14 ngày",
            "30 ngày",
            "45 ngày",
            "60 ngày",
        ).forEach { composeRule.onNodeWithText(it).assertIsDisplayed() }
        composeRule.onNode(hasText("Tắt") and isSelectable()).assertIsDisplayed()
        composeRule.onNodeWithText("45 ngày").performClick()
        composeRule.onNodeWithText("Lưu").performClick()

        assertEquals(listOf("reminder:45"), calls)
        composeRule.onNodeWithText("45 ngày").assertDoesNotExist()
    }

    @Test
    fun cancellingTheReminderDialogSavesNothing() {
        show()

        composeRule.onNode(hasClickAction() and hasText("Nhắc cập nhật")).performClick()
        composeRule.onNodeWithText("60 ngày").performClick()
        composeRule.onNodeWithText("Huỷ").performClick()

        assertEquals(emptyList<String>(), calls)
        composeRule.onNodeWithText("60 ngày").assertDoesNotExist()
    }

    @Test
    fun withoutPermissionTheDialogWarnsAndOpensTheNotificationSettingsUnlessOffIsPicked() {
        show(reminder = ReminderRow(days = 30, notificationsAllowed = false))

        composeRule.onNode(hasClickAction() and hasText("Nhắc cập nhật")).performClick()
        composeRule.onNodeWithText("Thông báo của Aha đang bị tắt.").assertIsDisplayed()
        composeRule.onNodeWithText("Mở cài đặt thông báo").performClick()
        assertEquals(listOf("notification-settings"), calls)

        composeRule.onNode(hasText("Tắt") and isSelectable()).performClick()
        composeRule.onNodeWithText("Thông báo của Aha đang bị tắt.").assertDoesNotExist()
        composeRule.onNodeWithText("Mở cài đặt thông báo").assertDoesNotExist()
    }

    @Test
    fun theRowsOpenTheirScreensAndBackLeaves() {
        show()

        composeRule.onNode(hasClickAction() and hasText("Ngưỡng số liệu cũ")).performScrollTo().performClick()
        composeRule.onNode(hasClickAction() and hasText("Nhóm tài sản")).performScrollTo().performClick()
        composeRule.onNode(hasClickAction() and hasText("Nhập tài sản từ CSV")).performScrollTo().performClick()
        composeRule.onNode(hasClickAction() and hasText("Xuất dữ liệu ra CSV")).performScrollTo().performClick()
        composeRule.onNodeWithContentDescription("Quay lại").performClick()

        assertEquals(listOf("thresholds", "categories", "import-csv", "export-csv", "back"), calls)
    }

    @Test
    fun theBackupRowShowsTheLastBackupDateAndOpensTheBackupScreen() {
        show(lastBackupDate = LocalDate.of(2026, 12, 8))

        composeRule.onNode(hasText("Sao lưu và khôi phục") and hasText("Lần gần nhất 08/12/2026")).assertIsDisplayed()
        composeRule.onNode(hasClickAction() and hasText("Sao lưu và khôi phục")).performClick()

        assertEquals(listOf("backup"), calls)
    }

    @Test
    fun theAutomaticBackupRowShowsItsPeriodAndOpensItsScreen() {
        show(autoBackupPeriod = AutoBackupPeriod.WEEKLY)

        composeRule.onNode(hasText("Sao lưu tự động") and hasText("Hằng tuần")).assertIsDisplayed()
        composeRule.onNode(hasClickAction() and hasText("Sao lưu tự động")).performClick()

        assertEquals(listOf("auto-backup"), calls)
    }

    @Test
    fun theAutomaticBackupRowSaysOffWhenItIsOff() {
        show(autoBackupPeriod = AutoBackupPeriod.OFF)

        composeRule.onNode(hasText("Sao lưu tự động") and hasText("Tắt")).assertIsDisplayed()
    }

    @Test
    fun theBackupRowSaysSoWhenThereWasNoBackupYet() {
        show(lastBackupDate = null)

        composeRule.onNode(hasText("Sao lưu và khôi phục") and hasText("Chưa sao lưu lần nào")).assertIsDisplayed()
    }

    @Test
    fun theHideAmountsSwitchFollowsTheOneSettingAndChangesIt() {
        show(AmountVisibility.VISIBLE)

        composeRule
            .onNodeWithText("Che mọi số tiền bằng ••••••. Đổi nhanh bằng nút con mắt ở Tổng quan.", substring = true)
            .assertIsDisplayed()
        composeRule.onNode(isToggleable() and hasText("Ẩn số tiền")).assertIsOff().performClick()

        assertEquals(listOf("hide:true"), calls)
    }

    @Test
    fun whileAmountsAreHiddenTheSwitchIsOnAndTurnsItOff() {
        show(AmountVisibility.HIDDEN)

        composeRule.onNode(isToggleable() and hasText("Ẩn số tiền")).assertIsOn().performClick()

        assertEquals(listOf("hide:false"), calls)
    }

    @Test
    fun theChangePinRowOpensTheChangePinScreen() {
        show()

        composeRule.onNode(hasClickAction() and hasText("Đổi mã PIN")).performClick()

        assertEquals(listOf("change-pin"), calls)
    }

    @Test
    fun comingBackFromAChangedPinShowsTheSnackbarOnceAndSaysItWasShown() {
        show(pinChanged = true)

        composeRule.onNodeWithText("Đã đổi mã PIN").assertIsDisplayed()
        composeRule.waitForIdle()
        assertEquals(listOf("pin-changed-shown"), calls)
    }

    @Test
    fun noSnackbarUnlessThePinWasChanged() {
        show()

        composeRule.onNodeWithText("Đã đổi mã PIN").assertDoesNotExist()
    }

    @Test
    fun withoutAStrongSensorThereIsNoFingerprintRow() {
        show(security = SecuritySettings(FingerprintRow.Hidden, fingerprintOn = false, AutoLock.ONE_MINUTE))

        composeRule.onNodeWithText("Mở bằng vân tay").assertDoesNotExist()
    }

    @Test
    fun aSensorWithNothingEnrolledShowsTheRowDimmedWithItsReason() {
        show(security = SecuritySettings(FingerprintRow.NotEnrolled, fingerprintOn = false, AutoLock.ONE_MINUTE))

        composeRule.onNodeWithText("Máy chưa đăng ký vân tay").assertIsDisplayed()
        composeRule.onNode(isToggleable() and hasText("Mở bằng vân tay")).assertIsNotEnabled().performClick()
        assertEquals(emptyList<String>(), calls)
    }

    @Test
    fun aUsableFingerprintRowTurnsOnAndOff() {
        show(security = SecuritySettings(FingerprintRow.Usable, fingerprintOn = false, AutoLock.ONE_MINUTE))

        composeRule.onNodeWithText("Dùng vân tay thay cho mã PIN").assertIsDisplayed()
        composeRule
            .onNode(isToggleable() and hasText("Mở bằng vân tay"))
            .assertIsEnabled()
            .assertIsOff()
            .performClick()

        assertEquals(listOf("fingerprint:true"), calls)
    }

    @Test
    fun aFingerprintThatIsOnTurnsOffFromTheSameRow() {
        show(security = SecuritySettings(FingerprintRow.Usable, fingerprintOn = true, AutoLock.ONE_MINUTE))

        composeRule.onNode(isToggleable() and hasText("Mở bằng vân tay")).assertIsOn().performClick()

        assertEquals(listOf("fingerprint:false"), calls)
    }

    private val lockSwitch = isToggleable() and hasText("Khoá ứng dụng")

    @Test
    fun theLockSwitchIsTheFirstSecurityRowAndStartsOn() {
        show(security = SecuritySettings(FingerprintRow.Usable, fingerprintOn = false, AutoLock.ONE_MINUTE))

        composeRule.onNode(lockSwitch).assertIsOn()
        composeRule.onNodeWithText("Hỏi mã PIN mỗi khi mở Aha").assertIsDisplayed()
        assert(top("Khoá ứng dụng") < top("Đổi mã PIN"))
    }

    @Test
    fun turningTheLockSwitchOffAsksTheScreenToCheckThePin() {
        show()

        composeRule.onNode(lockSwitch).performClick()

        assertEquals(listOf("lock:false"), calls)
    }

    @Test
    fun withTheLockOffTheSwitchSaysSoAndOnlyItRemainsInSecurity() {
        show(
            security =
                SecuritySettings(
                    FingerprintRow.Usable,
                    fingerprintOn = false,
                    AutoLock.ONE_MINUTE,
                    lockEnabled = false,
                ),
        )

        composeRule.onNode(lockSwitch).assertIsOff()
        composeRule.onNodeWithText("Ai cầm máy cũng mở được Aha").assertIsDisplayed()
        composeRule.onNodeWithText("Đổi mã PIN").assertDoesNotExist()
        composeRule.onNodeWithText("Mở bằng vân tay").assertDoesNotExist()
        composeRule.onNodeWithText("Tự khoá sau").assertDoesNotExist()
    }

    @Test
    fun turningTheLockSwitchBackOnIsOneTap() {
        show(security = SecuritySettings(FingerprintRow.Hidden, fingerprintOn = false, AutoLock.ONE_MINUTE, false))

        composeRule.onNode(lockSwitch).performClick()

        assertEquals(listOf("lock:true"), calls)
    }

    @Test
    fun theAutoLockRowShowsTheCurrentChoiceOnTheRight() {
        show(security = SecuritySettings(FingerprintRow.Hidden, fingerprintOn = false, AutoLock.FIVE_MINUTES))

        composeRule.onNode(hasClickAction() and hasText("Tự khoá sau") and hasText("5 phút")).assertIsDisplayed()
    }

    @Test
    fun theAutoLockRowOpensADialogOfThreeChoicesAndPickingOneSavesAndCloses() {
        show()

        composeRule.onNode(hasClickAction() and hasText("Tự khoá sau")).performClick()
        composeRule.onNodeWithText("Ngay khi rời ứng dụng").assertIsDisplayed()
        // The row shows the current "1 phút" and the dialog offers it again.
        composeRule.onAllNodesWithText("1 phút").assertCountEquals(2)
        composeRule.onNodeWithText("5 phút").performClick()

        assertEquals(listOf("auto-lock:FIVE_MINUTES"), calls)
        composeRule.onNodeWithText("Ngay khi rời ứng dụng").assertDoesNotExist()
    }

    @Test
    fun theCashFlowPromptRowShowsTheThresholdAndOpensItsScreen() {
        show(promptPercent = BigDecimal("2.5"))

        composeRule
            .onNode(hasClickAction() and hasText("Hỏi tiền vào, ra") and hasText("2,5%"))
            .performScrollTo()
            .performClick()

        assertEquals(listOf("cash-flow-prompt"), calls)
    }

    @Test
    fun aSavedThresholdShowsDaLuuOnce() {
        show(promptSaved = true)

        composeRule.onNodeWithText("Đã lưu").assertIsDisplayed()
        assertEquals(listOf("prompt-saved-shown"), calls)
    }
}
