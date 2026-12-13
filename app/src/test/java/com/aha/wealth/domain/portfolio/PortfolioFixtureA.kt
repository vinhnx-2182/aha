package com.aha.wealth.domain.portfolio

import com.aha.wealth.domain.asset.Asset
import com.aha.wealth.domain.asset.AssetCategory
import com.aha.wealth.domain.asset.AssetRepository
import com.aha.wealth.domain.asset.AssetStatus
import com.aha.wealth.domain.asset.AssetUnit
import com.aha.wealth.domain.asset.DefaultAssetCategories
import com.aha.wealth.domain.asset.InMemoryAssetCategoryRepository
import com.aha.wealth.domain.asset.InMemoryAssetRepository
import com.aha.wealth.domain.asset.Valuation
import com.aha.wealth.domain.asset.ValuationMethod
import com.aha.wealth.domain.asset.ValuationSource
import com.aha.wealth.domain.platform.Platform
import com.aha.wealth.domain.platform.PlatformRepository
import com.aha.wealth.domain.platform.PlatformStatus
import com.aha.wealth.domain.platform.PlatformType
import com.aha.wealth.domain.quickupdate.InMemoryQuickUpdateRepository
import com.aha.wealth.domain.quickupdate.QuickUpdate
import com.aha.wealth.domain.quickupdate.QuickUpdateRepository
import com.aha.wealth.domain.transaction.AssetTransaction
import com.aha.wealth.domain.transaction.InMemoryTransactionRepository
import com.aha.wealth.domain.transaction.TransactionRepository
import com.aha.wealth.domain.transaction.TransactionType
import com.aha.wealth.domain.transaction.testTransaction
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneId

/** The repositories [PortfolioSampleA.seed] filled, for tests of use cases and screens. */
class SeededPortfolio(
    val categories: InMemoryAssetCategoryRepository,
    val assets: InMemoryAssetRepository,
    val transactions: InMemoryTransactionRepository,
    val quickUpdates: InMemoryQuickUpdateRepository,
    private val updateDays: List<LocalDate>,
) {
    /** Saves the quick updates themselves; their valuations are already seeded. */
    suspend fun saveQuickUpdates() {
        updateDays.forEachIndexed { index, day ->
            quickUpdates.save(QuickUpdate("q${index + 1}", day, 1L, 0, 0), emptyList(), emptyList())
        }
    }
}

/**
 * Sample data A of the F-101 spec, shared by every Phase 2.0 spec: three quick updates ([q1], [q2], [q3]), nine
 * assets, four transactions, on database v9 (real estate not invested). Every date hangs on [q3] so a flow test on
 * the real clock can move the whole sample; the spec's own dates are [PortfolioFixtureA] (q3 = 10/12/2026).
 */
