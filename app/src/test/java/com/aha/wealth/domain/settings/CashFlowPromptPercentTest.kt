package com.aha.wealth.domain.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

/** QP6 of F-103: 0,5 to 50, at most one decimal digit, "," as the decimal separator. */
class CashFlowPromptPercentTest {
    @Test
    fun theDefaultIsTwoPercent() {
        assertEquals(BigDecimal("2"), CashFlowPromptPercent.DEFAULT)
    }

    @Test
    fun theBoundsAreAccepted() {
        assertEquals(BigDecimal("0.5"), CashFlowPromptPercent.parse("0,5"))
        assertEquals(BigDecimal("50"), CashFlowPromptPercent.parse("50"))
    }

    @Test
    fun aValueOutsideTheBoundsIsRefused() {
        assertNull(CashFlowPromptPercent.parse("0,4"))
        assertNull(CashFlowPromptPercent.parse("50,1"))
        assertNull(CashFlowPromptPercent.parse("0"))
        assertNull(CashFlowPromptPercent.parse("51"))
    }

    @Test
    fun twoDecimalDigitsAreRefused() {
        assertNull(CashFlowPromptPercent.parse("2,55"))
        assertNull(CashFlowPromptPercent.parse("2,50"))
    }

    @Test
    fun textThatIsNotANumberIsRefused() {
        assertNull(CashFlowPromptPercent.parse(""))
        assertNull(CashFlowPromptPercent.parse("abc"))
        assertNull(CashFlowPromptPercent.parse("2,"))
        assertNull(CashFlowPromptPercent.parse("-2"))
        assertNull(CashFlowPromptPercent.parse("1e1"))
        assertNull(CashFlowPromptPercent.parse(null))
    }

    @Test
    fun aDotOrACommaBothSeparateTheDecimal() {
        assertEquals(BigDecimal("2.5"), CashFlowPromptPercent.parse("2,5"))
        assertEquals(BigDecimal("2.5"), CashFlowPromptPercent.parse("2.5"))
    }

    @Test
    fun aTrailingZeroDecimalEqualsTheWholeNumber() {
        assertEquals(BigDecimal("2"), CashFlowPromptPercent.parse("2,0"))
        assertEquals(BigDecimal("50"), CashFlowPromptPercent.parse("50,0"))
    }

    @Test
    fun formatShowsACommaAndNoTrailingZero() {
        assertEquals("2", CashFlowPromptPercent.format(BigDecimal("2")))
        assertEquals("2,5", CashFlowPromptPercent.format(BigDecimal("2.5")))
        assertEquals("50", CashFlowPromptPercent.format(BigDecimal("50")))
    }

    @Test
    fun storedTextIsPlainWithADot() {
        assertEquals("2.5", CashFlowPromptPercent.store(BigDecimal("2.5")))
        assertEquals("50", CashFlowPromptPercent.store(BigDecimal("50")))
    }
}
