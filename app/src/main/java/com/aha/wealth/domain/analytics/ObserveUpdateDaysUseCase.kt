package com.aha.wealth.domain.analytics

import com.aha.wealth.domain.quickupdate.QuickUpdateRepository
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import javax.inject.Inject

/** PD1: each quick update day once, oldest first, for the preview of a custom period (S-204). */
class ObserveUpdateDaysUseCase @Inject constructor(
    private val quickUpdates: QuickUpdateRepository,
) {
    operator fun invoke(): Flow<List<LocalDate>> = quickUpdates.observeValuationDays()
}
