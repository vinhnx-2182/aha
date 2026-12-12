package com.aha.wealth.data.quickupdate

import com.aha.wealth.data.asset.toEntity
import com.aha.wealth.domain.asset.Valuation
import com.aha.wealth.domain.quickupdate.QuickUpdate
import com.aha.wealth.domain.quickupdate.QuickUpdateRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject

class RoomQuickUpdateRepository @Inject constructor(
    private val dao: QuickUpdateDao,
) : QuickUpdateRepository {
    override suspend fun save(
        quickUpdate: QuickUpdate,
        valuations: List<Valuation>,
        replacedIds: List<String>,
    ) = dao.save(quickUpdate.toEntity(), valuations.map { it.toEntity() }, replacedIds)

    override suspend fun get(id: String): QuickUpdate? = dao.get(id)?.toDomain()

    override fun observeLatest(): Flow<QuickUpdate?> = dao.observeLatest().map { it?.toDomain() }

    override fun observeValuationDays(): Flow<List<LocalDate>> =
        dao.observeValuationDays().map { days -> days.map(LocalDate::ofEpochDay) }
}

private fun QuickUpdate.toEntity() =
    QuickUpdateEntity(id, valuationDate.toEpochDay(), savedAt, editedCount, unchangedCount)

private fun QuickUpdateEntity.toDomain() =
    QuickUpdate(id, LocalDate.ofEpochDay(valuationDate), savedAt, editedCount, unchangedCount)
