package com.aha.wealth.core.database

import androidx.room3.Database
import androidx.room3.RoomDatabase
import com.aha.wealth.data.asset.AssetCategoryEntity
import com.aha.wealth.data.asset.AssetDao
import com.aha.wealth.data.asset.AssetEntity
import com.aha.wealth.data.asset.CategoryDao
import com.aha.wealth.data.asset.ValuationEntity
import com.aha.wealth.data.csvimport.ImportDao
import com.aha.wealth.data.goal.GoalAllocationEntity
import com.aha.wealth.data.goal.GoalDao
import com.aha.wealth.data.goal.GoalEntity
import com.aha.wealth.data.platform.PlatformDao
import com.aha.wealth.data.platform.PlatformEntity
import com.aha.wealth.data.quickupdate.QuickUpdateDao
import com.aha.wealth.data.quickupdate.QuickUpdateEntity
import com.aha.wealth.data.settings.AppSettingDao
import com.aha.wealth.data.settings.AppSettingEntity
import com.aha.wealth.data.transaction.TransactionDao
import com.aha.wealth.data.transaction.TransactionEntity

/** The schema version, also shown as "Cấu trúc dữ liệu" in the settings. */
const val AHA_DATABASE_VERSION = 9

@Database(
    entities = [
        PlatformEntity::class,
        AssetCategoryEntity::class,
        AssetEntity::class,
        ValuationEntity::class,
        QuickUpdateEntity::class,
        AppSettingEntity::class,
        GoalEntity::class,
        GoalAllocationEntity::class,
        TransactionEntity::class,
    ],
    version = AHA_DATABASE_VERSION,
    exportSchema = true,
)
abstract class AhaDatabase : RoomDatabase() {
    abstract fun platformDao(): PlatformDao

    abstract fun assetDao(): AssetDao

    abstract fun categoryDao(): CategoryDao

    abstract fun quickUpdateDao(): QuickUpdateDao

    abstract fun appSettingDao(): AppSettingDao

    abstract fun goalDao(): GoalDao

    abstract fun transactionDao(): TransactionDao

    abstract fun importDao(): ImportDao
}
