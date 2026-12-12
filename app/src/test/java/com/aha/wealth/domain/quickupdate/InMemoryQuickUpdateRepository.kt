package com.aha.wealth.domain.quickupdate

import com.aha.wealth.domain.asset.InMemoryAssetRepository
import com.aha.wealth.domain.asset.Valuation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.LocalDate

/** Writes the valuations into [assets], so the asset fakes see what a quick update saved. */
class InMemoryQuickUpdateRepository(
    private val assets: InMemoryAssetRepository,
) : QuickUpdateRepository {
    private val savedFlow = MutableStateFlow(emptyList<QuickUpdate>())
    val saved: List<QuickUpdate> get() = savedFlow.value

    override suspend fun save(
        quickUpdate: QuickUpdate,
        valuations: List<Valuation>,
        replacedIds: List<String>,
    ) {
        savedFlow.update { it + quickUpdate }
        replacedIds.forEach { assets.deleteValuation(it) }
        valuations.forEach { assets.addValuation(it) }
    }

    override suspend fun get(id: String): QuickUpdate? = saved.firstOrNull { it.id == id }

    override fun observeValuationDays(): Flow<List<LocalDate>> =
        savedFlow.map { all -> all.map { it.valuationDate }.distinct().sorted() }

    override fun observeLatest(): Flow<QuickUpdate?> =
        savedFlow.map { all -> all.maxWithOrNull(compareBy<QuickUpdate> { it.valuationDate }.thenBy { it.savedAt }) }
}
