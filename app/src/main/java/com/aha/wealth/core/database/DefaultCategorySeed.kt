package com.aha.wealth.core.database

import androidx.room3.RoomDatabase
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import com.aha.wealth.domain.asset.AssetCategory
import com.aha.wealth.domain.stale.DefaultStaleThresholds

/** The nine default asset groups, written when the database is created. */
object DefaultCategorySeed : RoomDatabase.Callback() {
    class Row(
        val id: String,
        val method: String,
        // NameNormalizer.key of the Vietnamese label in strings.xml, so the domain can block a custom
        // group named like a default one without reading resources (F-004 G2).
        val nameKey: String,
    )

    /** Groups that start outside the portfolio: cash (F-013) and real estate (F-101 PS1). */
    private val NOT_INVESTED = setOf(AssetCategory.CASH_ID, AssetCategory.REAL_ESTATE_ID)

    val rows =
        listOf(
            Row("cash", "TOTAL_VALUE", "tiền mặt"),
            Row("deposit", "TOTAL_VALUE", "tiền gửi"),
            Row("gold", "QUANTITY_PRICE", "vàng"),
            Row("stock", "QUANTITY_PRICE", "cổ phiếu"),
            Row("etf", "QUANTITY_PRICE", "etf"),
            Row("fund", "TOTAL_VALUE", "quỹ mở"),
            Row("bond", "QUANTITY_PRICE", "trái phiếu"),
            Row("real_estate", "TOTAL_VALUE", "bất động sản"),
            Row("other", "TOTAL_VALUE", "tài sản khác"),
        )

    /** The version 2 columns only: migration 1 → 2 runs before the F-004 columns exist. */
    fun insertVersion2(connection: SQLiteConnection) {
        val values =
            rows
                .mapIndexed { index, row -> "('${row.id}', 1, NULL, '${row.method}', ${index + 1})" }
                .joinToString(", ")
        connection.execSQL(
            "INSERT OR IGNORE INTO asset_category (id, is_default, name, default_method, sort_order) VALUES $values",
        )
    }

    private fun insert(
        connection: SQLiteConnection,
        now: Long,
    ) {
        val values =
            rows
                .mapIndexed { index, row ->
                    "('${row.id}', 1, NULL, '${row.method}', ${index + 1}, '${row.nameKey}', 'ACTIVE', NULL, $now, " +
                        "$now, ${DefaultStaleThresholds.of(row.id)}, ${if (row.id in NOT_INVESTED) 0 else 1})"
                }.joinToString(", ")
        connection.execSQL(
            "INSERT OR IGNORE INTO asset_category (id, is_default, name, default_method, sort_order, " +
                "name_key, status, archived_at, created_at, updated_at, stale_after_days, counts_as_investment) " +
                "VALUES $values",
        )
    }

    override suspend fun onCreate(connection: SQLiteConnection) = insert(connection, System.currentTimeMillis())
}
