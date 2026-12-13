package com.aha.wealth.domain.analytics

import com.aha.wealth.core.common.DefaultDispatcher
import com.aha.wealth.domain.asset.AssetRepository
import com.aha.wealth.domain.portfolio.FlowSource
import com.aha.wealth.domain.portfolio.PortfolioFlow
import com.aha.wealth.domain.transaction.CashFlow
import com.aha.wealth.domain.transaction.TransactionRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import javax.inject.Inject

/** S-203: [flows] named after their assets, oldest first, then by asset name; renamed assets follow along. */
class ObserveFlowLinesUseCase @Inject constructor(
    private val assets: AssetRepository,
    private val transactions: TransactionRepository,
    @param:DefaultDispatcher private val dispatcher: CoroutineDispatcher,
) {
    operator fun invoke(flows: List<PortfolioFlow>): Flow<List<FlowLine>> =
        combine(assets.observeAll(), transactions.observeAll()) { rows, all ->
            val names = rows.associate { it.asset.id to it.asset.name }
            val byId = all.associateBy { it.id }
            flows
                .map { flow ->
                    val transfer = (flow.source as? FlowSource.Transaction)?.let { byId[it.id] }
                    // A transfer in is booked on the receiving asset, one out on the sending asset.
                    val other =
                        transfer?.takeIf { it.counterAssetId != null }?.let {
                            if (flow.direction == CashFlow.IN) it.assetId else it.counterAssetId
                        }
                    FlowLine(flow, names[flow.assetId].orEmpty(), other?.let(names::get))
                }.sortedWith(compareBy({ it.flow.date }, { it.assetName }))
        }.flowOn(dispatcher)
}
