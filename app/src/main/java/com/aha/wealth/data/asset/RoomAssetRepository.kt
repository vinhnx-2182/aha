package com.aha.wealth.data.asset

import com.aha.wealth.data.goal.GoalAllocationEntity
import com.aha.wealth.domain.asset.Asset
import com.aha.wealth.domain.asset.AssetRepository
import com.aha.wealth.domain.asset.AssetTimeline
import com.aha.wealth.domain.asset.AssetValueOn
import com.aha.wealth.domain.asset.AssetWithValue
import com.aha.wealth.domain.asset.Valuation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject

class RoomAssetRepository @Inject constructor(
    private val dao: AssetDao,
) : AssetRepository {
    override fun observeAll(): Flow<List<AssetWithValue>> =
        dao.observeAllWithCurrentValuation().map { rows -> rows.map { it.toDomain() } }

    override fun observeById(id: String): Flow<AssetWithValue?> =
        dao.observeWithCurrentValuation(id).map { it?.toDomain() }

    override fun observeValuesOn(day: LocalDate): Flow<List<AssetValueOn>> =
        dao.observeValuesOn(day.toEpochDay()).map { rows -> rows.map { it.toDomain() } }

    override fun observeValuationTimeline(): Flow<List<AssetTimeline>> =
        dao.observeValuationTimeline().map { it.toTimelines() }

    override fun observeAllValuations(): Flow<List<Valuation>> =
        dao.observeAllValuations().map { rows -> rows.map { it.toDomain() } }

    override fun observeValuations(assetId: String): Flow<List<Valuation>> =
        dao.observeValuations(assetId).map { rows -> rows.map { it.toDomain() } }

    override suspend fun get(id: String): Asset? = dao.getAsset(id)?.toDomain()

    override suspend fun valuationCount(assetId: String): Int = dao.valuationCount(assetId)

    override suspend fun findTrackedByName(
        platformId: String,
        nameKey: String,
    ): Asset? = dao.findTrackedByName(platformId, nameKey)?.toDomain()

    override suspend fun create(
        asset: Asset,
        firstValuation: Valuation,
        allocations: Map<String, Int>,
    ) = dao.insertAssetWithValuation(
        asset.toEntity(),
        firstValuation.toEntity(),
        allocations.map { (goalId, percent) ->
            GoalAllocationEntity(goalId, asset.id, percent, asset.createdAt, asset.createdAt)
        },
    )

    override suspend fun update(asset: Asset) = dao.updateAsset(asset.toEntity())

    override suspend fun delete(id: String) = dao.deleteAsset(id)

    override suspend fun getValuation(id: String): Valuation? = dao.getValuation(id)?.toDomain()

    override suspend fun findValuationOn(
        assetId: String,
        date: LocalDate,
    ): Valuation? = dao.findValuationOn(assetId, date.toEpochDay())?.toDomain()

    override suspend fun addValuation(
        valuation: Valuation,
        replacingId: String?,
    ) = if (replacingId == null) {
        dao.insertValuation(valuation.toEntity())
    } else {
        dao.replaceValuation(replacingId, valuation.toEntity())
    }

    override suspend fun updateValuation(valuation: Valuation) = dao.updateValuation(valuation.toEntity())

    override suspend fun deleteValuation(id: String) = dao.deleteValuation(id)
}
