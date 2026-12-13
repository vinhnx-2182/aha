package com.aha.wealth.domain.analytics

import com.aha.wealth.core.common.Clock
import java.time.LocalDate
import java.time.ZoneId

/** A data status with nothing in it, for a test of a screen that builds its [GainResult] by hand. */
val noDataStatus = DataStatus(null, null, null, emptyList(), emptyList(), null)

/** A clock that reads noon on [day] in [zone]. */
fun clockOn(
    day: LocalDate,
    zone: ZoneId,
) = object : Clock {
    override fun nowMillis(): Long =
        day
            .atTime(12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
}
