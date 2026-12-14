package com.aha.wealth.presentation.quickupdate

import com.aha.wealth.domain.asset.AssetUnit
import com.aha.wealth.domain.quickupdate.QuantityPrompt
import com.aha.wealth.domain.quickupdate.QuickUpdateSummary
import com.aha.wealth.domain.quickupdate.ValuePrompt
import com.aha.wealth.domain.transaction.TransactionType
import com.aha.wealth.domain.transaction.sampleValuation
import com.aha.wealth.domain.transaction.testTransaction
import java.math.BigDecimal
import java.time.LocalDate

/** F-103's Q3 of sample set A: the update of 10/12/2026 against the valuations of 10/11/2026. */
val promptUpdateDate: LocalDate = LocalDate.of(2026, 12, 10)
val promptPreviousDate: LocalDate = LocalDate.of(2026, 11, 10)

val bookAPrompt =
    ValuePrompt(
        assetId = "so-a",
        assetName = "Sổ tiết kiệm A",
        before = sampleValuation("so-a", "200000000", date = promptPreviousDate),
        after = BigDecimal("210000000"),
        explained = BigDecimal.ZERO,
        explainedBy = emptyList(),
        remaining = BigDecimal("10000000"),
        percent = BigDecimal("5.0"),
    )

val fundCDeposit =
    testTransaction(
        TransactionType.DEPOSIT,
        "5000000",
        id = "c-1511",
        assetId = "quy-c",
        date = LocalDate.of(2026, 11, 15),
        costDelta = "5000000",
        note = "Nạp thêm",
    )

val fundCPrompt =
    ValuePrompt(
        assetId = "quy-c",
        assetName = "Quỹ mở C",
        before = sampleValuation("quy-c", "50000000", date = promptPreviousDate),
        after = BigDecimal("58000000"),
        explained = BigDecimal("5000000"),
        explainedBy = listOf(fundCDeposit),
        remaining = BigDecimal("3000000"),
        percent = BigDecimal("16.0"),
    )

val waitingCashPrompt =
    ValuePrompt(
        assetId = "cho",
        assetName = "Tiền chờ đầu tư – Công ty CK B",
        before = sampleValuation("cho", "20000000", date = promptPreviousDate),
        after = BigDecimal("15250000"),
        explained = BigDecimal.ZERO,
        explainedBy = emptyList(),
        remaining = BigDecimal("-4750000"),
        percent = BigDecimal("-23.8"),
    )

val abcPrompt =
    QuantityPrompt(
        assetId = "abc",
        assetName = "Cổ phiếu ABC",
        unit = AssetUnit.SHARE,
        before = sampleValuation("abc", "9500000", quantity = "100", unitPrice = "95000", date = promptPreviousDate),
        afterQuantity = BigDecimal("150"),
        price = BigDecimal("95000"),
        explainedQuantity = BigDecimal.ZERO,
        explainedBy = emptyList(),
        remainingQuantity = BigDecimal("50"),
    )

val promptSummary =
    QuickUpdateSummary(
        date = promptUpdateDate,
        editedCount = 5,
        unchangedCount = 2,
        totalBefore = BigDecimal("1000000000"),
        totalAfter = BigDecimal("1023000000"),
        prompts = listOf(bookAPrompt, fundCPrompt, waitingCashPrompt, abcPrompt),
    )
