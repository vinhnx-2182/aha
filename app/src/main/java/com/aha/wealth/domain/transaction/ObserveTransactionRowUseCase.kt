package com.aha.wealth.domain.transaction

import com.aha.wealth.core.common.DefaultDispatcher
import com.aha.wealth.domain.asset.AssetCategoryRepository
import com.aha.wealth.domain.asset.AssetRepository
import com.aha.wealth.domain.platform.PlatformRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import javax.inject.Inject

/** One transaction as H-S1's sheet shows it, kept current; null when there is none with that id. */
class ObserveTransactionRowUseCase @Inject constructor(
    private val transactions: TransactionRepository,
    private val assets: AssetRepository,
    private val platforms: PlatformRepository,
    private val categories: AssetCategoryRepository,
    @param:DefaultDispatcher private val dispatcher: CoroutineDispatcher,
) {
    operator fun invoke(id: String): Flow<TransactionRow?> =
        combine(
            transactions.observeAll(),
            assets.observeAll(),
            platforms.observeAll(),
            categories.observeAll(),
        ) { list, rows, platformList, groups ->
            list.find { it.id == id }?.let { TransactionRowLookup(rows.map { it.asset }, platformList, groups).row(it) }
        }.flowOn(dispatcher)
}
