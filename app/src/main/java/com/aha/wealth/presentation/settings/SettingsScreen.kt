package com.aha.wealth.presentation.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.fragment.app.FragmentActivity
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aha.wealth.R
import com.aha.wealth.core.database.AHA_DATABASE_VERSION
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.core.designsystem.AhaTopAppBar
import com.aha.wealth.core.designsystem.AmountVisibility
import com.aha.wealth.core.designsystem.LocalAmountVisibility
import com.aha.wealth.domain.backup.AutoBackupPeriod
import com.aha.wealth.domain.lock.AutoLock
import com.aha.wealth.domain.settings.CashFlowPromptPercent
import com.aha.wealth.domain.settings.ThemeMode
import com.aha.wealth.presentation.asset.AssetFormat
import com.aha.wealth.presentation.lock.findActivity
import com.aha.wealth.presentation.platform.list.GroupedRow
import com.aha.wealth.presentation.settings.backup.periodLabel
import com.aha.wealth.presentation.settings.csvexport.ExportCsvFlow
import com.aha.wealth.presentation.settings.csvexport.ExportCsvViewModel
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.LocalDate

@Composable
fun SettingsRoute(
    onBack: () -> Unit,
    onOpenStaleThresholds: () -> Unit,
    onOpenCategories: () -> Unit,
    onOpenChangePin: () -> Unit,
    onOpenTurnOffLock: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenAutoBackup: () -> Unit,
    onOpenImportCsv: () -> Unit,
    onOpenCashFlowPrompt: () -> Unit,
    pinChanged: Boolean,
    onPinChangedShown: () -> Unit,
    promptSaved: Boolean,
    onPromptSavedShown: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
    exportViewModel: ExportCsvViewModel = hiltViewModel(),
) {
    val snackbar = remember { SnackbarHostState() }
    val security by viewModel.security.collectAsStateWithLifecycle()
    val lastBackupDate by viewModel.lastBackupDate.collectAsStateWithLifecycle()
    val autoBackupPeriod by viewModel.autoBackupPeriod.collectAsStateWithLifecycle()
    val reminder by viewModel.reminder.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val cashFlowPromptPercent by viewModel.cashFlowPromptPercent.collectAsStateWithLifecycle()
    val notificationPrompt by viewModel.notificationPrompt.collectAsStateWithLifecycle()
    val activity = LocalContext.current.findActivity() as? FragmentActivity
    // The sensor may have changed while another screen was in front (a fingerprint enrolled in Android).
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose {}
    }
    DisposableEffect(Unit) { onDispose { viewModel.cancelBiometric() } }
    val context = LocalContext.current
    // The result is only "the owner came back": the permission is read again then (F-021).
    val notificationSettings =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            viewModel.onBackFromNotificationSettings()
        }
    val versionName =
        remember(context) {
            context.packageManager
                .getPackageInfo(context.packageName, 0)
                .versionName
                .orEmpty()
        }
    SettingsScreen(
        versionName = versionName,
        databaseVersion = AHA_DATABASE_VERSION,
        onBack = onBack,
        onOpenStaleThresholds = onOpenStaleThresholds,
        onOpenCategories = onOpenCategories,
        onOpenChangePin = onOpenChangePin,
        onOpenBackup = onOpenBackup,
        lastBackupDate = lastBackupDate,
        autoBackupPeriod = autoBackupPeriod,
        onOpenAutoBackup = onOpenAutoBackup,
        onOpenImportCsv = onOpenImportCsv,
        onExportCsv = exportViewModel::start,
        reminder = reminder,
        onReminderDaysChange = viewModel::setReminderDays,
        onOpenNotificationSettings = {
            viewModel.onOpenNotificationSettings()
            notificationSettings.launch(notificationSettingsIntent(context.packageName))
        },
        pinChanged = pinChanged,
        onPinChangedShown = onPinChangedShown,
        cashFlowPromptPercent = cashFlowPromptPercent,
        onOpenCashFlowPrompt = onOpenCashFlowPrompt,
        promptSaved = promptSaved,
        onPromptSavedShown = onPromptSavedShown,
        onHideAmounts = viewModel::setHideAmounts,
        themeMode = themeMode,
        onThemeModeChange = viewModel::setThemeMode,
        security = security,
        onFingerprintChange = { on ->
            if (on) activity?.let(viewModel::turnFingerprintOn) else viewModel.turnFingerprintOff()
        },
        onAutoLockChange = viewModel::setAutoLock,
        onLockChange = { on -> if (on) viewModel.turnLockOn() else onOpenTurnOffLock() },
        snackbar = snackbar,
    )
    ExportCsvFlow(exportViewModel, snackbar)
    notificationPrompt?.let { days ->
        NotificationPermissionPrompt(
            days = days,
            onLater = viewModel::onNotificationsLater,
            onAsk = viewModel::onNotificationsAsk,
            onAnswered = viewModel::onNotificationsAnswered,
        )
    }
}

