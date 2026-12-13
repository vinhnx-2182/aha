package com.aha.wealth.presentation.history.report

import com.aha.wealth.domain.analytics.PeriodChoice
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class PeriodChoiceCodeTest {
    @Test
    fun everyChoiceComesBackAsItWentIn() {
        listOf(
            PeriodChoice.LastUpdate,
            PeriodChoice.Months(3),
            PeriodChoice.Months(6),
            PeriodChoice.YearToDate,
            PeriodChoice.Months(12),
            PeriodChoice.All,
            PeriodChoice.Custom(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 11, 30)),
        ).forEach { choice ->
            assertEquals(choice, decodePeriodChoice(choice.encode()))
        }
    }

    @Test
    fun aCodeNobodyWroteFallsBackToTheLastUpdate() {
        listOf(null, "", "weeks:2", "months:x", "custom:1", "custom:a:b").forEach { code ->
            assertEquals(code, PeriodChoice.LastUpdate, decodePeriodChoice(code))
        }
    }
}
