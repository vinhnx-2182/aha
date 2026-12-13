package com.aha.wealth.data.quickupdate

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import com.aha.wealth.data.asset.ValuationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface QuickUpdateDao {
    @Insert
    suspend fun insert(entity: QuickUpdateEntity)

    @Insert
    suspend fun insertValuations(entities: List<ValuationEntity>)

    @Query("DELETE FROM valuation WHERE id IN (:ids)")
    suspend fun deleteValuations(ids: List<String>)

    @Query("SELECT * FROM quick_update WHERE id = :id")
    suspend fun get(id: String): QuickUpdateEntity?

    /** R2 of F-019: when the owner last saved a quick update, whatever day it was for; null when never. */
    @Query("SELECT MAX(saved_at) FROM quick_update")
    suspend fun latestSavedAt(): Long?

    /** D7 of F-007: the quick update of the newest day, the last saved one when two share it. */
    @Query("SELECT * FROM quick_update ORDER BY valuation_date DESC, saved_at DESC LIMIT 1")
    fun observeLatest(): Flow<QuickUpdateEntity?>

    /** F-101: each day a quick update was made for, oldest first. */
    @Query("SELECT DISTINCT valuation_date FROM quick_update ORDER BY valuation_date")
    fun observeValuationDays(): Flow<List<Long>>

    /** U10 and V2: the quick update, the removal of the replaced valuations and the new ones, all or nothing. */
    @Transaction
    suspend fun save(
        quickUpdate: QuickUpdateEntity,
        valuations: List<ValuationEntity>,
        replacedIds: List<String>,
    ) {
        insert(quickUpdate)
        if (replacedIds.isNotEmpty()) deleteValuations(replacedIds)
        insertValuations(valuations)
    }
}
