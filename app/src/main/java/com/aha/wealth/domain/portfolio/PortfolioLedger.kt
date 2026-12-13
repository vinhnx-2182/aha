package com.aha.wealth.domain.portfolio

import com.aha.wealth.domain.asset.Asset
import com.aha.wealth.domain.asset.AssetCategory
import com.aha.wealth.domain.asset.AssetStatus
import com.aha.wealth.domain.asset.AssetTimeline
import com.aha.wealth.domain.asset.AssetUnit
import com.aha.wealth.domain.asset.DatedValue
import com.aha.wealth.domain.asset.Valuation
import com.aha.wealth.domain.asset.ValuationMethod
import com.aha.wealth.domain.asset.ValuationSource
import com.aha.wealth.domain.transaction.AssetTransaction
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** One valuation of an asset with everything Phase 2 reads from it. */
data class LedgerValuation(
    val date: LocalDate,
    val value: BigDecimal,
    val quantity: BigDecimal?,
    val unitPrice: BigDecimal?,
    val source: ValuationSource,
)

/**
 * One asset with every valuation it ever had, sorted by day then by creation. [countsOn] and [valueOn] are PS2 and PS3
 * for this asset, the same W4 and W3 rules F-010 uses ([AssetTimeline]).
 */
class LedgerAsset(
    asset: Asset,
    valuations: List<Valuation>,
    private val zone: ZoneId,
) {
    val id: String = asset.id
    val name: String = asset.name
    val categoryId: String = asset.categoryId
    val platformId: String = asset.platformId
    val method: ValuationMethod = asset.valuationMethod
    val unit: AssetUnit? = asset.unit
    val status: AssetStatus = asset.status
    val costBasis: BigDecimal? = asset.costBasis

    /** PS2: the day of `stopped_at` in this device's time zone (L3); null while the asset has not been stopped. */
    val stoppedOn: LocalDate? =
        asset.stoppedAt?.takeIf { status == AssetStatus.STOPPED }?.let {
            Instant
                .ofEpochMilli(
                    it,
                ).atZone(zone)
                .toLocalDate()
        }

    val valuations: List<LedgerValuation> =
        valuations
            .sortedWith(compareBy<Valuation> { it.valuationDate }.thenBy { it.createdAt })
            .map { LedgerValuation(it.valuationDate, it.value, it.quantity, it.unitPrice, it.source) }

    /** PS2: the day of the earliest valuation. */
    val startedOn: LocalDate get() = valuations.first().date

    private val timeline =
        AssetTimeline(asset.id, asset.status, asset.stoppedAt, this.valuations.map { DatedValue(it.date, it.value) })

    /** PS2: has a valuation by [day] and was not stopped on or before it. */
    fun countsOn(day: LocalDate): Boolean = timeline.countedAt(day, zone)

    /** PS3: the latest valuation dated on or before [day]; null before the first one. */
    fun valuationOn(day: LocalDate): LedgerValuation? {
        // Binary search for the first valuation after [day], as AssetTimeline.valueAt does.
        var low = 0
        var high = valuations.size
        while (low < high) {
            val middle = (low + high) ushr 1
            if (valuations[middle].date.isAfter(day)) high = middle else low = middle + 1
        }
        return valuations.getOrNull(low - 1)
    }

    fun valueOn(day: LocalDate): BigDecimal? = valuationOn(day)?.value
}

/**
 * PS10: everything Phase 2 reads, taken once whenever the data changes: groups, assets with all their valuations, every
 * transaction and the day of every quick update. Every figure is a pure function of this.
 */
class PortfolioLedger(
    val categories: List<AssetCategory>,
    val assets: List<LedgerAsset>,
    val transactions: List<AssetTransaction>,
    updateDays: List<LocalDate>,
) {
    /** Each quick update day once, oldest first. */
    val updateDays: List<LocalDate> = updateDays.distinct().sorted()

    private val byId = assets.associateBy { it.id }

    fun asset(id: String): LedgerAsset? = byId[id]

    /** The first quick update day: an asset that began before it is an opening balance, not a deposit (PS6). */
    val firstUpdateDay: LocalDate? = this.updateDays.firstOrNull()

    companion object {
        fun of(
            categories: List<AssetCategory>,
            assets: List<Asset>,
            valuations: List<Valuation>,
            transactions: List<AssetTransaction>,
            updateDays: List<LocalDate>,
            zone: ZoneId,
        ): PortfolioLedger {
            val byAsset = valuations.groupBy { it.assetId }
            return PortfolioLedger(
                categories,
                assets.filter { byAsset.containsKey(it.id) }.map { LedgerAsset(it, byAsset.getValue(it.id), zone) },
                transactions,
                updateDays,
            )
        }
    }
}
