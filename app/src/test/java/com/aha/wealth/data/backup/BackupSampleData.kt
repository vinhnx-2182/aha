package com.aha.wealth.data.backup

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/** Rows in every table of the version 9 schema: 2 platforms, 3 assets, 4 valuations, 2 transactions, 1 goal. */
fun SQLiteConnection.insertSampleData() {
    execSQL("INSERT INTO platform VALUES ('vcb', 'VCB', 'vcb', 'BANK', NULL, 'ACTIVE', NULL, 1, 2)")
    execSQL("INSERT INTO platform VALUES ('ssi', 'SSI', 'ssi', 'SECURITIES', 'ghi chú', 'ACTIVE', NULL, 3, 4)")
    execSQL(
        "INSERT INTO asset_category VALUES ('cash', 1, NULL, 'TOTAL_VALUE', 1, 'cash', 'ACTIVE', NULL, 1, 1, 35, 0)",
    )
    execSQL(
        "INSERT INTO asset_category VALUES ('fund', 1, NULL, 'TOTAL_VALUE', 2, 'fund', 'ACTIVE', NULL, 1, 1, 35, 1)",
    )
    execSQL("INSERT INTO quick_update VALUES ('q1', 20000, 5, 2, 1)")
    execSQL("INSERT INTO app_setting VALUES ('amounts_hidden', 'true')")
    for ((id, category, platform, name) in listOf(
        listOf("a1", "cash", "vcb", "Tiền gửi"),
        listOf("a2", "fund", "ssi", "Quỹ B"),
        listOf("a3", "fund", "ssi", "Cổ phiếu 'X'"),
    )) {
        execSQL(
            "INSERT INTO asset (id, name, name_key, category_id, platform_id, valuation_method, unit, currency, " +
                "cost_basis, note, status, stopped_at, created_at, updated_at) VALUES ('$id', '${name.replace(
                    "'",
                    "''",
                )}', " +
                "'${name.lowercase().replace("'", "''")}', '$category', '$platform', 'TOTAL_VALUE', NULL, 'VND', " +
                "'45000000', NULL, 'TRACKED', NULL, 6, 7)",
        )
    }
    for ((id, assetId, quickUpdate) in listOf(
        Triple("v1", "a1", "'q1'"),
        Triple("v2", "a2", "'q1'"),
        Triple("v3", "a2", "NULL"),
        Triple("v4", "a3", "NULL"),
    )) {
        execSQL(
            "INSERT INTO valuation VALUES ('$id', '$assetId', 20000, NULL, NULL, '50000000', 'VND', 'MANUAL', 8, " +
                "$quickUpdate)",
        )
    }
    execSQL(
        "INSERT INTO goal VALUES ('g1', 'Nhà', 'nha', '1000000000', 'VND', '2030-12', 'mua nhà', 'ACTIVE', " +
            "NULL, 9, 10)",
    )
    execSQL("INSERT INTO goal_allocation VALUES ('g1', 'a2', 40, 11, 12)")
    execSQL(
        "INSERT INTO asset_transaction VALUES ('t1', 'a2', NULL, 'DEPOSIT', 20001, NULL, NULL, NULL, '10000000', 0, " +
            "'10000000', 'VND', NULL, 'ACTIVE', NULL, 13, 14)",
    )
    execSQL(
        "INSERT INTO asset_transaction VALUES ('t2', 'a3', 'a2', 'TRANSFER', 20002, '2', '5000000', '1000', " +
            "'10000000', 0, NULL, 'VND', 'ghi chú', 'ACTIVE', NULL, 15, 16)",
    )
}
