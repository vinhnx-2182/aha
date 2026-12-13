package com.aha.wealth.presentation.history.report

import com.aha.wealth.domain.analytics.PeriodChoice
import java.time.LocalDate

/** How the chosen period is kept in the saved state (PD7): a short string, a custom range as two epoch days. */
internal fun PeriodChoice.encode(): String =
    when (this) {
        PeriodChoice.LastUpdate -> "last"
        is PeriodChoice.Months -> "months:$count"
        PeriodChoice.YearToDate -> "ytd"
        PeriodChoice.All -> "all"
        is PeriodChoice.Custom -> "custom:${from.toEpochDay()}:${to.toEpochDay()}"
    }

/** The inverse of [encode]; a missing or unreadable code is the default, "Lần trước". */
internal fun decodePeriodChoice(code: String?): PeriodChoice {
    val parts = code?.split(":").orEmpty()
    return when (parts.firstOrNull()) {
        "months" -> {
            parts.getOrNull(1)?.toIntOrNull()?.let { PeriodChoice.Months(it) }
        }

        "ytd" -> {
            PeriodChoice.YearToDate
        }

        "all" -> {
            PeriodChoice.All
        }

        "custom" -> {
            val from = parts.getOrNull(1)?.toLongOrNull()
            val to = parts.getOrNull(2)?.toLongOrNull()
            if (from != null &&
                to != null
            ) {
                PeriodChoice.Custom(LocalDate.ofEpochDay(from), LocalDate.ofEpochDay(to))
            } else {
                null
            }
        }

        else -> {
            null
        }
    } ?: PeriodChoice.LastUpdate
}
