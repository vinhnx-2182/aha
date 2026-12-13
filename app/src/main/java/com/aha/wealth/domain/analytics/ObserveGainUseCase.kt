package com.aha.wealth.domain.analytics

import com.aha.wealth.core.common.Clock
import com.aha.wealth.core.common.DefaultDispatcher
import com.aha.wealth.domain.portfolio.ObservePortfolioLedgerUseCase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

/** GS5: the [GainResult] of the chosen period, again whenever the period or any data behind the ledger changes. */
class ObserveGainUseCase @Inject constructor(
    private val observeLedger: ObservePortfolioLedgerUseCase,
    private val clock: Clock,
    private val zone: ZoneId,
    @param:DefaultDispatcher private val dispatcher: CoroutineDispatcher,
) {
    operator fun invoke(choice: Flow<PeriodChoice>): Flow<GainResult> =
        combine(observeLedger(), choice) { ledger, period ->
            GainBreakdown.of(ledger, period, Instant.ofEpochMilli(clock.nowMillis()).atZone(zone).toLocalDate())
        }.flowOn(dispatcher)
}
