package com.aha.wealth.domain.report

import app.cash.turbine.test
import com.aha.wealth.core.common.Clock
import com.aha.wealth.domain.portfolio.ObservePortfolioLedgerUseCase
import com.aha.wealth.domain.portfolio.PortfolioFixtureA
import com.aha.wealth.domain.portfolio.PortfolioFixtureA.saveQuickUpdates
import com.aha.wealth.domain.portfolio.SeededPortfolio
import com.aha.wealth.domain.transaction.TransactionStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal
import java.time.YearMonth

/** P2 and P5 of F-014 on sample data A of F-101, viewed on 10/12/2026. */
class ObserveCashFlowReportUseCaseTest {
    private val seeded: SeededPortfolio = PortfolioFixtureA.seed()
    private val clock =
        object : Clock {
            override fun nowMillis() =
                PortfolioFixtureA.q3
                    .atTime(9, 0)
                    .atZone(PortfolioFixtureA.zone)
                    .toInstant()
                    .toEpochMilli()
        }

    private fun TestScope.useCase(): ObserveCashFlowReportUseCase {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val ledger =
            ObservePortfolioLedgerUseCase(
                seeded.categories,
                seeded.assets,
                seeded.transactions,
                seeded.quickUpdates,
                PortfolioFixtureA.zone,
                dispatcher,
            )
        return ObserveCashFlowReportUseCase(ledger, clock, PortfolioFixtureA.zone, dispatcher)
    }

    @Test
    fun sixMonthsAreQuietInOctoberThenDepositInNovemberThenDepositAndWithdrawInDecember() =
        runTest {
            seeded.saveQuickUpdates()

            val report = useCase()(ReportPeriod.SIX_MONTHS).first()

            val byMonth = report.months.associateBy { it.month }
            assertEquals(BigDecimal.ZERO, byMonth.getValue(YearMonth.of(2026, 10)).deposits)
            assertEquals(BigDecimal.ZERO, byMonth.getValue(YearMonth.of(2026, 10)).withdrawals)
            assertEquals(BigDecimal("5000000"), byMonth.getValue(YearMonth.of(2026, 11)).deposits)
            assertEquals(BigDecimal("58000000"), byMonth.getValue(YearMonth.of(2026, 12)).deposits)
            assertEquals(BigDecimal("50000000"), byMonth.getValue(YearMonth.of(2026, 12)).withdrawals)
            assertEquals(BigDecimal("63000000"), report.deposits)
            assertEquals(YearMonth.of(2026, 11), report.dataSince)
        }

    @Test
    fun twelveMonthsCoverTheWholeYear() =
        runTest {
            seeded.saveQuickUpdates()

            val report = useCase()(ReportPeriod.TWELVE_MONTHS).first()

            assertEquals(12, report.months.size)
            assertEquals(YearMonth.of(2026, 1), report.months.first().month)
            assertEquals(BigDecimal("63000000"), report.deposits)
        }

    @Test
    fun withoutAQuickUpdateTheNewAndStoppedAssetsAddNothing() =
        runTest {
            val report = useCase()(ReportPeriod.SIX_MONTHS).first()

            assertEquals(BigDecimal("13000000"), report.deposits)
            assertEquals(BigDecimal.ZERO, report.withdrawals)
        }

    @Test
    fun cancelingTheNovemberDepositEmptiesNovemberAndMovesWhereTheDataStarts() =
        runTest {
            seeded.saveQuickUpdates()

            useCase()(ReportPeriod.SIX_MONTHS).test {
                assertEquals(BigDecimal("63000000"), awaitItem().deposits)

                seeded.transactions.update(
                    PortfolioFixtureA.transactions
                        .first { it.id == "tx-fund" }
                        .copy(status = TransactionStatus.CANCELED, canceledAt = 2L),
                    assetCostBasis = BigDecimal("45000000"),
                )

                val report = awaitItem()
                assertEquals(BigDecimal("58000000"), report.deposits)
                assertEquals(YearMonth.of(2026, 12), report.dataSince)
            }
        }
}
