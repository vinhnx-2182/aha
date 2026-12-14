package com.aha.wealth.domain.analytics.holding

import com.aha.wealth.domain.asset.Asset
import com.aha.wealth.domain.asset.AssetStatus
import com.aha.wealth.domain.asset.Valuation
import com.aha.wealth.domain.asset.ValuationSource
import com.aha.wealth.domain.asset.storedAsset
import com.aha.wealth.domain.portfolio.LedgerAsset
import com.aha.wealth.domain.portfolio.PortfolioFixtureA
import com.aha.wealth.domain.transaction.TransactionStatus
import com.aha.wealth.domain.transaction.TransactionType
import com.aha.wealth.domain.transaction.testTransaction
import java.math.BigDecimal
import java.time.LocalDate

/** The spec's Cổ phiếu XYZ: 2.500 cp for 107.500.000, 500 cp sold on 15/08/2026, 2.000 × 49.000 on 10/12/2026. */
object XyzExample {
    val today: LocalDate = LocalDate.of(2026, 12, 15)
    val saleDay: LocalDate = LocalDate.of(2026, 8, 15)

    val asset: Asset = storedAsset("xyz", "Cổ phiếu XYZ").copy(costBasis = BigDecimal("86000000"))

    fun valuation(
        date: LocalDate,
        value: String,
        quantity: String? = null,
        assetId: String = "xyz",
    ) = Valuation(
        id = "$assetId-$date",
        assetId = assetId,
        valuationDate = date,
        quantity = quantity?.let(::BigDecimal),
        unitPrice = null,
        value = BigDecimal(value),
        currency = "VND",
        source = ValuationSource.MANUAL,
        createdAt = 1L,
    )

    val valuations =
        listOf(
            valuation(LocalDate.of(2026, 6, 1), "107500000", "2500"),
            valuation(LocalDate.of(2026, 12, 10), "98000000", "2000"),
        )

    fun sale(status: TransactionStatus = TransactionStatus.ACTIVE) =
        testTransaction(
            TransactionType.SELL,
            "25000000",
            id = "xyz-sale",
            assetId = "xyz",
            date = saleDay,
            quantity = "500",
            unitPrice = "50000",
            fee = "0",
            costDelta = "-21500000",
            status = status,
        )

    fun ledgerAsset(
        asset: Asset = this.asset,
        valuations: List<Valuation> = this.valuations,
    ) = LedgerAsset(asset, valuations, PortfolioFixtureA.zone)

    fun stopped(asset: Asset = this.asset) = asset.copy(status = AssetStatus.STOPPED, stoppedAt = 1L)
}
