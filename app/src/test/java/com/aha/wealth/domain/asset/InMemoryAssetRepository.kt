package com.aha.wealth.domain.asset

import com.aha.wealth.core.common.NameNormalizer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.LocalDate

class InMemoryAssetRepository(
    initial: List<Asset> = emptyList(),
    initialValuations: List<Valuation> = emptyList(),
) : AssetRepository {
    private val assetFlow = MutableStateFlow(initial)
    private val valuationFlow = MutableStateFlow(initialValuations)

    val assets: List<Asset> get() = assetFlow.value
    val valuations: List<Valuation> get() = valuationFlow.value

    private val newestFirst = compareByDescending<Valuation> { it.valuationDate }.thenByDescending { it.createdAt }

    override fun observeAll(): Flow<List<AssetWithValue>> =
        combine(assetFlow, valuationFlow) { assets, valuations ->
            assets.mapNotNull { asset ->
                valuations
                    .filter { it.assetId == asset.id }
                    .minWithOrNull(
                        newestFirst,
                    )?.let { AssetWithValue(asset, it) }
            }
        }

    override fun observeValuesOn(day: LocalDate): Flow<List<AssetValueOn>> =
        combine(assetFlow, valuationFlow) { assets, valuations ->
            assets.mapNotNull { asset ->
                valuations
                    .filter { it.assetId == asset.id && it.valuationDate <= day }
                    .minWithOrNull(newestFirst)
                    ?.let { AssetValueOn(asset.id, asset.status, asset.stoppedAt, it.value) }
            }
        }

    override fun observeValuationTimeline(): Flow<List<AssetTimeline>> =
        combine(assetFlow, valuationFlow) { assets, valuations ->
            assets.map { asset ->
                val own =
                    valuations
                        .filter { it.assetId == asset.id }
                        .sortedWith(compareBy<Valuation> { it.valuationDate }.thenBy { it.createdAt })
                AssetTimeline(
                    asset.id,
                    asset.status,
                    asset.stoppedAt,
                    own.map { DatedValue(it.valuationDate, it.value) },
                )
            }
        }

    override fun observeAllValuations(): Flow<List<Valuation>> =
        valuationFlow.map { all ->
            all.sortedWith(compareBy<Valuation> { it.assetId }.thenBy { it.valuationDate }.thenBy { it.createdAt })
        }

    override fun observeById(id: String): Flow<AssetWithValue?> =
        observeAll().map { all ->
            all.firstOrNull {
                it.asset.id ==
                    id
            }
        }

    override fun observeValuations(assetId: String): Flow<List<Valuation>> =
        valuationFlow.map { all -> all.filter { it.assetId == assetId }.sortedWith(newestFirst) }

    override suspend fun get(id: String): Asset? = assets.firstOrNull { it.id == id }

    override suspend fun valuationCount(assetId: String): Int = valuations.count { it.assetId == assetId }

    override suspend fun findTrackedByName(
        platformId: String,
        nameKey: String,
    ): Asset? =
        assets.firstOrNull {
            it.platformId == platformId && it.status == AssetStatus.TRACKED && NameNormalizer.key(it.name) == nameKey
        }

    /** Goal shares each created asset was saved with; the goal repository is a separate fake. */
    val createdAllocations = mutableMapOf<String, Map<String, Int>>()

    override suspend fun create(
        asset: Asset,
        firstValuation: Valuation,
        allocations: Map<String, Int>,
    ) {
        assetFlow.update { it + asset }
        valuationFlow.update { it + firstValuation }
        if (allocations.isNotEmpty()) createdAllocations[asset.id] = allocations
    }

    override suspend fun update(asset: Asset) {
        assetFlow.update { list -> list.map { if (it.id == asset.id) asset else it } }
    }

    override suspend fun delete(id: String) {
        assetFlow.update { list -> list.filterNot { it.id == id } }
        valuationFlow.update { list -> list.filterNot { it.assetId == id } }
    }

    override suspend fun getValuation(id: String): Valuation? = valuations.firstOrNull { it.id == id }

    override suspend fun findValuationOn(
        assetId: String,
        date: LocalDate,
    ): Valuation? = valuations.firstOrNull { it.assetId == assetId && it.valuationDate == date }

    override suspend fun addValuation(
        valuation: Valuation,
        replacingId: String?,
    ) {
        valuationFlow.update { list -> list.filterNot { it.id == replacingId } + valuation }
    }

    override suspend fun updateValuation(valuation: Valuation) {
        valuationFlow.update { list -> list.map { if (it.id == valuation.id) valuation else it } }
    }

    override suspend fun deleteValuation(id: String) {
        valuationFlow.update { list -> list.filterNot { it.id == id } }
    }
}
