package com.aha.wealth.data.backup

import android.content.Context
import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.aha.wealth.core.database.AhaDatabase
import com.aha.wealth.domain.backup.BackupCounts
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BackupCounterTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val file = context.getDatabasePath("backup-counter.db")

    @get:Rule
    val helper =
        MigrationTestHelper(
            instrumentation = InstrumentationRegistry.getInstrumentation(),
            file = file,
            driver = BundledSQLiteDriver(),
            databaseClass = AhaDatabase::class,
        )

    @Test
    fun countsTheRowsOfEveryTableTheBackupScreensShow() =
        runTest {
            helper.createDatabase(9).use { it.insertSampleData() }

            val counts = BackupCounter().count(file)

            assertEquals(BackupCounts(assets = 3, platforms = 2, valuations = 4, transactions = 2, goals = 1), counts)
        }

    @Test
    fun anEmptyDatabaseHasNothingToCount() =
        runTest {
            helper.createDatabase(9).close()

            assertEquals(BackupCounts(0, 0, 0, 0, 0), BackupCounter().count(file))
        }
}