/**
 * S-S1 of F-019: only the rows of features already built. The data group follows the spec's order: backup, automatic
 * backup (F-017), the CSV import and export (F-016, F-020), then stale thresholds (F-008), asset groups (F-004) and
 * the cash-flow question threshold (F-103).
 * The "Ẩn số tiền" switch shows the one hide setting the app provides (F-009 H1).
 */
@Composable
fun SettingsScreen(
    versionName: String,
    databaseVersion: Int,
    onBack: () -> Unit,
    onOpenStaleThresholds: () -> Unit,
    onOpenCategories: () -> Unit,
    onOpenChangePin: () -> Unit,
    onOpenBackup: () -> Unit,
    lastBackupDate: LocalDate?,
    autoBackupPeriod: AutoBackupPeriod,
    onOpenAutoBackup: () -> Unit,
    onOpenImportCsv: () -> Unit,
    onExportCsv: () -> Unit,
    reminder: ReminderRow,
    onReminderDaysChange: (Int) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    pinChanged: Boolean,
    onPinChangedShown: () -> Unit,
    cashFlowPromptPercent: BigDecimal,
    onOpenCashFlowPrompt: () -> Unit,
    promptSaved: Boolean,
    onPromptSavedShown: () -> Unit,
    onHideAmounts: (Boolean) -> Unit,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    security: SecuritySettings,
    onFingerprintChange: (Boolean) -> Unit,
    onAutoLockChange: (AutoLock) -> Unit,
    onLockChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    var autoLockDialog by rememberSaveable { mutableStateOf(false) }
    var themeDialog by rememberSaveable { mutableStateOf(false) }
    var reminderDialog by rememberSaveable { mutableStateOf(false) }
    val pinChangedText = stringResource(R.string.lock_pin_changed)
    val promptSavedText = stringResource(R.string.cash_flow_prompt_saved)
    val scope = rememberCoroutineScope()
    LaunchedEffect(pinChanged) {
        if (pinChanged) {
            // Clear the flag at once: showSnackbar waits until the snackbar is gone, and leaving Settings in the
            // meantime must not bring the message back.
            scope.launch { snackbar.showSnackbar(pinChangedText) }
            onPinChangedShown()
        }
    }
    LaunchedEffect(promptSaved) {
        if (promptSaved) {
            scope.launch { snackbar.showSnackbar(promptSavedText) }
            onPromptSavedShown()
        }
    }
    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0),
        topBar = { AhaTopAppBar(title = stringResource(R.string.settings_title), onBack = onBack) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(
                        start = AhaSpace.screenPadding,
                        top = AhaSpace.sm,
                        end = AhaSpace.screenPadding,
                        bottom = AhaSpace.xl,
                    ),
            verticalArrangement = Arrangement.spacedBy(AhaSpace.sectionGap),
        ) {
            Section(stringResource(R.string.settings_section_display)) {
                GroupedRow(0, 2) {
                    SwitchRow(
                        label = stringResource(R.string.settings_hide_amounts),
                        supporting = stringResource(R.string.settings_hide_amounts_supporting),
                        checked = LocalAmountVisibility.current == AmountVisibility.HIDDEN,
                        onCheckedChange = onHideAmounts,
                    )
                }
                GroupedRow(1, 2) {
                    ValueRow(stringResource(R.string.settings_theme), themeMode.label()) { themeDialog = true }
                }
            }
            SecuritySection(security, onLockChange, onOpenChangePin, onFingerprintChange) { autoLockDialog = true }
            ReminderSection(reminder) { reminderDialog = true }
            Section(stringResource(R.string.settings_section_data)) {
                GroupedRow(0, 7) {
                    NavRow(
                        label = stringResource(R.string.backup_title),
                        onClick = onOpenBackup,
                        supporting = backupSupporting(lastBackupDate),
                    )
                }
                GroupedRow(1, 7) {
                    ValueRow(stringResource(R.string.auto_row), periodLabel(autoBackupPeriod), onOpenAutoBackup)
                }
                GroupedRow(2, 7) { NavRow(stringResource(R.string.settings_import_csv), onOpenImportCsv) }
                GroupedRow(3, 7) { NavRow(stringResource(R.string.settings_export_csv), onExportCsv) }
                GroupedRow(4, 7) { NavRow(stringResource(R.string.stale_thresholds_title), onOpenStaleThresholds) }
                GroupedRow(5, 7) { NavRow(stringResource(R.string.category_list_title), onOpenCategories) }
                GroupedRow(6, 7) {
                    NavRow(
                        label = stringResource(R.string.cash_flow_prompt_title),
                        onClick = onOpenCashFlowPrompt,
                        value =
                            stringResource(
                                R.string.cash_flow_prompt_value,
                                CashFlowPromptPercent.format(cashFlowPromptPercent),
                            ),
                    )
                }
            }
            Section(stringResource(R.string.settings_section_about)) {
                GroupedRow(0, 2) { InfoRow(stringResource(R.string.settings_version), versionName) }
                GroupedRow(1, 2) {
                    InfoRow(
                        stringResource(R.string.settings_database),
                        stringResource(R.string.settings_database_value, databaseVersion),
                    )
                }
            }
            Footer()
        }
    }
    if (reminderDialog) {
        ReminderDialog(
            current = reminder.days,
            notificationsAllowed = reminder.notificationsAllowed,
            onSave = {
                onReminderDaysChange(it)
                reminderDialog = false
            },
            onDismiss = { reminderDialog = false },
            onOpenNotificationSettings = onOpenNotificationSettings,
        )
    }
    if (themeDialog) {
        ThemeDialog(
            current = themeMode,
            onSave = {
                onThemeModeChange(it)
                themeDialog = false
            },
            onDismiss = { themeDialog = false },
        )
    }
    if (autoLockDialog) {
        AutoLockDialog(
            current = security.autoLock,
            onPick = {
                onAutoLockChange(it)
                autoLockDialog = false
            },
            onDismiss = { autoLockDialog = false },
        )
    }
}

