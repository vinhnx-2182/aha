package com.aha.wealth.domain.analytics.holding

import com.aha.wealth.domain.asset.ValuationMethod
import com.aha.wealth.domain.portfolio.PortfolioFixtureA
import com.aha.wealth.domain.transaction.AssetTransaction
import com.aha.wealth.domain.transaction.TransactionStatus
import com.aha.wealth.domain.transaction.TransactionType
import com.aha.wealth.domain.transaction.testTransaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

/** HP2, HP3 and HP6 for one asset. The expected figures are worked by hand, not read from the code. */
class HoldingProfitLossTest {
    private val fixture = PortfolioFixtureA
    private val ledger = fixture.ledger()

    private fun sampleA(id: String) = HoldingProfitLoss.of(ledger.asset(id)!!, ledger.transactions, fixture.today)

    private fun xyz(
        costBasis: String? = "86000000",
        value: String = "98000000",
        transactions: List<AssetTransaction> = emptyList(),
    ) = HoldingProfitLoss.of(
        XyzExample.ledgerAsset(
            XyzExample.asset.copy(costBasis = costBasis?.let(::BigDecimal)),
            listOf(XyzExample.valuation(LocalDate.of(2026, 12, 10), value, "2000")),
        ),
        transactions,
        XyzExample.today,
    )

    @Test
    fun theXyzExampleOfTheSpec() {
        // 98.000.000 − 86.000.000 = 12.000.000; 12 ÷ 86 = 13,95% → 14,0%; 86.000.000 ÷ 2.000 = 43.000.
        // Sold 25.000.000 against 21.500.000 of cost: 3.500.000 realized.
        val result = HoldingProfitLoss.of(XyzExample.ledgerAsset(), listOf(XyzExample.sale()), XyzExample.today)

        assertEquals(BigDecimal("86000000"), result.costBasis)
        assertEquals(BigDecimal("98000000"), result.value)
        assertEquals(BigDecimal("12000000"), result.unrealized)
        assertEquals(BigDecimal("14.0"), result.percent)
        assertEquals(BigDecimal("43000"), result.averageCost)
        assertEquals(
            Realized(BigDecimal("3500000"), 1, Sale(BigDecimal("500"), XyzExample.saleDay), 0),
            result.realized,
        )
        assertNull(result.transfer)
    }

    @Test
    fun cancellingTheSaleLeavesNoRealizedFigure() {
        val result =
            HoldingProfitLoss.of(
                XyzExample.ledgerAsset(),
                listOf(XyzExample.sale(TransactionStatus.CANCELED)),
                XyzExample.today,
            )

        assertEquals(Realized(null, 0, null, 0), result.realized)
    }

    @Test
    fun sampleAStocksAndFundsShowTheirGain() {
        // ABC: 14.250.000 − 12.750.000 = 1.500.000; 1,5 ÷ 12,75 = 11,76% → 11,8%; 12.750.000 ÷ 150 = 85.000.
        val abc = sampleA("abc")
        assertEquals(BigDecimal("1500000"), abc.unrealized)
        assertEquals(BigDecimal("11.8"), abc.percent)
        assertEquals(BigDecimal("85000"), abc.averageCost)
        assertNull(abc.realized.amount)
        // Fund C: 58 − 50 = 8M, 16,0%. Savings A: 210 − 208 = 2M; 2 ÷ 208 = 0,96% → 1,0%. Neither has an average.
        val fund = sampleA("fund-c")
        assertEquals(listOf(BigDecimal("8000000"), BigDecimal("16.0")), listOf(fund.unrealized, fund.percent))
        assertNull(fund.averageCost)
        val savings = sampleA("sav-a")
        assertEquals(listOf(BigDecimal("2000000"), BigDecimal("1.0")), listOf(savings.unrealized, savings.percent))
        assertNull(savings.averageCost)
    }

