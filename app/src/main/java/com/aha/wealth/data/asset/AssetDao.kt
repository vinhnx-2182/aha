package com.aha.wealth.data.asset

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Update
import com.aha.wealth.data.goal.GoalAllocationEntity
import kotlinx.coroutines.flow.Flow

internal const val WITH_CURRENT_VALUATION =
    "SELECT a.*, v.id AS current_id, v.asset_id AS current_asset_id, " +
        "v.valuation_date AS current_valuation_date, v.quantity AS current_quantity, " +
        "v.unit_price AS current_unit_price, v.value AS current_value, v.currency AS current_currency, " +
        "v.source AS current_source, v.created_at AS current_created_at, " +
        "v.quick_update_id AS current_quick_update_id " +
        "FROM asset a JOIN valuation v ON v.id = (SELECT id FROM valuation WHERE asset_id = a.id " +
        "ORDER BY valuation_date DESC, created_at DESC LIMIT 1)"

/** D7 of F-007 (W3 of F-010): each asset's latest valuation up to a day, with what W4 needs to count it. */
internal const val VALUES_ON_DAY =
    "SELECT a.id AS asset_id, a.status AS status, a.stopped_at AS stopped_at, v.value AS value " +
        "FROM asset a JOIN valuation v ON v.id = (SELECT id FROM valuation WHERE asset_id = a.id " +
        "AND valuation_date <= :epochDay ORDER BY valuation_date DESC, created_at DESC LIMIT 1)"

/** F-010: every valuation with what W4 needs about its asset, sorted by asset, then date, then creation (A8). */
internal const val VALUATION_TIMELINE =
    "SELECT a.id AS asset_id, a.status AS status, a.stopped_at AS stopped_at, " +
        "v.valuation_date AS valuation_date, v.value AS value " +
        "FROM asset a JOIN valuation v ON v.asset_id = a.id ORDER BY a.id, v.valuation_date, v.created_at"

@Dao
interface AssetDao {
    @Query("SELECT * FROM asset_category ORDER BY sort_order")
    suspend fun categories(): List<AssetCategoryEntity>

    @Insert
    suspend fun insertAsset(entity: AssetEntity)

    @Insert
    suspend fun insertValuation(entity: ValuationEntity)

    @Insert
    suspend fun insertGoalAllocations(allocations: List<GoalAllocationEntity>)

    /** A new asset, its first valuation and its goal shares: all stored or none (F-002 S6c). */
    @Transaction
    suspend fun insertAssetWithValuation(
        asset: AssetEntity,
        valuation: ValuationEntity,
        allocations: List<GoalAllocationEntity> = emptyList(),
    ) {
        insertAsset(asset)
        insertValuation(valuation)
        if (allocations.isNotEmpty()) insertGoalAllocations(allocations)
    }

    @Update
    suspend fun updateAsset(entity: AssetEntity)

    @Query("SELECT * FROM asset WHERE id = :id")
    suspend fun getAsset(id: String): AssetEntity?

    @Query("SELECT * FROM asset WHERE platform_id = :platformId AND name_key = :nameKey AND status = 'TRACKED' LIMIT 1")
    suspend fun findTrackedByName(
        platformId: String,
        nameKey: String,
    ): AssetEntity?

    @Query(WITH_CURRENT_VALUATION)
    fun observeAllWithCurrentValuation(): Flow<List<AssetWithCurrentValuation>>

    @Query("$WITH_CURRENT_VALUATION WHERE a.id = :id")
    fun observeWithCurrentValuation(id: String): Flow<AssetWithCurrentValuation?>

    @Query(VALUES_ON_DAY)
    fun observeValuesOn(epochDay: Long): Flow<List<AssetValueOnRow>>

    @Query(VALUATION_TIMELINE)
    fun observeValuationTimeline(): Flow<List<AssetTimelineRow>>

    @Query("SELECT * FROM valuation ORDER BY asset_id, valuation_date, created_at")
    fun observeAllValuations(): Flow<List<ValuationEntity>>

    @Query("SELECT * FROM valuation WHERE asset_id = :assetId ORDER BY valuation_date DESC, created_at DESC")
    suspend fun valuations(assetId: String): List<ValuationEntity>

    @Query("SELECT * FROM valuation WHERE asset_id = :assetId ORDER BY valuation_date DESC, created_at DESC")
    fun observeValuations(assetId: String): Flow<List<ValuationEntity>>

    @Query("SELECT COUNT(*) FROM valuation WHERE asset_id = :assetId")
    suspend fun valuationCount(assetId: String): Int

    /** R3c of F-019: whether any asset at all is tracked. */
    @Query("SELECT EXISTS(SELECT 1 FROM asset WHERE status = 'TRACKED')")
    suspend fun hasTracked(): Boolean

    @Query("SELECT COUNT(*) FROM asset WHERE platform_id = :platformId AND status = 'TRACKED'")
    suspend fun trackedCount(platformId: String): Int

    @Query("SELECT EXISTS(SELECT 1 FROM asset WHERE platform_id = :platformId)")
    suspend fun hasAnyAsset(platformId: String): Boolean

    @Query("DELETE FROM asset WHERE id = :id")
    suspend fun deleteAsset(id: String)

    @Query("SELECT * FROM valuation WHERE id = :id")
    suspend fun getValuation(id: String): ValuationEntity?

    @Query("SELECT * FROM valuation WHERE asset_id = :assetId AND valuation_date = :epochDay LIMIT 1")
    suspend fun findValuationOn(
        assetId: String,
        epochDay: Long,
    ): ValuationEntity?

    @Update
    suspend fun updateValuation(entity: ValuationEntity)

    @Query("DELETE FROM valuation WHERE id = :id")
    suspend fun deleteValuation(id: String)

    /** V2: the old valuation of the day goes only if the new one is stored. */
    @Transaction
    suspend fun replaceValuation(
        oldId: String,
        entity: ValuationEntity,
    ) {
        deleteValuation(oldId)
        insertValuation(entity)
    }
}
