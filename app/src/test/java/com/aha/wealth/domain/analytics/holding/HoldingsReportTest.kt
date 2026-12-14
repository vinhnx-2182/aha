package com.aha.wealth.domain.analytics.holding

import com.aha.wealth.domain.asset.Asset
import com.aha.wealth.domain.asset.AssetUnit
import com.aha.wealth.domain.asset.Valuation
import com.aha.wealth.domain.asset.ValuationMethod
import com.aha.wealth.domain.portfolio.PortfolioFixtureA
import com.aha.wealth.domain.transaction.AssetTransaction
import com.aha.wealth.domain.transaction.TransactionType
import com.aha.wealth.domain.transaction.testTransaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.text.Collator
import java.util.Locale

/** HP7 and HP8: S-209's groups, totals and stopped section. The expected figures are worked by hand. */
class HoldingsReportTest {
    private val fixture = PortfolioFixtureA
    private val collator = Collator.getInstance(Locale.forLanguageTag("vi-VN"))

    private fun report(
        assets: List<Asset> = fixture.assets,
        extraSales: List<AssetTransaction> = emptyList(),
        valuations: List<Valuation> = fixture.valuations,
    ) = HoldingsReport.of(
        fixture.ledger(valuations = valuations, transactions = fixture.transactions + extraSales, assets = assets),
        fixture.today,
        collator,
    )

    private fun sale(
        assetId: String,
        amount: String,
        costDelta: String?,
    ) = testTransaction(
        TransactionType.SELL,
        amount,
        id = "$assetId-sale",
        assetId = assetId,
        date = fixture.q3,
        costDelta = costDelta,
    )

    private fun money(value: String) = BigDecimal(value)

    @Test
    fun sampleAHasThreeGroupsByValue() {
        val result = report()

        assertEquals(3 to 6, result.withCost to result.tracked)
        assertEquals(money("11500000"), result.unrealized)
        assertNull(result.realized)
        assertNull(result.stopped)
        assertEquals(listOf("deposit", "fund", "stock"), result.groups.map { it.category.id })
        // Deposit: 210 − 208 = 2M, 2 ÷ 208 = 0,96% → 1,0%. Fund: 58 − 50 = 8M, 16,0%. Stock: 1,5 ÷ 12,75 → 11,8%.
        val figures = result.groups.map { listOf(it.cost, it.value, it.unrealized, it.percent, it.realized) }
        assertEquals(
            listOf(
                listOf(money("208000000"), money("210000000"), money("2000000"), money("1.0"), null),
                listOf(money("50000000"), money("58000000"), money("8000000"), money("16.0"), null),
                listOf(money("12750000"), money("14250000"), money("1500000"), money("11.8"), null),
            ),
            figures,
        )
        // Savings D has no cost basis; Savings B is stopped: only Savings A is held in the deposit group.
        assertEquals(
            listOf(listOf("sav-a"), listOf("fund-c"), listOf("abc")),
            result.groups.map { g ->
                g.assets.map { it.assetId }
            },
        )
    }

    @Test
    fun anAssetRowCarriesWhatItsSublineNeeds() {
        val stocks =
            report()
                .groups
                .last()
                .assets
                .single()

        assertEquals("Cổ phiếu ABC", stocks.name)
        assertEquals(ValuationMethod.QUANTITY_PRICE to AssetUnit.SHARE, stocks.method to stocks.unit)
        assertEquals(money("85000"), stocks.profitLoss.averageCost)
        assertEquals(money("12750000"), stocks.profitLoss.costBasis)
        assertNull(stocks.profitLoss.transfer)
    }

