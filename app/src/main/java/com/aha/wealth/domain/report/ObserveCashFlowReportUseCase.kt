package com.aha.wealth.domain.report

import com.aha.wealth.core.common.Clock
import com.aha.wealth.core.common.DefaultDispatcher
import com.aha.wealth.domain.portfolio.ObservePortfolioLedgerUseCase
import com.aha.wealth.domain.portfolio.PortfolioFlows
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/** H-S2's cash-flow card (P2, P3) from the portfolio flows of F-101, following every data change (P5). */
class ObserveCashFlowReportUseCase @Inject constructor(
    private val observeLedger: ObservePortfolioLedgerUseCase,
    private val clock: Clock,
    private val zoneId: ZoneId,
    @param:DefaultDispatcher private val dispatcher: CoroutineDispatcher,
) {
    operator fun invoke(period: ReportPeriod): Flow<CashFlowReport> =
        observeLedger()
            .map { ledger ->
                // Read at each emission, so a new month moves the period on the next one.
                val today = Instant.ofEpochMilli(clock.nowMillis()).atZone(zoneId).toLocalDate()
                CashFlowReport.of(PortfolioFlows.between(ledger, LocalDate.MIN, today).flows, period, today)
            }.flowOn(dispatcher)
}
