package com.aha.wealth.domain.analytics.holding

import com.aha.wealth.domain.transaction.AssetTransaction
import com.aha.wealth.domain.transaction.TransactionStatus
import com.aha.wealth.domain.transaction.TransactionType
import com.aha.wealth.domain.transaction.testTransaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

/** HP4 and HP5: the profit locked in by recorded sales of one asset. */
class RealizedTest {
    private val jun1 = LocalDate.of(2026, 6, 1)
    private val aug15 = LocalDate.of(2026, 8, 15)

    private fun sale(
        id: String,
        amount: String,
        costDelta: String?,
        date: LocalDate = aug15,
        quantity: String? = "100",
        fee: String? = null,
        status: TransactionStatus = TransactionStatus.ACTIVE,
        assetId: String = "xyz",
        createdAt: Long = 1L,
    ) = testTransaction(
        TransactionType.SELL,
        amount,
        id = id,
        assetId = assetId,
        date = date,
        quantity = quantity,
        fee = fee,
        costDelta = costDelta,
        status = status,
        createdAt = createdAt,
    )

    private fun of(vararg transactions: AssetTransaction) = Realized.of("xyz", transactions.toList())

    @Test
    fun severalSalesAddUpAndTheLatestOneIsKept() {
        // (5.000.000 − 4.300.000) + (3.000.000 − 3.500.000) = 700.000 − 500.000 = 200.000.
        val result =
            of(
                sale("late", "5000000", "-4300000", date = aug15, quantity = "100"),
                sale("early", "3000000", "-3500000", date = jun1, quantity = "70"),
            )

        assertEquals(Realized(BigDecimal("200000"), 2, Sale(BigDecimal("100"), aug15), 0), result)
    }

    @Test
    fun onTheSameDayTheSaleRecordedLastIsTheLatest() {
        val result =
            of(
                sale("second", "1000000", "-900000", quantity = "20", createdAt = 2L),
                sale("first", "1000000", "-900000", quantity = "10", createdAt = 1L),
            )

        assertEquals(Sale(BigDecimal("20"), aug15), result.latestSale)
    }

    @Test
    fun aSaleFeeIsAlreadyOutOfTheAmount() {
        // 100 × 50.000 less a 150.000 fee: 4.850.000 received, against 4.300.000 of cost.
        assertEquals(BigDecimal("550000"), of(sale("s", "4850000", "-4300000", fee = "150000")).amount)
    }

    @Test
    fun aCanceledSaleDoesNotCount() {
        val result =
            of(
                sale("kept", "5000000", "-4300000"),
                sale("canceled", "9000000", "-1000000", status = TransactionStatus.CANCELED),
                sale("canceled-unknown", "9000000", null, status = TransactionStatus.CANCELED),
            )

        assertEquals(Realized(BigDecimal("700000"), 1, Sale(BigDecimal("100"), aug15), 0), result)
    }

    @Test
    fun aWithdrawalIsNeverRealized() {
        val withdraw =
            testTransaction(TransactionType.WITHDRAW, "10000000", id = "w", assetId = "xyz", costDelta = "-9000000")

        assertEquals(Realized(null, 0, null, 0), of(withdraw))
    }

    @Test
    fun aSaleWithoutACostAtTheTimeIsOnlyCountedAsUnknown() {
        assertEquals(Realized(null, 0, null, 1), of(sale("unknown", "5000000", null)))
        val mixed =
            of(sale("unknown", "5000000", null, date = LocalDate.of(2026, 9, 1)), sale("known", "5000000", "-4300000"))
        assertEquals(Realized(BigDecimal("700000"), 1, Sale(BigDecimal("100"), aug15), 1), mixed)
    }

    @Test
    fun anotherAssetsSaleDoesNotCount() {
        assertNull(of(sale("other", "5000000", "-4300000", assetId = "abc")).amount)
    }

    @Test
    fun aTotalValueSaleHasNoQuantity() {
        assertEquals(Sale(null, aug15), of(sale("s", "5000000", "-4300000", quantity = null)).latestSale)
    }
}
