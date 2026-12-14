package com.aha.wealth.domain.analytics.holding

import com.aha.wealth.domain.asset.AssetStatus
import com.aha.wealth.domain.asset.AverageCost
import com.aha.wealth.domain.asset.SharePercent
import com.aha.wealth.domain.asset.ValuationMethod
import com.aha.wealth.domain.portfolio.LedgerAsset
import com.aha.wealth.domain.transaction.AssetTransaction
import com.aha.wealth.domain.transaction.TransactionStatus
import com.aha.wealth.domain.transaction.TransactionType
import java.math.BigDecimal
import java.time.LocalDate

/**
 * S-208's figures for one portfolio asset. [unrealized], [percent] and [averageCost] are null for an asset that is
 * stopped or has no cost basis; [transfer] is the day of its latest active transfer (HP6), null when it has none.
 */
data class HoldingProfitLoss(
    val costBasis: BigDecimal?,
    /** The value of the current valuation. */
    val value: BigDecimal?,
    val unrealized: BigDecimal?,
    val percent: BigDecimal?,
    val averageCost: BigDecimal?,
    val realized: Realized,
    val transfer: LocalDate?,
) {
    companion object {
        fun of(
            asset: LedgerAsset,
            transactions: List<AssetTransaction>,
            today: LocalDate,
        ): HoldingProfitLoss {
            val current = asset.valuationOn(today)
            val tracked = asset.status == AssetStatus.TRACKED
            // HP2: the same formula as P4 of F-014; the percent is rounded only here, the amount never.
            val unrealized =
                asset.costBasis?.takeIf { tracked }?.let { cost -> current?.let { it.value - cost } }
            val quantityPriced = tracked && asset.method == ValuationMethod.QUANTITY_PRICE
            return HoldingProfitLoss(
                costBasis = asset.costBasis,
                value = current?.value,
                unrealized = unrealized,
                percent = unrealized?.let { SharePercent.of(it, asset.costBasis!!) },
                averageCost = if (quantityPriced) AverageCost.of(asset.costBasis, current?.quantity) else null,
                realized = Realized.of(asset.id, transactions),
                transfer = latestTransfer(asset.id, transactions),
            )
        }

        /** HP6: the asset was the source or the target of an active transfer. */
        private fun latestTransfer(
            assetId: String,
            transactions: List<AssetTransaction>,
        ): LocalDate? =
            transactions
                .filter {
                    it.type == TransactionType.TRANSFER &&
                        it.status == TransactionStatus.ACTIVE &&
                        (it.assetId == assetId || it.counterAssetId == assetId)
                }.maxOfOrNull { it.date }
    }
}
