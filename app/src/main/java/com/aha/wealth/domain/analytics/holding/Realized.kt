package com.aha.wealth.domain.analytics.holding

import com.aha.wealth.domain.transaction.AssetTransaction
import com.aha.wealth.domain.transaction.TransactionStatus
import com.aha.wealth.domain.transaction.TransactionType
import java.math.BigDecimal
import java.time.LocalDate

/** One sale for S-208's explanation line; [quantity] is null for a `TOTAL_VALUE` asset. */
data class Sale(
    val quantity: BigDecimal?,
    val date: LocalDate,
)

/**
 * HP4, HP5: the profit locked in by the asset's active sales that had a cost basis. [amount] is null when no sale
 * counts ("—", never 0); [sales] and [latestSale] cover the counted sales only; [unknownSales] are the active sales
 * made while the asset had no cost basis.
 */
data class Realized(
    val amount: BigDecimal?,
    val sales: Int,
    val latestSale: Sale?,
    val unknownSales: Int,
) {
    companion object {
        fun of(
            assetId: String,
            transactions: List<AssetTransaction>,
        ): Realized {
            val active =
                transactions.filter {
                    it.assetId == assetId && it.type == TransactionType.SELL && it.status == TransactionStatus.ACTIVE
                }
            val known = active.filter { it.costDelta != null }
            val latest = known.maxWithOrNull(compareBy<AssetTransaction> { it.date }.thenBy { it.createdAt })
            return Realized(
                amount = known.takeIf { it.isNotEmpty() }?.sumOf { it.amount - it.costDelta!!.abs() },
                sales = known.size,
                latestSale = latest?.let { Sale(it.quantity, it.date) },
                unknownSales = active.size - known.size,
            )
        }
    }
}
