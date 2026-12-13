package com.aha.wealth.core.database

import android.content.Context
import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * F-013: version 8 adds `asset_category.counts_as_investment` (0 for cash, 1 for every other group) and the empty
 * `asset_transaction` table; existing rows stay as they were.
 */
@RunWith(RobolectricTestRunner::class)
class Migration7To8Test {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @get:Rule
    val helper =
        MigrationTestHelper(
            instrumentation = InstrumentationRegistry.getInstrumentation(),
            file = context.getDatabasePath("migration-7-8.db"),
            driver = BundledSQLiteDriver(),
            databaseClass = AhaDatabase::class,
        )

    private fun SQLiteConnection.category(
        id: String,
        isDefault: Int,
        sortOrder: Int,
    ) = execSQL(
        "INSERT INTO asset_category (id, is_default, name, default_method, sort_order, name_key, status, " +
            "created_at, updated_at, stale_after_days) VALUES ('$id', $isDefault, NULL, 'TOTAL_VALUE', $sortOrder, " +
            "'$id', 'ACTIVE', 1, 1, 35)",
    )

    @Test
    fun migratingFromVersion7MarksCashAsNotInvestedAndAddsAnEmptyTransactionTable() =
        runTest {
            helper.createDatabase(7).use { connection ->
                connection.execSQL(
                    "INSERT INTO platform VALUES ('vcb', 'VCB', 'vcb', 'BANK', NULL, 'ACTIVE', NULL, 1, 2)",
                )
                connection.category("cash", 1, 1)
                connection.category("fund", 1, 2)
                connection.category("custom", 0, 3)
                connection.execSQL(
                    "INSERT INTO asset (id, name, name_key, category_id, platform_id, valuation_method, currency, " +
                        "cost_basis, status, created_at, updated_at) VALUES ('b', 'Quỹ B', 'quỹ b', 'fund', 'vcb', " +
                        "'TOTAL_VALUE', 'VND', '45000000', 'TRACKED', 1, 2)",
                )
                connection.execSQL(
                    "INSERT INTO valuation (id, asset_id, valuation_date, value, currency, source, created_at) " +
                        "VALUES ('v', 'b', 20000, '50000000', 'VND', 'MANUAL', 1)",
                )
            }

            helper.runMigrationsAndValidate(8, listOf(Migration7To8)).use { connection ->
                assertEquals(
                    listOf("cash|0", "custom|1", "fund|1"),
                    connection.rows("SELECT id, counts_as_investment FROM asset_category ORDER BY id"),
                )
                assertEquals(emptyList<String>(), connection.rows("SELECT * FROM asset_transaction"))
                assertEquals(listOf("b|Quỹ B|45000000"), connection.rows("SELECT id, name, cost_basis FROM asset"))
                assertEquals(listOf("v|50000000"), connection.rows("SELECT id, value FROM valuation"))
                connection.execSQL(
                    "INSERT INTO asset_transaction VALUES ('t', 'b', NULL, 'DEPOSIT', 20001, NULL, NULL, NULL, " +
                        "'10000000', 0, '10000000', 'VND', NULL, 'ACTIVE', NULL, 1, 1)",
                )
                assertEquals(listOf("t|DEPOSIT"), connection.rows("SELECT id, type FROM asset_transaction"))
            }
        }

    private fun SQLiteConnection.rows(sql: String): List<String> =
        prepare(sql).use { statement ->
            buildList {
                while (statement.step()) {
                    add(
                        (0 until statement.getColumnCount()).joinToString("|") {
                            if (statement.isNull(it)) "null" else statement.getText(it)
                        },
                    )
                }
            }
        }
}
