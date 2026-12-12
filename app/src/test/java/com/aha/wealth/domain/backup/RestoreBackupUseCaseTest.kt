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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/** B3 to B6 of F-017: prepare a restore (verify, count), then confirm it (self-backup, stage, restart). */
@RunWith(RobolectricTestRunner::class)
class RestoreBackupUseCaseTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val harness = BackupHarness(context, "restore-case")

    @get:Rule
    val helper =
        MigrationTestHelper(
            instrumentation = InstrumentationRegistry.getInstrumentation(),
            file = harness.liveDb,
            driver = BundledSQLiteDriver(),
            databaseClass = AhaDatabase::class,
        )

    private suspend fun givenAnExportedFileThenALiveDatabaseWithJustOneGoal(): ByteArray {
        helper.createDatabase(9).use { it.insertSampleData() }
        val bytes = harness.exportBytes()
        BundledSQLiteDriver().open(harness.liveDb.absolutePath).use { connection ->
            listOf("goal_allocation", "valuation", "asset_transaction", "asset", "platform").forEach {
                connection.prepare("DELETE FROM $it").use { statement -> statement.step() }
            }
        }
        return bytes
    }

    private val preRestoreFile get() = File(harness.filesDir, "pre-restore.db")

    @Test
    fun preparingReturnsTheCountsOfTheFileAndOfThisDevice() =
        runTest {
            val bytes = givenAnExportedFileThenALiveDatabaseWithJustOneGoal()

            val result = harness.restore().prepare(harness.source(bytes), BackupHarness.PASSWORD)

            result as PrepareResult.Ready
            assertEquals(BackupCounts(3, 2, 4, 2, 1), result.candidate.fileCounts)
            assertEquals(BackupCounts(0, 0, 0, 0, 1), result.candidate.currentCounts)
            assertEquals(1_765_000_000_000L, result.candidate.header.createdAt)
        }

    @Test
    fun preparingChangesNothingOnTheDevice() =
        runTest {
            val bytes = givenAnExportedFileThenALiveDatabaseWithJustOneGoal()
            val before = harness.dump()

            harness.restore().prepare(harness.source(bytes), BackupHarness.PASSWORD)

            assertEquals(before, harness.dump())
            assertFalse(harness.swapper.isPending)
            assertFalse(preRestoreFile.exists())
            assertEquals(0L, harness.settings.preRestoreSnapshotAt)
        }

    @Test
    fun aWrongPasswordAndACorruptFileAreReportedAsTheirError() =
        runTest {
            val bytes = givenAnExportedFileThenALiveDatabaseWithJustOneGoal()
            val restore = harness.restore()

            assertEquals(
                PrepareResult.Failed(BackupError.WrongPassword),
                restore.prepare(harness.source(bytes), "sai mật khẩu"),
            )
            assertEquals(
                PrepareResult.Failed(BackupError.Corrupt),
                restore.prepare(harness.source(bytes.copyOf(bytes.size / 2)), BackupHarness.PASSWORD),
            )
        }

    @Test
    fun confirmingSavesTheCurrentDataStagesTheFileLeavesANoticeAndRestarts() =
        runTest {
            val bytes = givenAnExportedFileThenALiveDatabaseWithJustOneGoal()
            val beforeRestore = harness.dump()
            harness.restart.finishSwap = false
            val restore = harness.restore()
            val ready = restore.prepare(harness.source(bytes), BackupHarness.PASSWORD) as PrepareResult.Ready

            val result = restore.confirm(ready.candidate, "aha-backup-2026-12-08.aha")

            assertEquals(ConfirmResult.Staged, result)
            assertEquals(beforeRestore, harness.dump(preRestoreFile))
            assertEquals(harness.clock.now, harness.settings.preRestoreSnapshotAt)
            assertTrue(harness.swapper.isPending)
            assertEquals(RestoreNotice.Restored("aha-backup-2026-12-08.aha"), harness.settings.restoreNotice)
            assertEquals(1, harness.restart.restarts)
            assertEquals(emptyList<String>(), harness.workDir.list()!!.toList())
        }

    @Test
    fun aSelfBackupThatFailsStopsTheRestoreBeforeAnythingIsStaged() =
        runTest {
            val bytes = givenAnExportedFileThenALiveDatabaseWithJustOneGoal()
            val restore = harness.restore()
            val ready = restore.prepare(harness.source(bytes), BackupHarness.PASSWORD) as PrepareResult.Ready
            File(harness.liveDb.path + "-wal").delete()
            harness.liveDb.delete()
            harness.liveDb.mkdirs() // a directory where the database file should be: snapshotting it fails

            val result = restore.confirm(ready.candidate, "x.aha")

            assertEquals(ConfirmResult.Failed, result)
            assertFalse(harness.swapper.isPending)
            assertFalse(File(harness.liveDb.parentFile, "${harness.liveDb.name}.restore").exists())
            assertEquals(0L, harness.settings.preRestoreSnapshotAt)
            assertEquals(null, harness.settings.restoreNotice)
            assertEquals(0, harness.restart.restarts)
            assertEquals(emptyList<String>(), harness.workDir.list()!!.toList())
        }

    @Test
    fun aFailedSelfBackupKeepsTheOlderOne() =
        runTest {
            val bytes = givenAnExportedFileThenALiveDatabaseWithJustOneGoal()
            preRestoreFile.writeText("older self-backup")
            harness.settings.preRestoreSnapshotAt = 5L
            val restore = harness.restore()
            val ready = restore.prepare(harness.source(bytes), BackupHarness.PASSWORD) as PrepareResult.Ready
            harness.liveDb.delete()
            File(harness.liveDb.path + "-wal").delete()
            harness.liveDb.mkdirs()

            restore.confirm(ready.candidate, "x.aha")

            assertEquals("older self-backup", preRestoreFile.readText())
            assertEquals(5L, harness.settings.preRestoreSnapshotAt)
        }

    @Test
    fun cancellingDeletesTheVerifiedCopy() =
        runTest {
            val bytes = givenAnExportedFileThenALiveDatabaseWithJustOneGoal()
            val restore = harness.restore()
            val ready = restore.prepare(harness.source(bytes), BackupHarness.PASSWORD) as PrepareResult.Ready
            assertEquals(1, harness.workDir.list()!!.size)

            restore.cancel(ready.candidate)

            assertEquals(emptyList<String>(), harness.workDir.list()!!.toList())
            assertFalse(harness.swapper.isPending)
        }
}
