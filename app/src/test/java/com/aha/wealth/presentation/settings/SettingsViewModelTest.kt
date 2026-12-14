package com.aha.wealth.presentation.settings

import com.aha.wealth.domain.backup.AutoBackupPeriod
import com.aha.wealth.domain.backup.InMemoryAutoBackupSettings
import com.aha.wealth.domain.backup.InMemoryBackupSettings
import com.aha.wealth.domain.lock.ExternalFlowGuard
import com.aha.wealth.domain.lock.InMemoryDeviceSettings
import com.aha.wealth.domain.reminder.FakeNotificationAccess
import com.aha.wealth.domain.reminder.InMemoryReminderSettings
import com.aha.wealth.domain.reminder.NotificationPrompt
import com.aha.wealth.domain.reminder.RecordingReminderScheduler
import com.aha.wealth.domain.settings.InMemoryAppSettingsRepository
import com.aha.wealth.domain.settings.InMemoryThemeSettings
import com.aha.wealth.domain.settings.ThemeMode
import com.aha.wealth.presentation.lock.BiometricPromptLauncher
import com.aha.wealth.presentation.lock.FakeBiometricAvailability
import com.aha.wealth.presentation.lock.FakeSystemBiometricPrompt
import com.aha.wealth.testing.MainDispatcherRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneOffset

