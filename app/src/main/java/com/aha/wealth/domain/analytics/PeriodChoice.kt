package com.aha.wealth.domain.analytics

import java.time.LocalDate

/** What the user picked on S-202 (PD3); [PeriodResolver] turns it into days. */
sealed interface PeriodChoice {
    /** The default: from the update before the latest one to the latest one. */
    data object LastUpdate : PeriodChoice

    /** "3 tháng", "6 tháng" and "1 năm" (12): this many calendar months back from the latest update. */
    data class Months(
        val count: Int,
    ) : PeriodChoice

    /** "Từ đầu năm": from 01/01 of the latest update's year. */
    data object YearToDate : PeriodChoice

    /** "Toàn bộ": from the first update. */
    data object All : PeriodChoice

    /** "Tuỳ chọn" (PD5): [from] and [to] are the days the user picked, each moved to the update at or before it. */
    data class Custom(
        val from: LocalDate,
        val to: LocalDate,
    ) : PeriodChoice
}
