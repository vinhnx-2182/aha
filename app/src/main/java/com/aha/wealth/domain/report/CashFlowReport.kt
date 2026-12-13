package com.aha.wealth.domain.report

import com.aha.wealth.domain.portfolio.PortfolioFlow
import com.aha.wealth.domain.transaction.CashFlow
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

/** P2: the portfolio flows (F-101 PS8) of the deposits and withdrawals dated in [month]. */
data class MonthlyCashFlow(
    val month: YearMonth,
    val deposits: BigDecimal,
    val withdrawals: BigDecimal,
) {
    val net: BigDecimal get() = deposits - withdrawals
}

/** H-S2's cash-flow card: every month of [period], oldest first, and when the counted data starts (P3). */
data class CashFlowReport(
    val period: ReportPeriod,
    val months: List<MonthlyCashFlow>,
    /** The month of the earliest portfolio flow ever; null when there is none. */
    val dataSince: YearMonth?,
) {
    val hasAny: Boolean get() = dataSince != null

    /** P3: "Có dữ liệu từ …" shows when the data starts after the period's first month. */
    val showsDataSince: Boolean get() = dataSince != null && dataSince > months.first().month

    val deposits: BigDecimal get() = months.fold(BigDecimal.ZERO) { sum, it -> sum + it.deposits }
    val withdrawals: BigDecimal get() = months.fold(BigDecimal.ZERO) { sum, it -> sum + it.withdrawals }
    val net: BigDecimal get() = deposits - withdrawals

    companion object {
        /** [flows] are the portfolio flows of PS8 (F-101): transactions, new assets and stopped assets, all dated. */
        fun of(
            flows: List<PortfolioFlow>,
            period: ReportPeriod,
            today: LocalDate,
        ): CashFlowReport {
            val byMonth = flows.groupBy { YearMonth.from(it.date) }
            val months =
                period.months(today).map { month ->
                    val inMonth = byMonth[month].orEmpty()
                    MonthlyCashFlow(month, total(inMonth, CashFlow.IN), total(inMonth, CashFlow.OUT))
                }
            // A flow may be 0 ₫ (a sell taken out of the portfolio), so the first month is found by flow, not amount.
            return CashFlowReport(period, months, byMonth.keys.minOrNull())
        }

        private fun total(
            flows: List<PortfolioFlow>,
            direction: CashFlow,
        ) = flows.filter { it.direction == direction }.fold(BigDecimal.ZERO) { sum, flow -> sum + flow.amount }
    }
}
