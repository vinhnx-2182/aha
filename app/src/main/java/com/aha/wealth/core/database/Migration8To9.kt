package com.aha.wealth.core.database

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/** F-101: real estate no longer counts as an investment (PS1). Data only; the schema does not change. */
object Migration8To9 : Migration(8, 9) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("UPDATE `asset_category` SET `counts_as_investment` = 0 WHERE `id` = 'real_estate'")
    }
}
