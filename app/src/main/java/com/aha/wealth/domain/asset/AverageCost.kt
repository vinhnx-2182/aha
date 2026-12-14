package com.aha.wealth.domain.asset

import java.math.BigDecimal
import java.math.RoundingMode

/** HP3 of F-106, also S7's cell: cost basis over the current quantity, rounded half-up to whole dong. */
object AverageCost {
    fun of(
        costBasis: BigDecimal?,
        quantity: BigDecimal?,
    ): BigDecimal? =
        if (costBasis == null || quantity == null || quantity.signum() <= 0) {
            null
        } else {
            costBasis.divide(quantity, 0, RoundingMode.HALF_UP)
        }
}