/** F-009: the "Ẩn số tiền" switch saves the same setting as the eye on S0 (H1). */
class SettingsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val access = FakeNotificationAccess()
    private val scheduler = RecordingReminderScheduler()
    private val guard = ExternalFlowGuard()
    private val reminderSettings = InMemoryReminderSettings()

    private fun newViewModel(
        settings: InMemoryAppSettingsRepository = InMemoryAppSettingsRepository(),
        backup: InMemoryBackupSettings = InMemoryBackupSettings(),
        auto: InMemoryAutoBackupSettings = InMemoryAutoBackupSettings(),
        theme: InMemoryThemeSettings = InMemoryThemeSettings(),
    ) = SettingsViewModel(
        settings,
        InMemoryDeviceSettings(),
        FakeBiometricAvailability(),
        BiometricPromptLauncher(FakeSystemBiometricPrompt(), guard),
        backup,
        auto,
        access,
        scheduler,
        guard,
        NotificationPrompt(settings, access, reminderSettings, guard),
        theme,
        ZoneOffset.UTC,
    )

    @Test
    fun theSwitchSavesTheHideSetting() =
        runTest {
            val settings = InMemoryAppSettingsRepository()
            val viewModel =
                newViewModel(
                    settings = settings,
                    backup = InMemoryBackupSettings(),
                    auto = InMemoryAutoBackupSettings(),
                )

            viewModel.setHideAmounts(true)
            assertTrue(settings.hideAmounts.value)

            viewModel.setHideAmounts(false)
            assertFalse(settings.hideAmounts.value)
        }

    @Test
    fun theLastBackupDateIsTheLocalDayOfTheLastExportAndFollowsRefresh() {
        val backup = InMemoryBackupSettings()
        val viewModel =
            newViewModel(
                settings = InMemoryAppSettingsRepository(),
                backup = backup,
                auto = InMemoryAutoBackupSettings(),
            )
        assertNull(viewModel.lastBackupDate.value)

        backup.lastBackupAt =
            LocalDate
                .of(2026, 12, 8)
                .atTime(23, 59)
                .toInstant(ZoneOffset.UTC)
                .toEpochMilli()
        viewModel.refresh()

        assertEquals(LocalDate.of(2026, 12, 8), viewModel.lastBackupDate.value)
    }

    @Test
    fun theAutomaticBackupPeriodFollowsRefresh() {
        val auto = InMemoryAutoBackupSettings()
        val viewModel =
            newViewModel(settings = InMemoryAppSettingsRepository(), backup = InMemoryBackupSettings(), auto = auto)
        assertEquals(AutoBackupPeriod.OFF, viewModel.autoBackupPeriod.value)

        // Turned on in S-B4, then back to Settings.
        auto.period = AutoBackupPeriod.MONTHLY
        viewModel.refresh()

        assertEquals(AutoBackupPeriod.MONTHLY, viewModel.autoBackupPeriod.value)
    }

    @Test
    fun theReminderRowFollowsTheSettingWhereverItChanges() =
        runTest {
            val settings = InMemoryAppSettingsRepository()
            val viewModel = newViewModel(settings = settings)
            assertEquals(ReminderRow(days = 30, notificationsAllowed = true), viewModel.reminder.value)

            // A restored backup brings its own value.
            settings.reminderDays.value = 60

            assertEquals(60, viewModel.reminder.value.days)
        }

    @Test
    fun choosingDaysSavesThemAndTurnsTheCheckOnAndOffTurnsItOff() =
        runTest {
            val settings = InMemoryAppSettingsRepository()
            val viewModel = newViewModel(settings = settings)

            viewModel.setReminderDays(45)
            assertEquals(45, settings.reminderDays.value)

            viewModel.setReminderDays(0)
            assertEquals(0, settings.reminderDays.value)
            assertEquals(listOf(true, false), scheduler.syncs)
        }

    @Test
    fun thePermissionIsReadAgainWhenSettingsComesBack() {
        val viewModel = newViewModel()
        access.enabled = false
        assertTrue(viewModel.reminder.value.notificationsAllowed)

        viewModel.refresh()

        assertFalse(viewModel.reminder.value.notificationsAllowed)
    }

    @Test
    fun timeInTheNotificationSettingsIsNotBackgroundTimeAndComingBackReadsThePermission() {
        access.enabled = false
        val viewModel = newViewModel()

        viewModel.onOpenNotificationSettings()
        assertTrue(guard.inProgress)

        access.enabled = true
        viewModel.onBackFromNotificationSettings()

        assertFalse(guard.inProgress)
        assertTrue(viewModel.reminder.value.notificationsAllowed)
    }

    @Test
    fun savingDaysOnADeviceThatCanStillAskOffersTheExplanation() =
        runTest {
            access.enabled = false
            access.canAsk = true
            val viewModel = newViewModel()

            viewModel.setReminderDays(45)

            assertEquals(45, viewModel.notificationPrompt.value)
        }

    @Test
    fun turningTheReminderOffOffersNothing() =
        runTest {
            access.canAsk = true
            val viewModel = newViewModel()

            viewModel.setReminderDays(0)

            assertNull(viewModel.notificationPrompt.value)
        }

    @Test
    fun onceAskedSavingDaysAgainOffersNothingAndTheRowStillWarns() =
        runTest {
            access.enabled = false
            access.canAsk = true
            val viewModel = newViewModel()
            viewModel.setReminderDays(45)
            viewModel.onNotificationsLater()
            assertNull(viewModel.notificationPrompt.value)

            viewModel.setReminderDays(60)

            assertNull(viewModel.notificationPrompt.value)
            assertTrue(viewModel.reminder.value.blocked)
        }

    @Test
    fun theAnswerEndsTheLockGuardAndReadsThePermissionAgain() =
        runTest {
            access.enabled = false
            access.canAsk = true
            val viewModel = newViewModel()
            viewModel.setReminderDays(30)

            viewModel.onNotificationsAsk()
            assertTrue(guard.inProgress)
            access.enabled = true
            viewModel.onNotificationsAnswered()

            assertFalse(guard.inProgress)
            assertNull(viewModel.notificationPrompt.value)
            assertTrue(viewModel.reminder.value.notificationsAllowed)
        }

    @Test
    fun theThemeRowShowsTheSavedModeAndFollowsIt() {
        val theme = InMemoryThemeSettings(ThemeMode.LIGHT)
        val viewModel = newViewModel(theme = theme)
        assertEquals(ThemeMode.LIGHT, viewModel.themeMode.value)

        theme.setThemeMode(ThemeMode.DARK)

        assertEquals(ThemeMode.DARK, viewModel.themeMode.value)
    }

    @Test
    fun savingTheThemeWritesItToTheDeviceStore() {
        val theme = InMemoryThemeSettings()
        val viewModel = newViewModel(theme = theme)

        viewModel.setThemeMode(ThemeMode.DARK)

        assertEquals(ThemeMode.DARK, theme.themeMode.value)
    }

    @Test
    fun theCashFlowPromptRowFollowsTheSavedThreshold() =
        runTest {
            val settings = InMemoryAppSettingsRepository()
            val viewModel = newViewModel(settings = settings)

            assertEquals(BigDecimal("2"), viewModel.cashFlowPromptPercent.first())
            settings.setCashFlowPromptPercent(BigDecimal("5"))
            assertEquals(BigDecimal("5"), viewModel.cashFlowPromptPercent.first { it == BigDecimal("5") })
        }
}
