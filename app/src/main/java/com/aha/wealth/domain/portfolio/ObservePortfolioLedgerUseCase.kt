package com.aha.wealth.domain.portfolio

import com.aha.wealth.core.common.DefaultDispatcher
import com.aha.wealth.domain.asset.AssetCategoryRepository
import com.aha.wealth.domain.asset.AssetRepository
import com.aha.wealth.domain.quickupdate.QuickUpdateRepository
import com.aha.wealth.domain.transaction.TransactionRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import java.time.ZoneId
import javax.inject.Inject

/** PS10: the [PortfolioLedger], built off the UI thread and again whenever any of the five sources changes. */
class ObservePortfolioLedgerUseCase @Inject constructor(
    private val categories: AssetCategoryRepository,
    private val assets: AssetRepository,
    private val transactions: TransactionRepository,
    private val quickUpdates: QuickUpdateRepository,
    private val zone: ZoneId,
    @param:DefaultDispatcher private val dispatcher: CoroutineDispatcher,
) {
    operator fun invoke(): Flow<PortfolioLedger> =
        combine(
            categories.observeAll(),
            assets.observeAll(),
            assets.observeAllValuations(),
            transactions.observeAll(),
            quickUpdates.observeValuationDays(),
        ) { groups, current, valuations, log, days ->
            PortfolioLedger.of(groups, current.map { it.asset }, valuations, log, days, zone)
        }.flowOn(dispatcher)
}