open class PortfolioSampleA(
    val q3: LocalDate,
) {
    val zone: ZoneId = ZoneId.of("Asia/Ho_Chi_Minh")

    val q1: LocalDate = q3.minusMonths(2)
    val q2: LocalDate = q3.minusMonths(1)

    /** The day the new asset D starts and the old one B stops (01/12 in the spec). */
    val dec1: LocalDate = q3.minusDays(9)

    /** "Hôm nay" of the F-105 spec (15/12/2026): five days after the last quick update. */
    val today: LocalDate = q3.plusDays(5)

    private fun asset(
        id: String,
        name: String,
        categoryId: String,
        costBasis: String? = null,
        method: ValuationMethod = ValuationMethod.TOTAL_VALUE,
        unit: AssetUnit? = null,
        status: AssetStatus = AssetStatus.TRACKED,
        stoppedAt: Long? = null,
    ) = Asset(
        id,
        name,
        categoryId,
        "vcb",
        method,
        unit,
        "VND",
        costBasis?.let(::BigDecimal),
        null,
        status,
        stoppedAt,
        1L,
        1L,
    )

    val vietcombank = asset("vcb-cash", "Tài khoản Vietcombank", "cash")
    val apartment = asset("apartment", "Căn hộ", "real_estate")
    val savingsA = asset("sav-a", "Sổ tiết kiệm A", "deposit", costBasis = "208000000")
    val savingsB =
        asset(
            "sav-b",
            "Sổ tiết kiệm B",
            "deposit",
            costBasis = "48000000",
            status = AssetStatus.STOPPED,
            stoppedAt =
                dec1
                    .atTime(12, 0)
                    .atZone(zone)
                    .toInstant()
                    .toEpochMilli(),
        )
    val savingsD = asset("sav-d", "Sổ tiết kiệm D", "deposit")
    val fundC = asset("fund-c", "Quỹ mở C", "fund", costBasis = "50000000")
    val abc =
        asset(
            "abc",
            "Cổ phiếu ABC",
            "stock",
            costBasis = "12750000",
            method = ValuationMethod.QUANTITY_PRICE,
            unit = AssetUnit.SHARE,
        )
    val gold =
        asset(
            "gold",
            "Vàng miếng",
            "gold",
            method = ValuationMethod.QUANTITY_PRICE,
            unit = AssetUnit.LUONG,
        )
    val waiting = asset("waiting", "Tiền chờ đầu tư – Công ty CK B", "other")

    val assets = listOf(vietcombank, apartment, savingsA, savingsB, savingsD, fundC, abc, gold, waiting)

    private var created = 0L

    private fun valuation(
        asset: Asset,
        date: LocalDate,
        value: String,
        quantity: String? = null,
        unitPrice: String? = null,
        quickUpdateId: String? = null,
    ) = Valuation(
        id = "${asset.id}-$date",
        assetId = asset.id,
        valuationDate = date,
        quantity = quantity?.let(::BigDecimal),
        unitPrice = unitPrice?.let(::BigDecimal),
        value = BigDecimal(value),
        currency = "VND",
        source = ValuationSource.MANUAL,
        createdAt = ++created,
        quickUpdateId = quickUpdateId,
    )

    private fun onQuickUpdates(
        asset: Asset,
        vararg values: String,
    ) = listOf(q1, q2, q3).zip(values.toList()).mapIndexed { index, (date, value) ->
        valuation(asset, date, value, quickUpdateId = "q${index + 1}")
    }

    val valuations: List<Valuation> =
        onQuickUpdates(vietcombank, "30000000", "35000000", "40000000") +
            onQuickUpdates(apartment, "2500000000") +
            onQuickUpdates(savingsA, "199000000", "200000000", "210000000") +
            onQuickUpdates(savingsB, "49800000", "50000000") +
            valuation(savingsD, dec1, "50000000") +
            onQuickUpdates(fundC, "48000000", "50000000", "58000000") +
            listOf(
                valuation(abc, q1, "8800000", "100", "88000", "q1"),
                valuation(abc, q2, "9000000", "100", "90000", "q2"),
                valuation(abc, q3, "14250000", "150", "95000", "q3"),
                valuation(gold, q1.minusDays(8), "60000000", "0.5", "120000000"),
            ) +
            onQuickUpdates(waiting, "20000000", "20000000", "15250000")

    val transactions: List<AssetTransaction> =
        listOf(
            testTransaction(
                TransactionType.DEPOSIT,
                "100000000",
                id = "tx-apartment",
                assetId = apartment.id,
                date = q1.plusDays(10),
                createdAt = 1L,
            ),
            testTransaction(
                TransactionType.DEPOSIT,
                "5000000",
                id = "tx-fund",
                assetId = fundC.id,
                date = q2.plusDays(5),
                createdAt = 2L,
            ),
            testTransaction(
                TransactionType.DEPOSIT,
                "8000000",
                id = "tx-savings",
                assetId = savingsA.id,
                date = q3,
                note = "Từ cập nhật nhanh",
                createdAt = 3L,
            ),
            testTransaction(
                TransactionType.BUY,
                "4750000",
                id = "tx-abc",
                assetId = abc.id,
                date = q3,
                quantity = "50",
                unitPrice = "95000",
                fee = "0",
                note = "Từ cập nhật nhanh",
                createdAt = 4L,
            ),
        )

    val updateDays = listOf(q1, q2, q3)

    fun ledger(
        valuations: List<Valuation> = this.valuations,
        transactions: List<AssetTransaction> = this.transactions,
        assets: List<Asset> = this.assets,
        categories: List<AssetCategory> = DefaultAssetCategories.all,
    ) = PortfolioLedger.of(categories, assets, valuations, transactions, updateDays, zone)

    fun seed(): SeededPortfolio {
        val assetRepository = InMemoryAssetRepository(assets, valuations)
        val quickUpdates = InMemoryQuickUpdateRepository(assetRepository)
        return SeededPortfolio(
            InMemoryAssetCategoryRepository(DefaultAssetCategories.all),
            assetRepository,
            InMemoryTransactionRepository(assetRepository, transactions),
            quickUpdates,
            updateDays,
        )
    }

    /**
     * Writes the sample into the real repositories of a Hilt test: the quick updates first, then each asset with its
     * valuations, the stopped one stopped, and the transactions with the cost bases the sample states.
     */
    suspend fun load(
        platforms: PlatformRepository,
        assets: AssetRepository,
        transactions: TransactionRepository,
        quickUpdates: QuickUpdateRepository,
    ) {
        platforms.insert(Platform("vcb", "Vietcombank", PlatformType.BANK, null, PlatformStatus.ACTIVE, null, 1L, 1L))
        updateDays.forEachIndexed { index, day ->
            quickUpdates.save(QuickUpdate("q${index + 1}", day, 1L, 0, 0), emptyList(), emptyList())
        }
        this.assets.forEach { asset ->
            val own = valuations.filter { it.assetId == asset.id }
            assets.create(asset.copy(status = AssetStatus.TRACKED, stoppedAt = null), own.first())
            own.drop(1).forEach { assets.addValuation(it, null) }
            if (asset.status == AssetStatus.STOPPED) assets.update(asset)
        }
        this.transactions.forEach { tx -> transactions.record(tx, this.assets.first { it.id == tx.assetId }.costBasis) }
    }
}

/** The spec's own dates: q3 = 10/12/2026. */
object PortfolioFixtureA : PortfolioSampleA(LocalDate.of(2026, 12, 10))
