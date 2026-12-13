package com.aha.wealth.domain.settings

import java.math.BigDecimal

/** QP6 of F-103: the `cash_flow_prompt_percent` values. A missing or unreadable value means [DEFAULT]. */
object CashFlowPromptPercent {
    val DEFAULT: BigDecimal = BigDecimal("2")
    val MIN: BigDecimal = BigDecimal("0.5")
    val MAX: BigDecimal = BigDecimal("50")

    private val SHAPE = Regex("""\d+([.,]\d)?""")

    /** A number from [MIN] to [MAX] with at most one decimal digit; "," or "." separates the decimal. */
    fun parse(text: String?): BigDecimal? {
        if (text == null || !SHAPE.matches(text)) return null
        return normalize(BigDecimal(text.replace(',', '.'))).takeIf(::isValid)
    }

    fun isValid(value: BigDecimal): Boolean = value >= MIN && value <= MAX && normalize(value).scale() <= 1

    /** The text the owner sees: "2", "2,5". */
    fun format(value: BigDecimal): String = store(value).replace('.', ',')

    /** The text kept in `app_setting`: "2", "2.5". */
    fun store(value: BigDecimal): String = normalize(value).toPlainString()

    private fun normalize(value: BigDecimal): BigDecimal =
        value.stripTrailingZeros().let { if (it.scale() < 0) it.setScale(0) else it }
}
