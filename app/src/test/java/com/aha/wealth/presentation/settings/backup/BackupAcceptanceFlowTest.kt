package com.aha.wealth.presentation.settings.backup

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.aha.wealth.core.database.AhaDatabase
import com.aha.wealth.core.designsystem.AhaTheme
import com.aha.wealth.data.backup.BackupCounter
import com.aha.wealth.data.backup.BackupHarness
import com.aha.wealth.data.backup.DocumentStorage
import com.aha.wealth.data.backup.insertSampleData
import com.aha.wealth.domain.backup.ExportBackupUseCase
import com.aha.wealth.domain.backup.GetBackupOverviewUseCase
import com.aha.wealth.domain.backup.InMemoryAutoBackupSettings
import com.aha.wealth.domain.backup.InspectBackupUseCase
import com.aha.wealth.domain.lock.ExternalFlowGuard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.time.ZoneOffset

/**
 * F-017 acceptance: the Backup screen driven the way a user does it, over real files. The screen is wired by hand
 * because the Hilt tests swap Room for an in-memory database, and a backup needs the database file. The system
 * pickers are answered through the activity result, and the restart is the harness one that swaps the file.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class BackupAcceptanceFlowTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val harness = BackupHarness(context, "acceptance")
    private val storage = DocumentStorage(context)
    private val guard = ExternalFlowGuard()
    private val backupFile = File(context.cacheDir, "aha-backup-2025-12-06.aha")
    private val password = "mật khẩu 123"

    @get:Rule(order = 0)
    val helper =
        MigrationTestHelper(
            instrumentation = InstrumentationRegistry.getInstrumentation(),
            file = harness.liveDb,
            driver = BundledSQLiteDriver(),
            databaseClass = AhaDatabase::class,
        )

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var screen: BackupViewModel
    private lateinit var original: Map<String, List<String>>

    @Before
    fun openTheBackupScreenOverADatabaseWithData() {
        runBlocking { helper.createDatabase(9).use { it.insertSampleData() } }
        original = harness.dump()
        backupFile.delete()
        val autoSettings = InMemoryAutoBackupSettings()
        screen =
            BackupViewModel(
                GetBackupOverviewUseCase(
                    BackupCounter(),
                    harness.paths,
                    harness.settings,
                    autoSettings,
                    harness.clock,
                    ZoneOffset.UTC,
                    Dispatchers.Unconfined,
                ),
                harness.undo(),
                autoSettings,
            )
        val export =
            ExportBackupViewModel(
                ExportBackupUseCase(
                    harness.snapshotter,
                    harness.format,
                    storage,
                    harness.paths,
                    harness.settings,
                    harness.clock,
                    Dispatchers.Unconfined,
                ),
                storage,
                guard,
                harness.clock,
                ZoneOffset.UTC,
            )
        val restore =
            RestoreViewModel(
                InspectBackupUseCase(harness.format) { 9 },
                harness.restore(),
                storage,
                guard,
                { 9 },
                Dispatchers.Unconfined,
            )
        composeRule.setContent {
            AhaTheme {
                BackupRoute(
                    onBack = {},
                    onOpenAuto = {},
                    viewModel = screen,
                    restoreViewModel = restore,
                    exportViewModel = export,
                )
            }
        }
    }

    /** The system picker the app started is answered with [uri], or cancelled when it is null. */
    private fun answerPicker(uri: Uri?) {
        composeRule.waitForIdle()
        val shadow = shadowOf(composeRule.activity)
        val request = shadow.nextStartedActivityForResult
        shadow.receiveResult(
            request.intent,
            if (uri == null) Activity.RESULT_CANCELED else Activity.RESULT_OK,
            uri?.let { Intent().setData(it) },
        )
    }

    private fun waitForText(text: String) {
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithTextCount(text) > 0
        }
    }

    private fun androidx.compose.ui.test.junit4.ComposeTestRule.onAllNodesWithTextCount(text: String) =
        onAllNodes(
            androidx.compose.ui.test
                .hasText(text),
        ).fetchSemanticsNodes().size

    private fun exportThroughTheSheet() {
        composeRule.onNodeWithText("Xuất file sao lưu").performClick()
        composeRule.onNodeWithText("Mật khẩu file (ít nhất 8 ký tự)").performTextInput(password)
        composeRule.onNodeWithText("Nhập lại mật khẩu").performTextInput(password)
        composeRule.onNodeWithText("Chọn nơi lưu").performClick()
        answerPicker(Uri.fromFile(backupFile))
        waitForText("Đã lưu aha-backup-2025-12-06.aha")
    }

    private fun wipeTheDataButKeepOneGoal() {
        BundledSQLiteDriver().open(harness.liveDb.absolutePath).use { connection ->
            listOf("goal_allocation", "valuation", "asset_transaction", "asset", "platform").forEach {
                connection.prepare("DELETE FROM $it").use { statement -> statement.step() }
            }
        }
    }

    private fun restoreFrom(
        file: File,
        typed: String = password,
    ) {
        composeRule.onNodeWithText("Khôi phục từ file").performClick()
        answerPicker(Uri.fromFile(file))
        waitForText("Mật khẩu file")
        composeRule.onNodeWithText("Mật khẩu file").performTextInput(typed)
        composeRule.onNodeWithText("Tiếp tục").performClick()
    }

    @Test
    fun exportRestoreAndUndoBringTheDataBackStepByStep() {
        // 1. Export: the file is written and the screen says when the last backup was.
        composeRule.onNodeWithText("Chưa sao lưu lần nào").assertIsDisplayed()
        composeRule
            .onNodeWithText(
                "3 tài sản · 2 nền tảng · 4 mốc định giá · 2 giao dịch · 1 mục tiêu",
            ).assertIsDisplayed()
        exportThroughTheSheet()
        screen.refresh()
        waitForText("06/12/2025")
        composeRule.onNodeWithText("Hôm nay").assertIsDisplayed()
        assertEquals(true, backupFile.length() > 0)

        // 2. The data changes, then the file puts it back.
        wipeTheDataButKeepOneGoal()
        val wiped = harness.dump()
        assertNotEquals(original, wiped)
        restoreFrom(backupFile)
        waitForText("Ghi đè toàn bộ dữ liệu?")
        composeRule
            .onNodeWithText(
                "File có 3 tài sản, 2 nền tảng, 4 mốc định giá. " +
                    "Dữ liệu hiện tại (0 tài sản, 0 nền tảng, 0 mốc định giá) sẽ bị thay thế. " +
                    "Aha tự lưu một bản dữ liệu hiện tại trước khi ghi đè.",
            ).assertIsDisplayed()
        composeRule.onNodeWithText("Ghi đè").performClick()
        composeRule.waitUntil(timeoutMillis = 10_000) { harness.restart.restarts == 1 }
        assertEquals(original, harness.dump())

        // 3. Going back brings the wiped state back, and the way back is gone.
        screen.refresh()
        waitForText("Quay lại dữ liệu trước lần khôi phục")
        composeRule.onNodeWithText("Quay lại dữ liệu trước lần khôi phục").performClick()
        composeRule.onNodeWithText("Quay lại").performClick()
        composeRule.waitUntil(timeoutMillis = 10_000) { harness.restart.restarts == 2 }
        assertEquals(wiped, harness.dump())
        screen.refresh()
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithTextCount("Quay lại dữ liệu trước lần khôi phục") == 0
        }
    }

    @Test
    fun aFileThatIsNotABackupIsRefusedAndTheDataStaysAsItWas() {
        val notes = File(context.cacheDir, "so-lieu.xlsx").apply { writeBytes(ByteArray(300) { (it * 7).toByte() }) }

        composeRule.onNodeWithText("Khôi phục từ file").performClick()
        answerPicker(Uri.fromFile(notes))

        waitForText("Không phải file sao lưu của Aha")
        composeRule.onNodeWithText("Dữ liệu hiện tại không bị thay đổi.").assertIsDisplayed()
        assertEquals(original, harness.dump())
        assertEquals(0, harness.restart.restarts)
    }

    @Test
    fun aWrongPasswordIsSaidOnTheSheetAndNothingChanges() {
        exportThroughTheSheet()

        restoreFrom(backupFile, typed = "sai mật khẩu")

        waitForText("Mật khẩu không đúng.")
        assertEquals(original, harness.dump())
        assertEquals(0, harness.restart.restarts)
    }

    @Test
    fun aFileCutInHalfIsReportedAsCorruptAndNothingChanges() {
        exportThroughTheSheet()
        val cut =
            File(context.cacheDir, "cat-doi.aha").apply {
                writeBytes(
                    backupFile.readBytes().copyOf(backupFile.length().toInt() / 2),
                )
            }

        restoreFrom(cut)

        waitForText("File bị hỏng hoặc không đầy đủ")
        composeRule.onNodeWithText("Dữ liệu hiện tại không bị thay đổi.").assertIsDisplayed()
        assertEquals(original, harness.dump())
        assertEquals(0, harness.restart.restarts)
    }

    @Test
    fun backingOutOfThePickerChangesNothing() {
        composeRule.onNodeWithText("Khôi phục từ file").performClick()
        answerPicker(null)

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Không thể khôi phục").assertDoesNotExist()
        assertEquals(false, guard.inProgress)
        assertEquals(original, harness.dump())
    }
}
