package com.aha.wealth.domain.analytics

import com.aha.wealth.core.common.DefaultDispatcher
import com.aha.wealth.domain.asset.AssetStatus
import com.aha.wealth.domain.portfolio.ObservePortfolioLedgerUseCase
import com.aha.wealth.domain.portfolio.inPortfolio
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * S-201's "Phần đầu tư": the gain of the last update (PD7 says the dashboard always uses it), or null while no asset
 * being tracked is in the portfolio, when the card is not shown at all.
 */
class ObserveInvestmentSummaryUseCase @Inject constructor(
    private val observeLedger: ObservePortfolioLedgerUseCase,
    @param:DefaultDispatcher private val dispatcher: CoroutineDispatcher,
) {
    operator fun invoke(): Flow<GainResult?> =
        observeLedger()
            .map { ledger ->
                if (ledger.assets.any { it.status == AssetStatus.TRACKED && ledger.inPortfolio(it) }) {
                    GainBreakdown.of(ledger, PeriodChoice.LastUpdate)
                } else {
                    null
                }
            }.flowOn(dispatcher)
}
