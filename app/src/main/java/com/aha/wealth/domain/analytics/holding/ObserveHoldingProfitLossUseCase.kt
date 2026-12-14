package com.aha.wealth.domain.analytics.holding

import com.aha.wealth.core.common.Clock
import com.aha.wealth.core.common.DefaultDispatcher
import com.aha.wealth.domain.portfolio.ObservePortfolioLedgerUseCase
import com.aha.wealth.domain.portfolio.inPortfolio
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

/** S-208: the profit or loss of one asset, or null when it is outside the portfolio (HP1) or unknown. */
class ObserveHoldingProfitLossUseCase @Inject constructor(
    private val observeLedger: ObservePortfolioLedgerUseCase,
    private val clock: Clock,
    private val zone: ZoneId,
    @param:DefaultDispatcher private val dispatcher: CoroutineDispatcher,
) {
    operator fun invoke(assetId: String): Flow<HoldingProfitLoss?> =
        observeLedger()
            .map { ledger ->
                ledger.asset(assetId)?.takeIf { ledger.inPortfolio(it) }?.let {
                    // Read at each emission, so a new day shows on the next one.
                    val today = Instant.ofEpochMilli(clock.nowMillis()).atZone(zone).toLocalDate()
                    HoldingProfitLoss.of(it, ledger.transactions, today)
                }
            }.flowOn(dispatcher)
}
