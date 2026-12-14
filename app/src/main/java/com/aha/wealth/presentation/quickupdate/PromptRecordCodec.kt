package com.aha.wealth.presentation.quickupdate

import com.aha.wealth.domain.asset.Valuation
import com.aha.wealth.domain.asset.ValuationSource
import com.aha.wealth.domain.transaction.AssetTransaction
import com.aha.wealth.domain.transaction.TransactionStatus
import com.aha.wealth.domain.transaction.TransactionType
import java.math.BigDecimal
import java.time.LocalDate

/**
 * The valuation and the recorded transactions of a question as text for [QuickUpdateSummaryCodec]: a valuation's
 * fields joined by [VALUATION], the transactions by [TRANSACTIONS], a transaction's fields by [TRANSACTION]. A null is
 * an empty field.
 */
internal object PromptRecordCodec {
    private const val VALUATION = '\u001E'
    private const val TRANSACTIONS = '\u001D'
    private const val TRANSACTION = '\u001C'

    fun encode(v: Valuation): String =
        with(v) {
            join(
                VALUATION,
                id,
                assetId,
                valuationDate.toEpochDay(),
                quantity,
                unitPrice,
                value,
                currency,
                source.name,
                createdAt,
                quickUpdateId,
            )
        }

    fun valuation(text: String): Valuation {
        val f = text.split(VALUATION)
        return Valuation(
            id = f[0],
            assetId = f[1],
            valuationDate = LocalDate.ofEpochDay(f[2].toLong()),
            quantity = decimal(f[3]),
            unitPrice = decimal(f[4]),
            value = BigDecimal(f[5]),
            currency = f[6],
            source = ValuationSource.valueOf(f[7]),
            createdAt = f[8].toLong(),
            quickUpdateId = f[9].ifEmpty { null },
        )
    }

    fun encode(transactions: List<AssetTransaction>): String =
        transactions.joinToString(TRANSACTIONS.toString()) { tx ->
            with(tx) {
                join(
                    TRANSACTION,
                    id,
                    assetId,
                    counterAssetId,
                    type.name,
                    date.toEpochDay(),
                    quantity,
                    unitPrice,
                    fee,
                    amount,
                    externalMoney,
                    costDelta,
                    currency,
                    note,
                    status.name,
                    canceledAt,
                    createdAt,
                    updatedAt,
                )
            }
        }

    fun transactions(text: String): List<AssetTransaction> =
        if (text.isEmpty()) {
            emptyList()
        } else {
            text.split(TRANSACTIONS).map { line ->
                val f = line.split(TRANSACTION)
                AssetTransaction(
                    id = f[0],
                    assetId = f[1],
                    counterAssetId = f[2].ifEmpty { null },
                    type = TransactionType.valueOf(f[3]),
                    date = LocalDate.ofEpochDay(f[4].toLong()),
                    quantity = decimal(f[5]),
                    unitPrice = decimal(f[6]),
                    fee = decimal(f[7]),
                    amount = BigDecimal(f[8]),
                    externalMoney = f[9].toBoolean(),
                    costDelta = decimal(f[10]),
                    currency = f[11],
                    note = f[12].ifEmpty { null },
                    status = TransactionStatus.valueOf(f[13]),
                    canceledAt = f[14].ifEmpty { null }?.toLong(),
                    createdAt = f[15].toLong(),
                    updatedAt = f[16].toLong(),
                )
            }
        }

    /** Plain text of each field; a [BigDecimal] keeps its scale so the restored value is equal. */
    fun join(
        separator: Char,
        vararg fields: Any?,
    ): String =
        fields.joinToString(separator.toString()) {
            when (it) {
                null -> ""
                is BigDecimal -> it.toPlainString()
                else -> it.toString()
            }
        }

    fun decimal(text: String): BigDecimal? = text.ifEmpty { null }?.let(::BigDecimal)
}
