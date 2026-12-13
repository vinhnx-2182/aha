package com.aha.wealth.domain.transaction

import com.aha.wealth.domain.transaction.TransactionType.BUY
import com.aha.wealth.domain.transaction.TransactionType.DEPOSIT
import com.aha.wealth.domain.transaction.TransactionType.DIVIDEND
import com.aha.wealth.domain.transaction.TransactionType.FEE
import com.aha.wealth.domain.transaction.TransactionType.INTEREST
import com.aha.wealth.domain.transaction.TransactionType.OTHER
import com.aha.wealth.domain.transaction.TransactionType.SELL
import com.aha.wealth.domain.transaction.TransactionType.TRANSFER
import com.aha.wealth.domain.transaction.TransactionType.WITHDRAW
import org.junit.Assert.assertEquals
import org.junit.Test

class CashFlowClassifierTest {
    private fun of(
        tx: AssetTransaction,
        source: Boolean = true,
        target: Boolean = false,
    ) = CashFlowClassifier.of(tx, source, target)

    @Test
    fun depositsAndWithdrawalsMoveMoneyInAndOut() {
        assertEquals(CashFlow.IN, of(testTransaction(DEPOSIT, "10000000")))
        assertEquals(CashFlow.OUT, of(testTransaction(WITHDRAW, "10000000")))
    }

    @Test
    fun aTradeCountsOnlyWithItsSwitch() {
        assertEquals(CashFlow.IN, of(testTransaction(BUY, "9013500", externalMoney = true)))
        assertEquals(CashFlow.NONE, of(testTransaction(BUY, "9013500")))
        assertEquals(CashFlow.OUT, of(testTransaction(SELL, "18000000", externalMoney = true)))
        assertEquals(CashFlow.NONE, of(testTransaction(SELL, "18000000")))
    }

    @Test
    fun aTransferCountsWhenItCrossesTheInvestedPart() {
        val transfer = testTransaction(TRANSFER, "20000000", counterAssetId = "fund")

        assertEquals(CashFlow.IN, of(transfer, source = false, target = true))
        assertEquals(CashFlow.OUT, of(transfer, source = true, target = false))
        assertEquals(CashFlow.NONE, of(transfer, source = true, target = true))
        assertEquals(CashFlow.NONE, of(transfer, source = false, target = false))
    }

    @Test
    fun anAssetOutsideThePortfolioNeverMovesMoneyInOrOut() {
        assertEquals(CashFlow.NONE, of(testTransaction(DEPOSIT, "10000000"), source = false))
        assertEquals(CashFlow.NONE, of(testTransaction(WITHDRAW, "10000000"), source = false))
        assertEquals(CashFlow.NONE, of(testTransaction(BUY, "9013500", externalMoney = true), source = false))
        assertEquals(CashFlow.NONE, of(testTransaction(SELL, "18000000", externalMoney = true), source = false))
    }

    @Test
    fun theSwitchOfAnAssetInsideThePortfolioIsUnchangedByTheTargetGroup() {
        assertEquals(CashFlow.IN, of(testTransaction(DEPOSIT, "10000000"), source = true, target = true))
        assertEquals(CashFlow.OUT, of(testTransaction(SELL, "1", externalMoney = true), source = true, target = true))
    }

    @Test
    fun incomeFeesAndOthersNeverCount() {
        listOf(INTEREST, DIVIDEND, FEE, OTHER).forEach {
            assertEquals(CashFlow.NONE, of(testTransaction(it, "1500000")))
        }
    }

    @Test
    fun aCanceledTransactionNeverCounts() {
        val canceled = testTransaction(DEPOSIT, "10000000", status = TransactionStatus.CANCELED)

        assertEquals(CashFlow.NONE, of(canceled))
        assertEquals(
            CashFlow.NONE,
            of(
                testTransaction(TRANSFER, "1", counterAssetId = "fund", status = TransactionStatus.CANCELED),
                source = false,
                target = true,
            ),
        )
    }
}
