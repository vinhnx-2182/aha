package com.aha.wealth.domain.quickupdate

import com.aha.wealth.domain.asset.AssetUnit
import com.aha.wealth.domain.asset.Valuation
import com.aha.wealth.domain.transaction.AssetTransaction
import java.math.BigDecimal

/**
 * F-103: a question S-205 asks after a quick update, about an edited row whose change no recorded transaction fully
 * explains. Computed when the update is saved, from the state before it was written (QP2).
 */
sealed interface CashFlowPrompt {
    val assetId: String
    val assetName: String

    /** QP2: the valuation the row had just before the update. */
    val before: Valuation

    /** QP3: the transactions already recorded between that valuation and the update. */
    val explainedBy: List<AssetTransaction>
}

/** A total-value row: [remaining] above 0 asks about a deposit, below 0 about a withdrawal. */
data class ValuePrompt(
    override val assetId: String,
    override val assetName: String,
    override val before: Valuation,
    val after: BigDecimal,
    /** QP3: what [explainedBy] account for, in money; negative when withdrawals outweigh deposits. */
    val explained: BigDecimal,
    override val explainedBy: List<AssetTransaction>,
    /** QP4: [after] − before − [explained]; never 0. */
    val remaining: BigDecimal,
    /** U11: the whole row's change as a percent with one decimal; null when the row was worth 0. */
    val percent: BigDecimal?,
) : CashFlowPrompt

/** A quantity × price row: [remainingQuantity] above 0 asks about a purchase, below 0 about a sale. */
data class QuantityPrompt(
    override val assetId: String,
    override val assetName: String,
    val unit: AssetUnit?,
    override val before: Valuation,
    val afterQuantity: BigDecimal,
    /** The price the update saved, which pre-fills the form. */
    val price: BigDecimal,
    /** QP3: what [explainedBy] account for, in units; negative when sales outweigh purchases. */
    val explainedQuantity: BigDecimal,
    override val explainedBy: List<AssetTransaction>,
    /** QP4: [afterQuantity] − before quantity − [explainedQuantity]; never 0. */
    val remainingQuantity: BigDecimal,
) : CashFlowPrompt {
    /** An open fund quotes "NAV / CCQ" instead of a price. */
    val isFund: Boolean get() = unit == AssetUnit.FUND_CERT
}
