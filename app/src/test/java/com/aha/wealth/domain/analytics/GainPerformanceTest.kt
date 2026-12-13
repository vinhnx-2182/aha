package com.aha.wealth.domain.analytics

import com.aha.wealth.domain.asset.Asset
import com.aha.wealth.domain.asset.AssetStatus
import com.aha.wealth.domain.asset.DefaultAssetCategories
import com.aha.wealth.domain.asset.Valuation
import com.aha.wealth.domain.asset.ValuationMethod
import com.aha.wealth.domain.asset.ValuationSource
import com.aha.wealth.domain.portfolio.PortfolioLedger
import com.aha.wealth.domain.transaction.TransactionType
import com.aha.wealth.domain.transaction.testTransaction
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneId

/** GS6 on the JVM: 100 assets, 120 update days and 5,000 transactions, the whole history in under half a second. */
class GainPerformanceTest {
    private val firstDay = LocalDate.of(2026, 1, 1)
    private val days = (0 until 120).map { firstDay.plusDays(it.toLong()) }

    private val assets =
        (0 until 100).map { index ->
            Asset(
                "a$index",
                "Quỹ $index",
                "fund",
                "vcb",
                ValuationMethod.TOTAL_VALUE,
                null,
                "VND",
                null,
                null,
                AssetStatus.TRACKED,
                null,
                1L,
                1L,
            )
        }

    private val valuations =
        assets.flatMap { asset ->
            days.mapIndexed { dayIndex, day ->
                Valuation(
                    "${asset.id}-$day",
                    asset.id,
                    day,
                    null,
                    null,
                    BigDecimal(1_000_000L + dayIndex * 10_000L),
                    "VND",
                    ValuationSource.MANUAL,
                    1L,
                    null,
                )
            }
        }

    private val transactions =
        (0 until 5_000).map { index ->
            testTransaction(
                TransactionType.DEPOSIT,
                "100000",
                id = "t$index",
                assetId = "a${index % 100}",
                date = days[index % days.size],
            )
        }

    @Test
    fun theWholeHistoryIsComputedInUnderHalfASecond() {
        val ledger =
            PortfolioLedger.of(DefaultAssetCategories.all, assets, valuations, transactions, days, ZoneId.of("UTC"))

        val startedAt = System.nanoTime()
        val result = GainBreakdown.of(ledger, PeriodChoice.All, days.last())
        val tookMillis = (System.nanoTime() - startedAt) / 1_000_000

        assertTrue(result is GainResult.Available)
        assertTrue("took $tookMillis ms", tookMillis < 500)
    }
}
