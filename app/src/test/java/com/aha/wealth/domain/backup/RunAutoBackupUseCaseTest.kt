package com.aha.wealth.domain.backup

import android.content.Context
import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.aha.wealth.core.database.AhaDatabase
import com.aha.wealth.data.backup.BackupHarness
import com.aha.wealth.data.backup.insertSampleData
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import java.time.Instant
import java.time.ZoneOffset

/** B11 of F-017: one automatic backup, from the sealed password to the pruned folder. */
@RunWith(RobolectricTestRunner::class)
class RunAutoBackupUseCaseTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val harness = BackupHarness(context, "auto-case")
    private val settings = InMemoryAutoBackupSettings()
    private val vault = FakePasswordVault()
    private val folder = FakeBackupFolder()
    private val tree = "content://tree/backups"

    @get:Rule
    val helper =
        MigrationTestHelper(
            instrumentation = InstrumentationRegistry.getInstrumentation(),
            file = harness.liveDb,
            driver = BundledSQLiteDriver(),
            databaseClass = AhaDatabase::class,
        )

    private fun run() = RunAutoBackupUseCase(settings, vault, folder, harness.export(), harness.clock, ZoneOffset.UTC)

    private suspend fun configured(password: String = BackupHarness.PASSWORD) {
        helper.createDatabase(9).use { it.insertSampleData() }
        settings.treeUri = tree
        settings.period = AutoBackupPeriod.WEEKLY
        settings.sealedPassword = vault.seal(password)
        harness.clock.now = Instant.parse("2026-12-08T03:07:00Z").toEpochMilli()
    }

    @Test
    fun aRunWritesANamedFileInTheFolderAndRecordsTheResult() =
        runTest {
            configured()
            settings.lastError = AutoBackupError.WRITE_FAILED

            val outcome = run()()

            assertEquals(AutoBackupOutcome.Saved, outcome)
            assertEquals(listOf("aha-auto-2026-12-08-0307.aha"), folder.names)
            assertEquals(harness.clock.now, settings.lastAt)
            assertEquals(harness.clock.now, harness.settings.lastBackupAt)
            assertNull(settings.lastError)
        }

    @Test
    fun theFileRestoresWithThePasswordTheUserSet() =
        runTest {
            configured()
            run()()

            val prepared = harness.restore().prepare(harness.source(harness.storage.bytes), BackupHarness.PASSWORD)

            prepared as PrepareResult.Ready
            assertEquals(BackupCounts(3, 2, 4, 2, 1), prepared.candidate.fileCounts)
        }

    @Test
    fun withoutAFolderOrWithoutPermissionNothingIsWritten() =
        runTest {
            configured()
            folder.access = false

            assertEquals(AutoBackupOutcome.Failed(AutoBackupError.NO_FOLDER_ACCESS), run()())
            assertEquals(AutoBackupError.NO_FOLDER_ACCESS, settings.lastError)
            assertEquals(0, folder.creates)

            folder.access = true
            settings.treeUri = null

            assertEquals(AutoBackupOutcome.Failed(AutoBackupError.NO_FOLDER_ACCESS), run()())
            assertEquals(0, folder.creates)
        }

    @Test
    fun aLostKeyIsKeyInvalidAndNothingIsWritten() =
        runTest {
            configured()
            vault.clear()

            assertEquals(AutoBackupOutcome.Failed(AutoBackupError.KEY_INVALID), run()())

            assertEquals(AutoBackupError.KEY_INVALID, settings.lastError)
            assertEquals(0, folder.creates)
            assertEquals(0, harness.storage.writes)
        }

    @Test
    fun noSealedPasswordIsKeyInvalidToo() =
        runTest {
            configured()
            settings.sealedPassword = null

            assertEquals(AutoBackupOutcome.Failed(AutoBackupError.KEY_INVALID), run()())
        }

    @Test
    fun aPasswordTooShortToBeOneTheUserSetIsKeyInvalid() =
        runTest {
            configured(password = "short")

            assertEquals(AutoBackupOutcome.Failed(AutoBackupError.KEY_INVALID), run()())
            assertEquals(0, folder.creates)
        }

    @Test
    fun aFileThatCannotBeCreatedIsWriteFailed() =
        runTest {
            configured()
            folder.createFailure = IOException("full")

            assertEquals(AutoBackupOutcome.Failed(AutoBackupError.WRITE_FAILED), run()())

            assertEquals(AutoBackupError.WRITE_FAILED, settings.lastError)
            assertEquals(emptyList<String>(), folder.names)
            assertEquals(0L, settings.lastAt)
        }

    @Test
    fun aWriteThatFailsHalfwayLeavesNoFileBehind() =
        runTest {
            configured()
            harness.storage.failure = IOException("disk full")

            assertEquals(AutoBackupOutcome.Failed(AutoBackupError.WRITE_FAILED), run()())

            assertEquals(emptyList<String>(), folder.names)
            assertEquals(0L, harness.settings.lastBackupAt)
        }

    @Test
    fun sevenRunsLeaveTheNewestFiveAndEveryOtherFileUntouched() =
        runTest {
            configured()
            folder.names += listOf("ghi-chu.txt", "aha-backup-2026-01-01.aha")

            repeat(7) {
                run()()
                harness.clock.now += 24 * 60 * 60 * 1000L
            }

            val autos = folder.names.filter { it.startsWith("aha-auto-") }
            assertEquals(
                listOf(
                    "aha-auto-2026-12-10-0307.aha",
                    "aha-auto-2026-12-11-0307.aha",
                    "aha-auto-2026-12-12-0307.aha",
                    "aha-auto-2026-12-13-0307.aha",
                    "aha-auto-2026-12-14-0307.aha",
                ),
                autos.sorted(),
            )
            assertTrue("ghi-chu.txt" in folder.names && "aha-backup-2026-01-01.aha" in folder.names)
        }

    @Test
    fun aFolderThatCannotBeListedStillCountsAsASuccessfulBackup() =
        runTest {
            configured()
            folder.listFailure = IOException("provider gone")

            assertEquals(AutoBackupOutcome.Saved, run()())
            assertEquals(harness.clock.now, settings.lastAt)
        }
}
