package com.aha.wealth.domain.analytics.holding

import com.aha.wealth.core.common.Clock
import com.aha.wealth.core.common.DefaultDispatcher
import com.aha.wealth.domain.portfolio.ObservePortfolioLedgerUseCase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.text.Collator
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import javax.inject.Inject

/** S-209: the holdings report, again whenever the ledger changes (HP10). */
class ObserveHoldingsReportUseCase @Inject constructor(
    private val observeLedger: ObservePortfolioLedgerUseCase,
    private val clock: Clock,
    private val zone: ZoneId,
    @param:DefaultDispatcher private val dispatcher: CoroutineDispatcher,
) {
    private val collator = Collator.getInstance(Locale.forLanguageTag("vi-VN"))

    operator fun invoke(): Flow<HoldingsReport> =
        observeLedger()
            .map { ledger ->
                // Read at each emission, so a new day shows on the next one.
                val today = Instant.ofEpochMilli(clock.nowMillis()).atZone(zone).toLocalDate()
                HoldingsReport.of(ledger, today, collator)
            }.flowOn(dispatcher)
}