/**
 * F-018: the lock switch, then, while the lock is on, the change-PIN row, the fingerprint switch (gone, dimmed or
 * usable) and the auto-lock time. With the lock off only the switch stays (L12).
 */
@Composable
private fun SecuritySection(
    security: SecuritySettings,
    onLockChange: (Boolean) -> Unit,
    onOpenChangePin: () -> Unit,
    onFingerprintChange: (Boolean) -> Unit,
    onOpenAutoLock: () -> Unit,
) {
    val fingerprintShown = security.lockEnabled && security.fingerprint != FingerprintRow.Hidden
    val rows =
        when {
            !security.lockEnabled -> 1
            fingerprintShown -> 4
            else -> 3
        }
    val lockSupporting =
        if (security.lockEnabled) R.string.settings_lock_on_supporting else R.string.settings_lock_off_supporting
    Section(stringResource(R.string.settings_section_security)) {
        GroupedRow(0, rows) {
            SwitchRow(
                label = stringResource(R.string.settings_lock),
                supporting = stringResource(lockSupporting),
                checked = security.lockEnabled,
                onCheckedChange = onLockChange,
            )
        }
        if (security.lockEnabled) {
            GroupedRow(1, rows) { NavRow(stringResource(R.string.settings_change_pin), onOpenChangePin) }
            if (fingerprintShown) {
                val usable = security.fingerprint == FingerprintRow.Usable
                val supporting =
                    if (usable) R.string.settings_fingerprint_supporting else R.string.settings_fingerprint_not_enrolled
                GroupedRow(2, rows) {
                    SwitchRow(
                        label = stringResource(R.string.settings_fingerprint),
                        supporting = stringResource(supporting),
                        checked = security.fingerprintOn,
                        onCheckedChange = onFingerprintChange,
                        enabled = usable,
                    )
                }
            }
            GroupedRow(rows - 1, rows) {
                ValueRow(stringResource(R.string.settings_auto_lock), security.autoLock.label(), onOpenAutoLock)
            }
        }
    }
}

@Composable
private fun backupSupporting(lastBackupDate: LocalDate?): String =
    if (lastBackupDate == null) {
        stringResource(R.string.backup_never)
    } else {
        stringResource(R.string.settings_backup_last, AssetFormat.date(lastBackupDate))
    }

@Composable
private fun Footer() {
    Text(
        text =
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                    append(stringResource(R.string.settings_footer_lead))
                }
                append(" ")
                append(stringResource(R.string.settings_footer_rest))
            },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}
