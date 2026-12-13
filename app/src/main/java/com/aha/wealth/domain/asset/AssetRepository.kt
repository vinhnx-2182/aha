package com.aha.wealth.domain.asset

import kotlinx.coroutines.flow.Flow
import java.math.BigDecimal
import java.time.LocalDate

interface AssetRepository {
    fun observeAll(): Flow<List<AssetWithValue>>

    fun observeById(id: String): Flow<AssetWithValue?>

    fun observeValuations(assetId: String): Flow<List<Valuation>>

    /** W3 of F-010: each asset's latest valuation up to [day]; an asset with none by then has no row. */
    fun observeValuesOn(day: LocalDate): Flow<List<AssetValueOn>>

    /** F-010: every valuation of every asset, stopped ones too, for the monthly history (W1–W4). */
    fun observeValuationTimeline(): Flow<List<AssetTimeline>>

    /** F-101: every valuation of every asset, sorted by asset, then day, then creation. */
    fun observeAllValuations(): Flow<List<Valuation>>

    suspend fun get(id: String): Asset?

    suspend fun valuationCount(assetId: String): Int

    suspend fun findTrackedByName(
        platformId: String,
        nameKey: String,
    ): Asset?

    /** Stores the asset, its first valuation and its goal shares (goal id to percent) all or nothing. */
    suspend fun create(
        asset: Asset,
        firstValuation: Valuation,
        allocations: Map<String, Int> = emptyMap(),
    )

    suspend fun update(asset: Asset)

    /** Removes the asset and, by cascade, its valuations. */
    suspend fun delete(id: String)

    suspend fun getValuation(id: String): Valuation?

    suspend fun findValuationOn(
        assetId: String,
        date: LocalDate,
    ): Valuation?

    /** Adds [valuation]; the valuation [replacingId] names is removed in the same transaction (V2). */
    suspend fun addValuation(
        valuation: Valuation,
        replacingId: String? = null,
    )

    suspend fun updateValuation(valuation: Valuation)

    suspend fun deleteValuation(id: String)
}

data class AssetWithValue(
    val asset: Asset,
    val current: Valuation,
)

/** What one asset was worth on a day, with what W4 of F-010 needs to tell whether it still counted then. */
data class AssetValueOn(
    val assetId: String,
    val status: AssetStatus,
    val stoppedAt: Long?,
    val value: BigDecimal,
)
