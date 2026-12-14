package com.aha.wealth.domain.asset

import com.aha.wealth.core.common.Clock
import com.aha.wealth.domain.platform.PlatformRepository
import com.aha.wealth.domain.stale.StaleRule
import com.aha.wealth.domain.transaction.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

data class AssetDetail(
    val asset: Asset,
    val current: Valuation,
    val platformName: String,
    val valuations: List<Valuation>,
    val averageCost: BigDecimal?,
    val category: AssetCategory,
    /** F-008: the age in days of a tracked asset whose newest valuation is older than its group's threshold. */
    val staleDays: Int? = null,
    /** A7 of F-013: whether the asset has a transaction, as source or as target. */
    val hasTransactions: Boolean = false,
) {
    /** A7: only an asset that still has its first valuation alone, and no transaction, may be deleted. */
    val canDelete: Boolean get() = valuations.size == 1 && !hasTransactions
}

class ObserveAssetDetailUseCase @Inject constructor(
    private val assets: AssetRepository,
    private val platforms: PlatformRepository,
    private val categories: AssetCategoryRepository,
    private val transactions: TransactionRepository,
    private val clock: Clock,
    private val zoneId: ZoneId,
) {
    operator fun invoke(assetId: String): Flow<AssetDetail?> =
        combine(
            assets.observeById(assetId),
            assets.observeValuations(assetId),
            platforms.observeAll(),
            categories.observeAll(),
            transactions.observeForAsset(assetId).map { it.isNotEmpty() },
        ) { row, valuations, platformList, groups, hasTransactions ->
            row?.let {
                val category =
                    groups.firstOrNull { g -> g.id == it.asset.categoryId }
                        ?: AssetCategory.unknown(it.asset.categoryId)
                // Read at each emission, so a new day shows on the next one (S7 of F-008).
                val today = Instant.ofEpochMilli(clock.nowMillis()).atZone(zoneId).toLocalDate()
                AssetDetail(
                    asset = it.asset,
                    current = it.current,
                    platformName = platformList.firstOrNull { p -> p.id == it.asset.platformId }?.name.orEmpty(),
                    valuations = valuations,
                    averageCost = AverageCost.of(it.asset.costBasis, it.current.quantity),
                    category = category,
                    staleDays =
                        StaleRule.staleDays(it.asset.status, it.current.valuationDate, category.staleAfterDays, today),
                    hasTransactions = hasTransactions,
                )
            }
        }
}
