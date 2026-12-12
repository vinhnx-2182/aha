package com.aha.wealth.domain.portfolio

import com.aha.wealth.domain.transaction.AssetTransaction
import com.aha.wealth.domain.transaction.CashFlow
import com.aha.wealth.domain.transaction.CashFlowClassifier
import com.aha.wealth.domain.transaction.TransactionStatus
import com.aha.wealth.domain.transaction.TransactionType
import java.math.BigDecimal
import java.time.LocalDate

/** The flows of one period (PS8), oldest first, with their totals. */
data class PortfolioFlowsBetween(
    val flows: List<PortfolioFlow>,
    val deposits: BigDecimal,
    val withdrawals: BigDecimal,
)

object PortfolioFlows {
    /** PS8: the flows dated in (start, end]. A transaction on [start] belongs to the period before, one on [end] here. */
    fun between(
        ledger: PortfolioLedger,
        start: LocalDate,
        end: LocalDate,
    ): PortfolioFlowsBetween {
        val flows = all(ledger).filter { it.date.isAfter(start) && !it.date.isAfter(end) }
        return PortfolioFlowsBetween(flows, total(flows, CashFlow.IN), total(flows, CashFlow.OUT))
    }

    /** PS4, PS6 and PS7 together, oldest first. */
    fun all(ledger: PortfolioLedger): List<PortfolioFlow> =
        (
            transactionFlows(ledger) +
                ledger.assets.mapNotNull { newAssetDeposit(ledger, it) } +
                ledger.assets.mapNotNull { stoppedAssetWithdrawal(ledger, it) }
        ).sortedBy { it.date }

    /** PS4: every active transaction that moved money across the border of the portfolio. */
    fun transactionFlows(ledger: PortfolioLedger): List<PortfolioFlow> =
        ledger.transactions
            .filter { it.status == TransactionStatus.ACTIVE }
            .mapNotNull { tx ->
                val direction =
                    CashFlowClassifier.of(
                        tx,
                        ledger.inPortfolio(tx.assetId),
                        tx.counterAssetId?.let { ledger.inPortfolio(it) } ?: false,
                    )
                if (direction == CashFlow.NONE) {
                    null
                } else {
                    // A transfer into the portfolio is a deposit to the receiving asset, the only one inside it.
                    val asset = if (direction == CashFlow.IN) tx.counterAssetId ?: tx.assetId else tx.assetId
                    PortfolioFlow(tx.date, tx.amount, direction, asset, FlowSource.Transaction(tx.id, tx.type))
                }
            }

    /**
     * PS6: an asset that begins after the first quick update brings in its first value, less the money recorded as
     * going into it by then (never below zero).
     */
    fun newAssetDeposit(
        ledger: PortfolioLedger,
        asset: LedgerAsset,
    ): PortfolioFlow? {
        val firstUpdate = ledger.firstUpdateDay ?: return null
        val day = asset.startedOn
        if (!ledger.inPortfolio(asset) || !day.isAfter(firstUpdate) || !asset.countsOn(day)) return null
        val explained =
            ledger.transactions
                .filter {
                    it.status == TransactionStatus.ACTIVE &&
                        !it.date.isAfter(
                            day,
                        ) && it.bringsMoneyInto(asset.id)
                }.sumOf { it.amount }
        val firstValue = asset.valuations.first().value
        val amount = (firstValue - explained).max(BigDecimal.ZERO)
        return if (amount.signum() == 0) {
            null
        } else {
            PortfolioFlow(day, amount, CashFlow.IN, asset.id, FlowSource.NewAsset(firstValue, explained))
        }
    }

    /**
     * PS7: an asset stopped after the first quick update takes out its last value, less the money recorded as
     * leaving it since that valuation (never below zero).
     */
    fun stoppedAssetWithdrawal(
        ledger: PortfolioLedger,
        asset: LedgerAsset,
    ): PortfolioFlow? {
        val firstUpdate = ledger.firstUpdateDay ?: return null
        val day = asset.stoppedOn ?: return null
        if (!ledger.inPortfolio(asset) || !day.isAfter(firstUpdate) || !asset.startedOn.isBefore(day)) return null
        val last = asset.valuationOn(day) ?: return null
        val explained =
            ledger.transactions
                .filter {
                    it.status == TransactionStatus.ACTIVE &&
                        !it.date.isBefore(last.date) &&
                        !it.date.isAfter(day) &&
                        it.takesMoneyOutOf(asset.id)
                }.sumOf { it.amount }
        val amount = (last.value - explained).max(BigDecimal.ZERO)
        return if (amount.signum() == 0) {
            null
        } else {
            PortfolioFlow(day, amount, CashFlow.OUT, asset.id, FlowSource.StoppedAsset(last.value, explained))
        }
    }

    private fun total(
        flows: List<PortfolioFlow>,
        direction: CashFlow,
    ) = flows.filter { it.direction == direction }.fold(BigDecimal.ZERO) { sum, flow -> sum + flow.amount }

    /** PS6: a buy (with or without new money), a deposit, or a transfer received. */
    private fun AssetTransaction.bringsMoneyInto(assetId: String) =
        (assetId == this.assetId && (type == TransactionType.BUY || type == TransactionType.DEPOSIT)) ||
            (type == TransactionType.TRANSFER && counterAssetId == assetId)

    /** PS7: a sell (with or without money taken out), a withdrawal, or a transfer sent. */
    private fun AssetTransaction.takesMoneyOutOf(assetId: String) =
        assetId == this.assetId &&
            (type == TransactionType.SELL || type == TransactionType.WITHDRAW || type == TransactionType.TRANSFER)
}
