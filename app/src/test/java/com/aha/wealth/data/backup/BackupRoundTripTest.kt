package com.aha.wealth.data.backup

import android.content.Context
import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.aha.wealth.core.database.AhaDatabase
import com.aha.wealth.core.security.DeviceSettingsStore
import com.aha.wealth.domain.backup.ConfirmResult
import com.aha.wealth.domain.backup.PrepareResult
import com.aha.wealth.domain.backup.UndoResult
import com.aha.wealth.domain.lock.PinRecord
import com.aha.wealth.domain.settings.ThemeMode
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** B9 of F-017: export, wipe, restore, compare every row of every table; then undo. */
@RunWith(RobolectricTestRunner::class)
class BackupRoundTripTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val harness = BackupHarness(context, "round-trip")

    @get:Rule
    val helper =
        MigrationTestHelper(
            instrumentation = InstrumentationRegistry.getInstrumentation(),
            file = harness.liveDb,
            driver = BundledSQLiteDriver(),
            databaseClass = AhaDatabase::class,
        )

    private fun wipe() {
        BundledSQLiteDriver().open(harness.liveDb.absolutePath).use { connection ->
            listOf(
                "goal_allocation",
                "valuation",
                "asset_transaction",
                "quick_update",
                "asset",
                "goal",
                "platform",
                "asset_category",
                "app_setting",
            ).forEach { connection.prepare("DELETE FROM $it").use { statement -> statement.step() } }
        }
    }

    @Test
    fun everyRowOfEveryTableComesBackAndUndoBringsTheWipedStateBack() =
        runTest {
            helper.createDatabase(9).use { it.insertSampleData() }
            val original = harness.dump()
            assertTrue(original.values.all { it.isNotEmpty() })
            assertEquals(9, original.size)
            val bytes = harness.exportBytes()
            wipe()
            val wiped = harness.dump()
            assertTrue(wiped.values.all { it.isEmpty() })
            val store = DeviceSettingsStore(context)
            store.pin = PinRecord(byteArrayOf(1, 2, 3), byteArrayOf(4, 5, 6), 100_000)
            store.biometricEnabled = true
            store.setThemeMode(ThemeMode.DARK)

            val restore = harness.restore()
            val ready = restore.prepare(harness.source(bytes), BackupHarness.PASSWORD) as PrepareResult.Ready
            assertEquals(ConfirmResult.Staged, restore.confirm(ready.candidate, "aha-backup.aha"))

            assertEquals(original, harness.dump())
            assertEquals(1, store.pin!!.hash[0].toInt())
            assertTrue(store.biometricEnabled)
            assertEquals(ThemeMode.DARK, DeviceSettingsStore(context).themeMode.value)

            assertEquals(UndoResult.Undone, harness.undo()())

            assertEquals(wiped, harness.dump())
            assertEquals(2, harness.restart.restarts)
        }

    @Test
    fun aSecondRestoreReplacesTheSelfBackupOfTheFirst() =
        runTest {
            helper.createDatabase(9).use { it.insertSampleData() }
            val bytes = harness.exportBytes()
            val original = harness.dump()
            val restore = harness.restore()
            val first = restore.prepare(harness.source(bytes), BackupHarness.PASSWORD) as PrepareResult.Ready
            restore.confirm(first.candidate, "a.aha")
            wipe()
            val wiped = harness.dump()

            val second = restore.prepare(harness.source(bytes), BackupHarness.PASSWORD) as PrepareResult.Ready
            restore.confirm(second.candidate, "a.aha")
            assertEquals(original, harness.dump())

            harness.undo()()
            assertEquals(wiped, harness.dump())
        }
}
