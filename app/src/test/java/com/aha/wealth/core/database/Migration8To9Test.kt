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

/** F-101: version 9 turns "counts as investment" off for real estate; nothing else changes. */
@RunWith(RobolectricTestRunner::class)
class Migration8To9Test {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @get:Rule
    val helper =
        MigrationTestHelper(
            instrumentation = InstrumentationRegistry.getInstrumentation(),
            file = context.getDatabasePath("migration-8-9.db"),
            driver = BundledSQLiteDriver(),
            databaseClass = AhaDatabase::class,
        )

    private fun SQLiteConnection.category(
        id: String,
        isDefault: Int,
        sortOrder: Int,
        countsAsInvestment: Int,
    ) = execSQL(
        "INSERT INTO asset_category (id, is_default, name, default_method, sort_order, name_key, status, " +
            "created_at, updated_at, stale_after_days, counts_as_investment) VALUES ('$id', $isDefault, NULL, " +
            "'TOTAL_VALUE', $sortOrder, '$id', 'ACTIVE', 1, 1, 35, $countsAsInvestment)",
    )

    @Test
    fun migratingFromVersion8TurnsOffRealEstateOnly() =
        runTest {
            helper.createDatabase(8).use { connection ->
                connection.execSQL(
                    "INSERT INTO platform VALUES ('vcb', 'VCB', 'vcb', 'BANK', NULL, 'ACTIVE', NULL, 1, 2)",
                )
                DefaultCategorySeedV8.insert(connection)
                connection.category("custom_on", 0, 10, 1)
                connection.category("custom_off", 0, 11, 0)
                connection.execSQL(
                    "INSERT INTO asset (id, name, name_key, category_id, platform_id, valuation_method, currency, " +
                        "cost_basis, status, created_at, updated_at) VALUES ('a', 'Căn hộ', 'căn hộ', " +
                        "'real_estate', 'vcb', 'TOTAL_VALUE', 'VND', NULL, 'TRACKED', 1, 2)",
                )
                connection.execSQL(
                    "INSERT INTO valuation (id, asset_id, valuation_date, value, currency, source, created_at) " +
                        "VALUES ('v', 'a', 20000, '2500000000', 'VND', 'MANUAL', 1)",
                )
                connection.execSQL("INSERT INTO quick_update VALUES ('q', 20000, 3, 1, 0)")
                connection.execSQL("INSERT INTO app_setting VALUES ('hide_amounts', 'true')")
                connection.execSQL(
                    "INSERT INTO goal (id, name, name_key, target_amount, currency, status, created_at, updated_at) " +
                        "VALUES ('g', 'Nhà', 'nhà', '3000000000', 'VND', 'ACTIVE', 1, 2)",
                )
                connection.execSQL("INSERT INTO goal_allocation VALUES ('g', 'a', 100, 1, 2)")
                connection.execSQL(
                    "INSERT INTO asset_transaction (id, asset_id, type, transaction_date, amount, external_money, " +
                        "currency, status, created_at, updated_at) VALUES ('t', 'a', 'DEPOSIT', 20000, " +
                        "'100000000', 1, 'VND', 'ACTIVE', 1, 2)",
                )
            }

            helper.runMigrationsAndValidate(9, listOf(Migration8To9)).use { connection ->
                assertEquals(
                    listOf(
                        "bond|1",
                        "cash|0",
                        "custom_off|0",
                        "custom_on|1",
                        "deposit|1",
                        "etf|1",
                        "fund|1",
                        "gold|1",
                        "other|1",
                        "real_estate|0",
                        "stock|1",
                    ),
                    connection.rows("SELECT id, counts_as_investment FROM asset_category ORDER BY id"),
                )
                assertEquals(listOf("11"), connection.rows("SELECT COUNT(*) FROM asset_category"))
                assertEquals(listOf("1"), connection.rows("SELECT COUNT(*) FROM platform"))
                assertEquals(listOf("a|Căn hộ"), connection.rows("SELECT id, name FROM asset"))
                assertEquals(listOf("v|2500000000"), connection.rows("SELECT id, value FROM valuation"))
                listOf("quick_update", "app_setting", "goal", "goal_allocation", "asset_transaction").forEach {
                    assertEquals(it, listOf("1"), connection.rows("SELECT COUNT(*) FROM $it"))
                }
            }
        }

    @Test
    fun aNewDatabaseSeedsCashAndRealEstateAsNotInvested() =
        runTest {
            helper.createDatabase(9).use { connection ->
                DefaultCategorySeed.onCreate(connection)
                assertEquals(
                    listOf("cash", "real_estate"),
                    connection.rows("SELECT id FROM asset_category WHERE counts_as_investment = 0 ORDER BY id"),
                )
                assertEquals(listOf("9"), connection.rows("SELECT COUNT(*) FROM asset_category"))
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

    /** The nine default groups as a v1.0.0 database holds them: only cash is not invested. */
    private object DefaultCategorySeedV8 {
        fun insert(connection: SQLiteConnection) {
            DefaultCategorySeed.rows.forEachIndexed { index, row ->
                connection.execSQL(
                    "INSERT INTO asset_category (id, is_default, name, default_method, sort_order, name_key, " +
                        "status, created_at, updated_at, stale_after_days, counts_as_investment) VALUES " +
                        "('${row.id}', 1, NULL, '${row.method}', ${index + 1}, '${row.nameKey}', 'ACTIVE', 1, 1, 35, " +
                        "${if (row.id == "cash") 0 else 1})",
                )
            }
        }
    }
}
