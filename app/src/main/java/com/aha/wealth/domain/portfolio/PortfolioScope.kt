package com.aha.wealth.domain.portfolio

import java.time.LocalDate

/**
 * PS1: in the portfolio when the asset's group counts as an investment now (L2), whether the group is a default,
 * a custom or an archived one.
 */
fun PortfolioLedger.inPortfolio(asset: LedgerAsset): Boolean =
    categories.firstOrNull { it.id == asset.categoryId }?.countsAsInvestment == true

/** PS1 by asset id, for a transaction's asset; an id the ledger does not know is outside. */
fun PortfolioLedger.inPortfolio(assetId: String): Boolean = asset(assetId)?.let { inPortfolio(it) } == true

/** PS1 and PS2: the portfolio assets that were being tracked on [day]. */
fun PortfolioLedger.countedOn(day: LocalDate): List<LedgerAsset> = assets.filter { inPortfolio(it) && it.countsOn(day) }
