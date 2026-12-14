package com.aha.wealth.presentation.settings

import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aha.wealth.core.security.BiometricAvailability
import com.aha.wealth.core.security.BiometricResult
import com.aha.wealth.core.security.BiometricStatus
import com.aha.wealth.domain.backup.AutoBackupPeriod
import com.aha.wealth.domain.backup.AutoBackupSettings
import com.aha.wealth.domain.backup.BackupSettings
import com.aha.wealth.domain.lock.AutoLock
import com.aha.wealth.domain.lock.DeviceSettings
import com.aha.wealth.domain.lock.ExternalFlowGuard
import com.aha.wealth.domain.reminder.NotificationAccess
import com.aha.wealth.domain.reminder.NotificationPrompt
import com.aha.wealth.domain.reminder.ReminderScheduler
import com.aha.wealth.domain.settings.AppSettingsRepository
import com.aha.wealth.domain.settings.CashFlowPromptPercent
import com.aha.wealth.domain.settings.ThemeMode
import com.aha.wealth.domain.settings.ThemeSettings
import com.aha.wealth.domain.settings.UpdateReminderDays
import com.aha.wealth.presentation.lock.BiometricPromptLauncher
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: AppSettingsRepository,
    private val device: DeviceSettings,
    private val availability: BiometricAvailability,
    private val biometric: BiometricPromptLauncher,
    private val backup: BackupSettings,
    private val autoBackup: AutoBackupSettings,
    private val notificationAccess: NotificationAccess,
    private val reminderScheduler: ReminderScheduler,
    private val externalFlow: ExternalFlowGuard,
    private val prompt: NotificationPrompt,
    private val theme: ThemeSettings,
    private val zone: ZoneId,
) : ViewModel() {
    private val _security = MutableStateFlow(readSecurity())
    val security: StateFlow<SecuritySettings> = _security.asStateFlow()

    private val _lastBackupDate = MutableStateFlow(readLastBackupDate())

    /** F-017: the day of the last export, for the "Sao lưu và khôi phục" row; null when there was none. */
    val lastBackupDate: StateFlow<LocalDate?> = _lastBackupDate.asStateFlow()

    private val _autoBackupPeriod = MutableStateFlow(autoBackup.period)

    /** F-023: the period on the right of the "Sao lưu tự động" row; it changes in S-B4, behind Settings. */
    val autoBackupPeriod: StateFlow<AutoBackupPeriod> = _autoBackupPeriod.asStateFlow()

    private val notificationsAllowed = MutableStateFlow(notificationAccess.enabled())

    /** F-021: the "Nhắc cập nhật" row; the days follow `app_setting` (a restore too), the permission [refresh]. */
    val reminder: StateFlow<ReminderRow> =
        combine(settings.observeReminderDays(), notificationsAllowed, ::ReminderRow)
            .stateIn(
                viewModelScope,
                SharingStarted.Eagerly,
                ReminderRow(UpdateReminderDays.DEFAULT, notificationsAllowed.value),
            )

    /** F-103: the threshold on the right of the "Hỏi tiền vào, ra" row; it changes in S-206, behind Settings. */
    val cashFlowPromptPercent: StateFlow<BigDecimal> =
        settings
            .observeCashFlowPromptPercent()
            .stateIn(viewModelScope, SharingStarted.Eagerly, CashFlowPromptPercent.DEFAULT)

    /** R10: the "Giao diện" row; the same state the app's theme reads, so a save shows at once. */
    val themeMode: StateFlow<ThemeMode> = theme.themeMode

    fun setThemeMode(mode: ThemeMode) = theme.setThemeMode(mode)

    private val _notificationPrompt = MutableStateFlow<Int?>(null)

    /** R7: the days for the notification explanation offered after a save; null when there is none. */
    val notificationPrompt: StateFlow<Int?> = _notificationPrompt.asStateFlow()

    /** R4: a change in Settings brings the periodic check in line at once; R7 may follow it. */
    fun setReminderDays(days: Int) {
        viewModelScope.launch {
            settings.setReminderDays(days)
            reminderScheduler.sync(days != UpdateReminderDays.OFF)
            _notificationPrompt.value = prompt.daysToAsk()
        }
    }

    /** R7 "Để sau": back to Settings, and not offered again. */
    fun onNotificationsLater() {
        prompt.onLater()
        _notificationPrompt.value = null
    }

    /** R7 "Cho phép": Android's permission dialog is about to open. */
    fun onNotificationsAsk() = prompt.onAsk()

    /** Android's dialog closed: the row reads the permission again. */
    fun onNotificationsAnswered() {
        prompt.onAnswered()
        _notificationPrompt.value = null
        refresh()
    }

    /** L6: time in Android's notification settings is not time in the background. */
    fun onOpenNotificationSettings() = externalFlow.begin()

    fun onBackFromNotificationSettings() {
        externalFlow.end()
        refresh()
    }

    private var prompting = false
    private var closePrompt: (() -> Unit)? = null

    /** F-009: the "Ẩn số tiền" switch saves the same setting as the eye on S0 (H1). */
    fun setHideAmounts(hide: Boolean) {
        viewModelScope.launch { settings.setHideAmounts(hide) }
    }

    /** The sensor and the notification permission can change while Settings is behind another screen. */
    fun refresh() {
        _security.value = readSecurity()
        _lastBackupDate.value = readLastBackupDate()
        _autoBackupPeriod.value = autoBackup.period
        notificationsAllowed.value = notificationAccess.enabled()
    }

    /** L9: only a fingerprint the system recognises switches it on. */
    fun turnFingerprintOn(activity: FragmentActivity) {
        if (_security.value.fingerprint != FingerprintRow.Usable || prompting) return
        prompting = true
        closePrompt =
            biometric.authenticate(activity) { result ->
                prompting = false
                if (result == BiometricResult.Success) {
                    device.biometricEnabled = true
                    refresh()
                }
            }
    }

    /** L12: turning the lock back on needs nothing; the PIN was kept when it went off. Turning it off is its own screen. */
    fun turnLockOn() {
        device.lockEnabled = true
        refresh()
    }

    fun turnFingerprintOff() {
        device.biometricEnabled = false
        refresh()
    }

    /** The screen is going away (or the activity is being rebuilt): close a prompt that is still open. */
    fun cancelBiometric() {
        closePrompt?.invoke()
    }

    /** L5: counts from the next time the app is left. */
    fun setAutoLock(value: AutoLock) {
        device.autoLock = value
        refresh()
    }

    private fun readLastBackupDate(): LocalDate? =
        backup.lastBackupAt.takeIf { it != 0L }?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }

    private fun readSecurity() =
        SecuritySettings(
            fingerprint =
                when (availability.status()) {
                    BiometricStatus.NoHardware -> FingerprintRow.Hidden
                    BiometricStatus.NotEnrolled -> FingerprintRow.NotEnrolled
                    BiometricStatus.Available -> FingerprintRow.Usable
                },
            fingerprintOn = device.biometricEnabled,
            autoLock = device.autoLock,
            lockEnabled = device.lockEnabled,
        )
}
