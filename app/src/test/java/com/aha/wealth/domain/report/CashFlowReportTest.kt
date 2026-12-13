package com.aha.wealth.domain.report

import com.aha.wealth.domain.asset.testToday
import com.aha.wealth.domain.portfolio.FlowSource
import com.aha.wealth.domain.portfolio.PortfolioFlow
import com.aha.wealth.domain.transaction.CashFlow
import com.aha.wealth.domain.transaction.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

class CashFlowReportTest {
    private fun month(
        month: Int,
        year: Int = 2026,
    ) = YearMonth.of(year, month)

    private fun flow(
        amount: String,
        direction: CashFlow,
        date: LocalDate,
        source: FlowSource = FlowSource.Transaction("$date-$amount", TransactionType.DEPOSIT),
    ) = PortfolioFlow(date, BigDecimal(amount), direction, "fund-b", source)

    @Test
    fun sixMonthsAreThisMonthAndTheFiveBeforeOldestFirst() {
        assertEquals((7..12).map { month(it) }, ReportPeriod.SIX_MONTHS.months(testToday))
    }

    @Test
    fun twelveMonthsCrossTheYear() {
        assertEquals((1..12).map { month(it) }, ReportPeriod.TWELVE_MONTHS.months(testToday))
        val february = LocalDate.of(2027, 2, 10)
        assertEquals(
            listOf(month(9), month(10), month(11), month(12), month(1, 2027), month(2, 2027)),
            ReportPeriod.SIX_MONTHS.months(february),
        )
    }

    @Test
    fun theLastAndFirstDayOfAMonthLandInTheirOwnMonth() {
        val report =
            CashFlowReport.of(
                listOf(
                    flow("1000000", CashFlow.IN, LocalDate.of(2026, 10, 31)),
                    flow("2000000", CashFlow.OUT, LocalDate.of(2026, 11, 1)),
                ),
                ReportPeriod.SIX_MONTHS,
                testToday,
            )

        val byMonth = report.months.associateBy { it.month }
        assertEquals(BigDecimal("1000000"), byMonth.getValue(month(10)).deposits)
        assertEquals(BigDecimal.ZERO, byMonth.getValue(month(10)).withdrawals)
        assertEquals(BigDecimal("2000000"), byMonth.getValue(month(11)).withdrawals)
        assertEquals(BigDecimal("-2000000"), byMonth.getValue(month(11)).net)
    }

    @Test
    fun monthsWithoutTransactionsCountZeroAndTheTotalsSumThePeriod() {
        val report =
            CashFlowReport.of(
                listOf(
                    flow("30000000", CashFlow.IN, LocalDate.of(2026, 10, 10)),
                    flow("5000000", CashFlow.OUT, LocalDate.of(2026, 11, 25)),
                    flow("9000000", CashFlow.IN, LocalDate.of(2026, 5, 2)),
                ),
                ReportPeriod.SIX_MONTHS,
                testToday,
            )

        assertEquals((7..12).map { month(it) }, report.months.map { it.month })
        assertEquals(BigDecimal.ZERO, report.months.last().deposits)
        assertEquals(BigDecimal("30000000"), report.deposits)
        assertEquals(BigDecimal("5000000"), report.withdrawals)
        assertEquals(BigDecimal("25000000"), report.net)
    }

    @Test
    fun theDataStartsAtTheEarliestCountedMonthAndIsShownWhenAfterThePeriodStart() {
        val report =
            CashFlowReport.of(
                listOf(
                    flow("30000000", CashFlow.IN, LocalDate.of(2026, 10, 10)),
                    flow("2000000", CashFlow.OUT, LocalDate.of(2026, 12, 3)),
                ),
                ReportPeriod.SIX_MONTHS,
                testToday,
            )

        assertEquals(month(10), report.dataSince)
        assertTrue(report.hasAny)
        assertTrue(report.showsDataSince)
    }

    @Test
    fun noDataSinceLineWhenTheDataCoversThePeriodStart() {
        val fromFirstMonth =
            CashFlowReport.of(
                listOf(flow("1", CashFlow.OUT, LocalDate.of(2026, 7, 1))),
                ReportPeriod.SIX_MONTHS,
                testToday,
            )
        val fromBefore =
            CashFlowReport.of(
                listOf(flow("1", CashFlow.IN, LocalDate.of(2025, 3, 1))),
                ReportPeriod.SIX_MONTHS,
                testToday,
            )

        assertFalse(fromFirstMonth.showsDataSince)
        assertFalse(fromBefore.showsDataSince)
        assertEquals(month(3, 2025), fromBefore.dataSince)
    }

    @Test
    fun withoutAnyFlowThereIsNoData() {
        val report = CashFlowReport.of(emptyList(), ReportPeriod.SIX_MONTHS, testToday)

        assertNull(report.dataSince)
        assertFalse(report.hasAny)
        assertFalse(report.showsDataSince)
        assertEquals(BigDecimal.ZERO, report.deposits)
    }

    @Test
    fun aFlowOfZeroStillMarksWhereTheDataStarts() {
        val report =
            CashFlowReport.of(
                listOf(flow("0", CashFlow.OUT, LocalDate.of(2026, 9, 3))),
                ReportPeriod.SIX_MONTHS,
                testToday,
            )

        assertEquals(month(9), report.dataSince)
        assertTrue(report.hasAny)
    }

    @Test
    fun aNewAssetCountsAsADepositAndAStoppedOneAsAWithdrawalInTheirMonth() {
        val report =
            CashFlowReport.of(
                listOf(
                    flow(
                        "50000000",
                        CashFlow.IN,
                        LocalDate.of(2026, 12, 1),
                        FlowSource.NewAsset(BigDecimal("50000000"), BigDecimal.ZERO),
                    ),
                    flow(
                        "50000000",
                        CashFlow.OUT,
                        LocalDate.of(2026, 12, 1),
                        FlowSource.StoppedAsset(BigDecimal("50000000"), BigDecimal.ZERO),
                    ),
                ),
                ReportPeriod.SIX_MONTHS,
                testToday,
            )

        assertEquals(BigDecimal("50000000"), report.months.last().deposits)
        assertEquals(BigDecimal("50000000"), report.months.last().withdrawals)
        assertEquals(BigDecimal.ZERO, report.net)
    }
}
