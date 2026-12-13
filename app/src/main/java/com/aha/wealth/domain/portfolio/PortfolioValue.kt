package com.aha.wealth.domain.portfolio

import java.math.BigDecimal
import java.time.LocalDate

/** What one portfolio asset was worth on a day, and the valuation that says so. */
data class PortfolioAssetValue(
    val asset: LedgerAsset,
    val valuation: LedgerValuation,
)

data class PortfolioValueOn(
    val day: LocalDate,
    val total: BigDecimal,
    val assets: List<PortfolioAssetValue>,
)

object PortfolioValue {
    /** PS3: the sum, up to the end of [day], of each counted portfolio asset's latest valuation on or before it. */
    fun on(
        ledger: PortfolioLedger,
        day: LocalDate,
    ): PortfolioValueOn {
        val values =
            ledger.countedOn(day).mapNotNull { asset ->
                asset.valuationOn(day)?.let { PortfolioAssetValue(asset, it) }
            }
        return PortfolioValueOn(day, values.fold(BigDecimal.ZERO) { sum, it -> sum + it.valuation.value }, values)
    }
}
