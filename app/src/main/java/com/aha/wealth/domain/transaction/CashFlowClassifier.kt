package com.aha.wealth.domain.transaction

/** T5: whether a transaction moved money into the invested part, out of it, or neither. */
enum class CashFlow { IN, OUT, NONE }

object CashFlowClassifier {
    /**
     * PS4: money moves in or out only for an asset in the portfolio. [sourceInvests] and [targetInvests] are the
     * current `counts_as_investment` of the asset's group and of the receiving asset's group (a transfer only).
     */
    fun of(
        tx: AssetTransaction,
        sourceInvests: Boolean,
        targetInvests: Boolean = false,
    ): CashFlow =
        if (tx.status == TransactionStatus.CANCELED) {
            CashFlow.NONE
        } else {
            of(tx.type, tx.externalMoney, sourceInvests, targetInvests)
        }

    /** The same rule for a transaction not saved yet (TX-S2). */
    fun of(
        type: TransactionType,
        externalMoney: Boolean,
        sourceInvests: Boolean,
        targetInvests: Boolean = false,
    ): CashFlow =
        when {
            type == TransactionType.TRANSFER -> transfer(sourceInvests, targetInvests)
            !sourceInvests -> CashFlow.NONE
            type == TransactionType.DEPOSIT -> CashFlow.IN
            type == TransactionType.WITHDRAW -> CashFlow.OUT
            type == TransactionType.BUY && externalMoney -> CashFlow.IN
            type == TransactionType.SELL && externalMoney -> CashFlow.OUT
            else -> CashFlow.NONE
        }

    /** A transfer counts only when it crosses the invested part; TX-S1 says so before saving. */
    fun transfer(
        sourceInvests: Boolean,
        targetInvests: Boolean,
    ): CashFlow =
        when {
            !sourceInvests && targetInvests -> CashFlow.IN
            sourceInvests && !targetInvests -> CashFlow.OUT
            else -> CashFlow.NONE
        }
}
