package com.aha.wealth.domain.quickupdate

import com.aha.wealth.domain.asset.Valuation
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface QuickUpdateRepository {
    /**
     * U10: stores [quickUpdate] and [valuations] in one transaction. The valuations [replacedIds] names, one per asset
     * that already had a valuation on the update day, are removed in the same transaction (V2 of F-006).
     */
    suspend fun save(
        quickUpdate: QuickUpdate,
        valuations: List<Valuation>,
        replacedIds: List<String>,
    )

    suspend fun get(id: String): QuickUpdate?

    /** D7 of F-007: the quick update of the newest day (the last saved on a tie), or null before the first. */
    fun observeLatest(): Flow<QuickUpdate?>

    /** F-101: the valuation day of every quick update, each day once, oldest first. */
    fun observeValuationDays(): Flow<List<LocalDate>>
}
