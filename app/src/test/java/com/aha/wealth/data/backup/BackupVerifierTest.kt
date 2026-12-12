package com.aha.wealth.data.backup

import android.content.Context
import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.aha.wealth.core.database.AhaDatabase
import com.aha.wealth.domain.backup.BackupCounts
import com.aha.wealth.domain.backup.BackupError
import com.aha.wealth.domain.backup.BackupHeader
import com.aha.wealth.domain.backup.BackupSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
class BackupVerifierTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val fixtureFile = context.getDatabasePath("verifier-fixture.db")
    private val liveDb = context.getDatabasePath("aha.db").apply { parentFile!!.mkdirs() }
    private val workDir = File(context.cacheDir, "verifier-work").apply { mkdirs() }
    private val format = BackupFileFormat(BackupCipher(iterations = 1_000))
    private val snapshotter = DatabaseSnapshotter()
    private val password = "mật khẩu 123"

    @get:Rule
    val helper =
        MigrationTestHelper(
            instrumentation = InstrumentationRegistry.getInstrumentation(),
            file = fixtureFile,
            driver = BundledSQLiteDriver(),
            databaseClass = AhaDatabase::class,
        )

    private fun verifier(current: Int = 9) =
        BackupVerifier(
            context,
            format,
            snapshotter,
            BackupCounter(),
            BackupPaths(liveDb, workDir, workDir),
            { current },
            Dispatchers.Unconfined,
        )

    private fun backupOf(
        db: File,
        schemaVersion: Int,
        pw: String = password,
    ): ByteArray {
        val snapshot = File(workDir.parentFile, "fixture-snapshot.db")
        snapshotter.snapshot(db, snapshot)
        val body = snapshot.readBytes().also { snapshot.delete() }
        return ByteArrayOutputStream().also { format.write(it, body, pw, schemaVersion, 99L) }.toByteArray()
    }

    private fun sourceOf(bytes: ByteArray) = BackupSource { ByteArrayInputStream(bytes) }

    private fun File.sha256() = MessageDigest.getInstance("SHA-256").digest(readBytes()).toList()

    private fun SQLiteConnection.scalar(sql: String): String =
        prepare(sql).use {
            it.step()
            it.getText(0)
        }

    private fun assertNothingLeftInWorkDirExcept(keep: File? = null) {
        assertEquals(listOfNotNull(keep?.name), workDir.list()!!.toList())
    }

    @Test
    fun aGoodFileIsVerifiedCountedAndReadyToSwapIn() =
        runTest {
            helper.createDatabase(9).use { it.insertSampleData() }
            val bytes = backupOf(fixtureFile, schemaVersion = 9)

            val result = verifier().verify(sourceOf(bytes), password)

            result as VerifyResult.Verified
            assertEquals(BackupHeader(9, 99L), result.header)
            assertEquals(BackupCounts(3, 2, 4, 2, 1), result.counts)
            assertTrue(snapshotter.isIntact(result.file))
            assertEquals(BackupCounts(3, 2, 4, 2, 1), BackupCounter().count(result.file))
            assertEquals(false, File(result.file.path + "-wal").exists())
            assertNothingLeftInWorkDirExcept(result.file)
        }

    @Test
    fun aBackupFromSchemaVersion2IsUpgradedToVersion9() =
        runTest {
            helper.createDatabase(2).use { connection ->
                connection.execSQL(
                    "INSERT INTO platform VALUES ('vcb', 'VCB', 'vcb', 'BANK', NULL, 'ACTIVE', NULL, 1, 2)",
                )
                connection.execSQL("INSERT INTO asset_category VALUES ('cash', 1, NULL, 'TOTAL_VALUE', 1)")
                connection.execSQL(
                    "INSERT INTO asset VALUES ('a', 'Tiền gửi', 'tiền gửi', 'cash', 'vcb', 'TOTAL_VALUE', " +
                        "NULL, 'VND', NULL, NULL, 'TRACKED', NULL, 3, 4)",
                )
                connection.execSQL(
                    "INSERT INTO valuation VALUES ('v', 'a', 20000, NULL, NULL, '5000', 'VND', 'MANUAL', 5)",
                )
            }
            val bytes = backupOf(fixtureFile, schemaVersion = 2)

            val result = verifier().verify(sourceOf(bytes), password)

            result as VerifyResult.Verified
            assertEquals(2, result.header.schemaVersion)
            assertEquals(BackupCounts(1, 1, 1, 0, 0), result.counts)
            BundledSQLiteDriver().open(result.file.absolutePath).use { connection ->
                assertEquals("9", connection.scalar("PRAGMA user_version"))
                val hasTransactions = "SELECT COUNT(*) FROM sqlite_master WHERE name = 'asset_transaction'"
                assertEquals("1", connection.scalar(hasTransactions))
                assertEquals("Tiền gửi", connection.scalar("SELECT name FROM asset"))
            }
            assertNothingLeftInWorkDirExcept(result.file)
        }

    @Test
    fun aWrongPasswordIsReportedAndNothingIsLeftBehind() =
        runTest {
            helper.createDatabase(9).close()

            val result = verifier().verify(sourceOf(backupOf(fixtureFile, 9)), "sai mật khẩu")

            assertEquals(VerifyResult.Failed(BackupError.WrongPassword), result)
            assertNothingLeftInWorkDirExcept()
        }

    @Test
    fun aSpreadsheetIsNotAnAhaFile() =
        runTest {
            val result = verifier().verify(sourceOf(byteArrayOf(0x50, 0x4B, 3, 4) + ByteArray(500)), password)

            assertEquals(VerifyResult.Failed(BackupError.NotAhaFile), result)
            assertNothingLeftInWorkDirExcept()
        }

    @Test
    fun aTruncatedFileIsCorrupt() =
        runTest {
            helper.createDatabase(9).close()
            val bytes = backupOf(fixtureFile, 9)

            val result = verifier().verify(sourceOf(bytes.copyOf(bytes.size / 2)), password)

            assertEquals(VerifyResult.Failed(BackupError.Corrupt), result)
            assertNothingLeftInWorkDirExcept()
        }

    @Test
    fun aFileFromANewerAppIsRefusedEvenIfTheCallerSkippedTheInspection() =
        runTest {
            helper.createDatabase(9).close()

            val result = verifier(current = 7).verify(sourceOf(backupOf(fixtureFile, 9)), password)

            assertEquals(VerifyResult.Failed(BackupError.NewerApp), result)
            assertNothingLeftInWorkDirExcept()
        }

    @Test
    fun aBodyThatIsNotADatabaseIsCorrupt() =
        runTest {
            val body = ByteArray(8_192) { 5 }
            val bytes = ByteArrayOutputStream().also { format.write(it, body, password, 9, 1L) }.toByteArray()

            val result = verifier().verify(sourceOf(bytes), password)

            assertEquals(VerifyResult.Failed(BackupError.Corrupt), result)
            assertNothingLeftInWorkDirExcept()
        }

    @Test
    fun aDatabaseThatFailsItsForeignKeyCheckIsCorrupt() =
        runTest {
            helper.createDatabase(9).use { connection ->
                connection.execSQL(
                    "INSERT INTO asset (id, name, name_key, category_id, platform_id, valuation_method, currency, " +
                        "status, created_at, updated_at) " +
                        "VALUES ('a', 'x', 'x', 'nope', 'nope', 'TOTAL_VALUE', 'VND', 'TRACKED', 1, 1)",
                )
            }

            val result = verifier().verify(sourceOf(backupOf(fixtureFile, 9)), password)

            assertEquals(VerifyResult.Failed(BackupError.Corrupt), result)
            assertNothingLeftInWorkDirExcept()
        }

    @Test
    fun aDatabaseWhoseMigrationFailsIsCorrupt() =
        runTest {
            BundledSQLiteDriver().open(fixtureFile.absolutePath).use { it.execSQL("PRAGMA user_version = 2") }

            val result = verifier().verify(sourceOf(backupOf(fixtureFile, 2)), password)

            assertEquals(VerifyResult.Failed(BackupError.Corrupt), result)
            assertNothingLeftInWorkDirExcept()
        }

    @Test
    fun theLiveDatabaseIsNeverTouched() =
        runTest {
            helper.createDatabase(9).use { it.insertSampleData() }
            snapshotter.snapshot(fixtureFile, liveDb)
            val before = liveDb.sha256()
            val bytes = backupOf(fixtureFile, 9)

            verifier().verify(sourceOf(bytes), password)
            verifier().verify(sourceOf(bytes), "sai mật khẩu")
            verifier().verify(sourceOf(bytes.copyOf(200)), password)

            assertEquals(before, liveDb.sha256())
            assertEquals(false, File(liveDb.path + "-wal").exists())
        }
}