    @Test
    fun sampleAAssetsWithoutACostBasisHaveNoGain() {
        listOf("gold", "sav-d", "waiting").map(::sampleA).forEach {
            assertNull(it.costBasis)
            assertNull(it.unrealized)
            assertNull(it.percent)
            assertNull(it.averageCost)
        }
    }

    @Test
    fun aZeroCostBasisHasAGainButNoPercent() {
        val result = xyz(costBasis = "0")

        assertEquals(BigDecimal("98000000"), result.unrealized)
        assertNull(result.percent)
        assertEquals(BigDecimal("0"), result.averageCost)
    }

    @Test
    fun thePercentRoundsHalfUpAtTheBoundary() {
        // 21 ÷ 2.000 = 1,05% → 1,1% (half-even would give 1,0%); a loss rounds away from zero the same way.
        assertEquals(BigDecimal("1.1"), xyz(costBasis = "2000", value = "2021").percent)
        assertEquals(BigDecimal("-1.1"), xyz(costBasis = "2000", value = "1979").percent)
        assertEquals(BigDecimal("-21"), xyz(costBasis = "2000", value = "1979").unrealized)
    }

    @Test
    fun aDecimalQuantityHasAnAverageCost() {
        val gold = XyzExample.asset.copy(costBasis = BigDecimal("55000000"))
        val result =
            HoldingProfitLoss.of(
                XyzExample.ledgerAsset(
                    gold,
                    listOf(XyzExample.valuation(LocalDate.of(2026, 12, 10), "60000000", "0.5")),
                ),
                emptyList(),
                XyzExample.today,
            )

        assertEquals(BigDecimal("110000000"), result.averageCost)
    }

    @Test
    fun aTotalValueAssetHasNoAverageCost() {
        val fund = XyzExample.asset.copy(valuationMethod = ValuationMethod.TOTAL_VALUE, unit = null)
        val result = HoldingProfitLoss.of(XyzExample.ledgerAsset(fund), emptyList(), XyzExample.today)

        assertEquals(BigDecimal("12000000"), result.unrealized)
        assertNull(result.averageCost)
    }

    @Test
    fun aStoppedAssetKeepsOnlyItsRealizedProfit() {
        val result =
            HoldingProfitLoss.of(
                XyzExample.ledgerAsset(XyzExample.stopped()),
                listOf(XyzExample.sale()),
                XyzExample.today,
            )

        assertNull(result.unrealized)
        assertNull(result.percent)
        assertNull(result.averageCost)
        assertEquals(BigDecimal("3500000"), result.realized.amount)
    }

    private fun transfer(
        id: String,
        from: String,
        to: String,
        date: LocalDate,
        status: TransactionStatus = TransactionStatus.ACTIVE,
    ) = testTransaction(
        TransactionType.TRANSFER,
        "10000000",
        id = id,
        assetId = from,
        counterAssetId = to,
        date = date,
        status = status,
    )

    @Test
    fun aTransferMarksTheAssetAsSourceAndAsTarget() {
        val dec5 = LocalDate.of(2026, 12, 5)
        val nov1 = LocalDate.of(2026, 11, 1)

        assertEquals(dec5, xyz(transactions = listOf(transfer("t1", "xyz", "cash", dec5))).transfer)
        assertEquals(dec5, xyz(transactions = listOf(transfer("t1", "cash", "xyz", dec5))).transfer)
        // The latest active one wins, whichever side the asset was on.
        val both = listOf(transfer("t1", "xyz", "cash", nov1), transfer("t2", "cash", "xyz", dec5))
        assertEquals(dec5, xyz(transactions = both).transfer)
    }

    @Test
    fun aCanceledTransferOrAnotherAssetsTransferLeavesNoMark() {
        val dec5 = LocalDate.of(2026, 12, 5)
        val canceled = transfer("t1", "cash", "xyz", dec5, TransactionStatus.CANCELED)
        val elsewhere = transfer("t2", "cash", "fund", dec5)

        assertNull(xyz(transactions = listOf(canceled, elsewhere)).transfer)
    }
}
