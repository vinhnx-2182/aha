package com.aha.wealth.domain.analytics.holding

import com.aha.wealth.domain.asset.AssetCategory
import com.aha.wealth.domain.asset.AssetStatus
import com.aha.wealth.domain.asset.AssetUnit
import com.aha.wealth.domain.asset.SharePercent
import com.aha.wealth.domain.asset.ValuationMethod
import com.aha.wealth.domain.portfolio.PortfolioLedger
import com.aha.wealth.domain.portfolio.inPortfolio
import java.math.BigDecimal
import java.text.Collator
import java.time.LocalDate

/** One asset of S-209; [method] and [unit] pick its subline, "Bình quân {x} / {đơn vị}" or "Vốn {cost}". */
data class HoldingRow(
    val assetId: String,
    val name: String,
    val method: ValuationMethod,
    val unit: AssetUnit?,
    val profitLoss: HoldingProfitLoss,
)

/**
 * HP7: one group of held assets with a cost basis. [percent] is on the group's totals, null when its cost is 0;
 * [realized] is null when none of its assets has a realized amount.
 */
data class HoldingGroup(
    val category: AssetCategory,
    val cost: BigDecimal,
    val value: BigDecimal,
    val unrealized: BigDecimal,
    val percent: BigDecimal?,
    val realized: BigDecimal?,
    val assets: List<HoldingRow>,
)

/** HP8: the stopped portfolio assets that have a realized amount, never in a group. */
data class StoppedHoldings(
    val realized: BigDecimal,
    val assets: List<HoldingRow>,
)

/**
 * S-209's card. [unrealized] sums the groups, null without one; [realized] sums every portfolio asset, the stopped
 * ones included, null when none has a realized amount; [stopped] is null when no stopped asset has one.
 */
data class HoldingsReport(
    val groups: List<HoldingGroup>,
    val unrealized: BigDecimal?,
    val realized: BigDecimal?,
    val stopped: StoppedHoldings?,
    /** "{n} / {m} tài sản trong danh mục có giá vốn": the assets in the groups. */
    val withCost: Int,
    /** The tracked portfolio assets. */
    val tracked: Int,
) {
    companion object {
        fun of(
            ledger: PortfolioLedger,
            today: LocalDate,
            collator: Collator,
        ): HoldingsReport {
            val portfolio = ledger.assets.filter { ledger.inPortfolio(it) }
            val rows =
                portfolio.associate {
                    it.id to
                        HoldingRow(
                            it.id,
                            it.name,
                            it.method,
                            it.unit,
                            HoldingProfitLoss.of(it, ledger.transactions, today),
                        )
                }
            val byValueThenName =
                compareByDescending<HoldingRow> { it.profitLoss.value }.thenBy(collator) { it.name }
            // HP2 has an amount only for a tracked asset with a cost basis and a current valuation.
            val groups =
                portfolio
                    .filter { rows.getValue(it.id).profitLoss.unrealized != null }
                    .groupBy { it.categoryId }
                    .map { (categoryId, assets) ->
                        group(
                            ledger.categories.first { it.id == categoryId },
                            assets.map { rows.getValue(it.id) }.sortedWith(byValueThenName),
                        )
                    }.sortedWith(compareByDescending<HoldingGroup> { it.value }.thenBy { it.category.sortOrder })
            val stopped =
                portfolio
                    .filter { it.status == AssetStatus.STOPPED }
                    .map { rows.getValue(it.id) }
                    .filter { it.profitLoss.realized.amount != null }
                    .sortedWith(compareBy(collator) { it.name })
            return HoldingsReport(
                groups = groups,
                unrealized = groups.map { it.unrealized }.reduceOrNull(BigDecimal::add),
                realized = realizedOf(rows.values),
                stopped = realizedOf(stopped)?.let { StoppedHoldings(it, stopped) },
                withCost = groups.sumOf { it.assets.size },
                tracked = portfolio.count { it.status == AssetStatus.TRACKED },
            )
        }

        private fun group(
            category: AssetCategory,
            assets: List<HoldingRow>,
        ): HoldingGroup {
            val cost = assets.map { it.profitLoss.costBasis!! }.reduce(BigDecimal::add)
            val value = assets.map { it.profitLoss.value!! }.reduce(BigDecimal::add)
            val unrealized = value - cost
            return HoldingGroup(
                category,
                cost,
                value,
                unrealized,
                SharePercent.of(unrealized, cost),
                realizedOf(assets),
                assets,
            )
        }

        private fun realizedOf(rows: Collection<HoldingRow>): BigDecimal? =
            rows.mapNotNull { it.profitLoss.realized.amount }.reduceOrNull(BigDecimal::add)
    }
}
