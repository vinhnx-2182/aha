package com.aha.wealth.domain.asset

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

/** HP3: cost basis over the current quantity, rounded half-up to whole dong. */
class AverageCostTest {
    private fun of(
        costBasis: String?,
        quantity: String?,
    ) = AverageCost.of(costBasis?.let(::BigDecimal), quantity?.let(::BigDecimal))

    @Test
    fun theAverageIsTheCostBasisOverTheQuantity() {
        assertEquals(BigDecimal("43000"), of("86000000", "2000"))
    }

    @Test
    fun theAverageIsRoundedHalfUpToWholeDong() {
        assertEquals(BigDecimal("3"), of("5", "2"))
        assertEquals(BigDecimal("33333333"), of("10000000", "0.3"))
    }

    @Test
    fun aDecimalQuantityIsFine() {
        assertEquals(BigDecimal("110000000"), of("55000000", "0.5"))
    }

    @Test
    fun thereIsNoAverageWithoutACostBasisOrAPositiveQuantity() {
        assertNull(of(null, "2000"))
        assertNull(of("86000000", null))
        assertNull(of("86000000", "0"))
    }
}
