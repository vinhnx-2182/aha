package com.aha.wealth.data.backup.work

import android.content.Context
import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.ListenableWorker
import androidx.work.ListenableWorker.Result
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import com.aha.wealth.core.database.AhaDatabase
import com.aha.wealth.data.backup.BackupHarness
import com.aha.wealth.data.backup.insertSampleData
import com.aha.wealth.domain.backup.AutoBackupError
import com.aha.wealth.domain.backup.AutoBackupPeriod
import com.aha.wealth.domain.backup.FakeBackupFolder
import com.aha.wealth.domain.backup.FakePasswordVault
import com.aha.wealth.domain.backup.InMemoryAutoBackupSettings
import com.aha.wealth.domain.backup.RunAutoBackupUseCase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import java.time.ZoneOffset

/** B11 of F-017: what the periodic job does with each result of one automatic backup. */
@RunWith(RobolectricTestRunner::class)
class AutoBackupWorkerTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val harness = BackupHarness(context, "auto-worker")
    private val settings = InMemoryAutoBackupSettings()
    private val vault = FakePasswordVault()
    private val folder = FakeBackupFolder()

    @get:Rule
    val helper =
        MigrationTestHelper(
            instrumentation = InstrumentationRegistry.getInstrumentation(),
            file = harness.liveDb,
            driver = BundledSQLiteDriver(),
            databaseClass = AhaDatabase::class,
        )

    private fun configured() {
        runBlocking { helper.createDatabase(9).use { it.insertSampleData() } }
        settings.treeUri = "content://tree/backups"
        settings.period = AutoBackupPeriod.WEEKLY
        settings.sealedPassword = vault.seal(BackupHarness.PASSWORD)
    }

    private fun worker(attempt: Int = 0): AutoBackupWorker =
        TestListenableWorkerBuilder<AutoBackupWorker>(context)
            .setRunAttemptCount(attempt)
            .setWorkerFactory(
                object : WorkerFactory() {
                    override fun createWorker(
                        appContext: Context,
                        workerClassName: String,
                        workerParameters: WorkerParameters,
                    ): ListenableWorker =
                        AutoBackupWorker(
                            appContext,
                            workerParameters,
                            RunAutoBackupUseCase(
                                settings,
                                vault,
                                folder,
                                harness.export(),
                                harness.clock,
                                ZoneOffset.UTC,
                            ),
                            settings,
                        )
                },
            ).build()

    @Test
    fun aSuccessfulRunWritesTheFileAndSucceeds() =
        runBlocking {
            configured()

            val result = worker().doWork()

            assertEquals(Result.success(), result)
            assertEquals(1, folder.names.size)
            assertEquals(harness.clock.now, settings.lastAt)
            assertEquals(harness.clock.now, harness.settings.lastBackupAt)
            assertNull(settings.lastError)
        }

    @Test
    fun aFailedWriteIsRetriedTwiceThenGivenUpUntilTheNextPeriod() =
        runBlocking {
            configured()
            folder.createFailure = IOException("full")

            assertEquals(Result.retry(), worker(attempt = 0).doWork())
            assertEquals(Result.retry(), worker(attempt = 1).doWork())
            assertEquals(Result.failure(), worker(attempt = 2).doWork())
            assertEquals(AutoBackupError.WRITE_FAILED, settings.lastError)
        }

    @Test
    fun aLostFolderPermissionIsNotRetriedBecauseRetryingCannotFixIt() =
        runBlocking {
            configured()
            folder.access = false

            assertEquals(Result.failure(), worker().doWork())
            assertEquals(AutoBackupError.NO_FOLDER_ACCESS, settings.lastError)
            assertEquals(0, folder.creates)
        }

    @Test
    fun aLostKeyIsNotRetriedEither() =
        runBlocking {
            configured()
            vault.clear()

            assertEquals(Result.failure(), worker().doWork())
            assertEquals(AutoBackupError.KEY_INVALID, settings.lastError)
            assertEquals(0, folder.creates)
        }

    @Test
    fun aJobThatOutlivedTheSettingDoesNothing() =
        runBlocking {
            configured()
            settings.period = AutoBackupPeriod.OFF

            assertEquals(Result.success(), worker().doWork())

            assertEquals(0, folder.creates)
            assertEquals(0L, settings.lastAt)
        }
}