    @Test
    fun aStoppedAssetWithASaleCountsInTheHeaderAndItsOwnSectionOnly() {
        // Savings B sold for 50.000.000 against its 48.000.000: +2.000.000. ABC sold 5.000.000 against 4.250.000: +750.000.
        val result =
            report(extraSales = listOf(sale("sav-b", "50000000", "-48000000"), sale("abc", "5000000", "-4250000")))

        assertEquals(money("2750000"), result.realized)
        assertEquals(money("2000000"), result.stopped!!.realized)
        assertEquals(listOf("sav-b"), result.stopped!!.assets.map { it.assetId })
        assertEquals(
            listOf("sav-a"),
            result.groups
                .first { it.category.id == "deposit" }
                .assets
                .map { it.assetId },
        )
        // Group realized: the stock group has a sale, the deposit group none of its own.
        assertEquals(money("750000"), result.groups.first { it.category.id == "stock" }.realized)
        assertNull(result.groups.first { it.category.id == "deposit" }.realized)
    }

    @Test
    fun aStoppedAssetWhoseSalesHadNoCostLeavesNoStoppedSection() {
        val result = report(extraSales = listOf(sale("sav-b", "50000000", null)))

        assertNull(result.stopped)
        assertNull(result.realized)
    }

    @Test
    fun aTrackedAssetWithoutCostStillAddsItsRealizedProfitToTheHeader() {
        // Gold sold before its cost basis was cleared: +1.000.000, yet it is in no group and not stopped.
        val result = report(extraSales = listOf(sale("gold", "11000000", "-10000000")))

        assertEquals(money("1000000"), result.realized)
        assertNull(result.stopped)
        assertEquals(3, result.withCost)
    }

    @Test
    fun anAssetOutsideThePortfolioNeverAppears() {
        val apartment = fixture.apartment.copy(costBasis = money("2000000000"))
        val result =
            report(
                assets = fixture.assets.map { if (it.id == apartment.id) apartment else it },
                extraSales = listOf(sale("apartment", "100000000", "-80000000")),
            )

        assertEquals(listOf("deposit", "fund", "stock"), result.groups.map { it.category.id })
        assertEquals(money("11500000"), result.unrealized)
        assertNull(result.realized)
        assertEquals(6, result.tracked)
    }

    @Test
    fun equalValuesFallBackOnVietnameseCollationAndGroupOrder() {
        // Two funds worth 58.000.000 each. "Đ" sorts after "D" and before "E" in Vietnamese, not after "Z".
        val em = fixture.fundC.copy(id = "fund-em", name = "Quỹ Em")
        val dong = fixture.fundC.copy(id = "fund-dong", name = "Quỹ Đông")
        val etf = fixture.fundC.copy(id = "etf-x", name = "ETF X", categoryId = "etf", costBasis = money("100000000"))
        val copies = listOf(em, dong, etf)
        val latest = fixture.valuations.last { it.assetId == "fund-c" }
        val valuations =
            fixture.valuations +
                copies.map {
                    latest.copy(
                        id = it.id,
                        assetId = it.id,
                        value =
                            if (it ==
                                etf
                            ) {
                                money("116000000")
                            } else {
                                latest.value
                            },
                    )
                }
        val result = report(assets = fixture.assets - fixture.fundC + copies, valuations = valuations)

        assertEquals(
            listOf("Quỹ Đông", "Quỹ Em"),
            result.groups
                .first { it.category.id == "fund" }
                .assets
                .map { it.name },
        )
        // Etf and fund both hold 116.000.000 of value and fall back on the group order: etf (5) before fund (6).
        assertEquals(listOf("deposit", "etf", "fund", "stock"), result.groups.map { it.category.id })
        assertNull(result.groups.first { it.category.id == "fund" }.realized)
        // Savings A, the ETF, both funds and ABC.
        assertEquals(5, result.withCost)
    }

    @Test
    fun withoutAnyCostThereIsNoGroupAndNoTotal() {
        val result = report(assets = fixture.assets.map { it.copy(costBasis = null) })

        assertEquals(emptyList<HoldingGroup>(), result.groups)
        assertNull(result.unrealized)
        assertEquals(0 to 6, result.withCost to result.tracked)
    }
}
