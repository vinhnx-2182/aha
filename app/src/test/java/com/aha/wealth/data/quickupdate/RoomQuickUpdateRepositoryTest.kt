package com.aha.wealth.data.quickupdate

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.cash.turbine.test
import com.aha.wealth.core.database.AhaDatabase
import com.aha.wealth.core.database.withAhaSetup
import com.aha.wealth.data.asset.RoomAssetRepository
import com.aha.wealth.data.platform.PlatformEntity
import com.aha.wealth.domain.asset.Asset
import com.aha.wealth.domain.asset.AssetStatus
import com.aha.wealth.domain.asset.Valuation
import com.aha.wealth.domain.asset.ValuationMethod
import com.aha.wealth.domain.asset.ValuationSource
import com.aha.wealth.domain.platform.PlatformStatus
import com.aha.wealth.domain.platform.PlatformType
import com.aha.wealth.domain.quickupdate.QuickUpdate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

/** F-005 U10: one quick update and its valuations are stored together or not at all. */
class RoomQuickUpdateRepositoryTest {
    private val database =
        Room
            .inMemoryDatabaseBuilder<AhaDatabase>()
            .setDriver(BundledSQLiteDriver())
            .withAhaSetup()
            .build()
    private val assets = RoomAssetRepository(database.assetDao())
    private val repository = RoomQuickUpdateRepository(database.quickUpdateDao())

    private val dec1 = LocalDate.of(2026, 12, 1)
    private val dec6 = LocalDate.of(2026, 12, 6)

    private fun deposit(id: String) =
        Asset(
            id,
            "Sổ $id",
            "deposit",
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

    private fun valuation(
        id: String,
        assetId: String,
        date: LocalDate,
        value: String,
        quickUpdateId: String? = null,
    ) = Valuation(id, assetId, date, null, null, BigDecimal(value), "VND", ValuationSource.MANUAL, 5L, quickUpdateId)

    private fun quickUpdate(id: String = "q1") = QuickUpdate(id, dec6, 99L, editedCount = 2, unchangedCount = 1)

    @Before
    fun addThreeAssets() =
        runTest {
            database.platformDao().insert(
                PlatformEntity(
                    "vcb",
                    "Vietcombank",
                    "vietcombank",
                    PlatformType.BANK,
                    null,
                    PlatformStatus.ACTIVE,
                    null,
                    1L,
                    1L,
                ),
            )
            listOf("a", "b", "c").forEach { assets.create(deposit(it), valuation("$it-first", it, dec1, "100")) }
        }

    @After
    fun closeDatabase() = database.close()

    private suspend fun ids(assetId: String) = assets.observeValuations(assetId).first().map { it.id }

    @Test
    fun aQuickUpdateIsStoredWithEveryValuationLinkedToIt() =
        runTest {
            repository.save(
                quickUpdate(),
                listOf("a", "b", "c").map { valuation("$it-q", it, dec6, "200", quickUpdateId = "q1") },
                replacedIds = emptyList(),
            )

            assertEquals(quickUpdate(), repository.get("q1"))
            assertEquals(listOf("a-q", "a-first"), ids("a"))
            assertEquals(
                "q1",
                assets
                    .observeById("b")
                    .first()
                    ?.current
                    ?.quickUpdateId,
            )
            assertEquals(listOf("q1", null), assets.observeValuations("c").first().map { it.quickUpdateId })
        }

    @Test
    fun theValuationDaysAreDistinctAndOldestFirstWhenTwoUpdatesShareADay() =
        runTest {
            repository.save(QuickUpdate("q-dec6-late", dec6, 200L, 1, 0), emptyList(), emptyList())
            repository.save(QuickUpdate("q-dec1", dec1, 150L, 1, 0), emptyList(), emptyList())
            repository.save(QuickUpdate("q-dec6", dec6, 100L, 1, 0), emptyList(), emptyList())

            assertEquals(listOf(dec1, dec6), repository.observeValuationDays().first())
        }

    @Test
    fun everyValuationOfEveryAssetComesBackByAssetThenDayThenCreation() =
        runTest {
            assets.addValuation(valuation("b-late", "b", dec6, "300"))
            assets.addValuation(valuation("a-late", "a", dec6, "300").copy(createdAt = 9L))
            assets.addValuation(valuation("a-same-day", "a", dec6, "310").copy(createdAt = 10L))

            assertEquals(
                listOf("a-first", "a-late", "a-same-day", "b-first", "b-late", "c-first"),
                assets.observeAllValuations().first().map { it.id },
            )
        }

    @Test
    fun aValuationOfTheSameDayIsReplacedAndOtherDaysAreLeftAlone() =
        runTest {
            assets.addValuation(valuation("a-dec6", "a", dec6, "150"))

            repository.save(
                quickUpdate(),
                listOf(valuation("a-q", "a", dec6, "200", "q1")),
                replacedIds = listOf("a-dec6"),
            )

            assertEquals(listOf("a-q", "a-first"), ids("a"))
            assertEquals(
                BigDecimal("200"),
                assets
                    .observeById("a")
                    .first()
                    ?.current
                    ?.value,
            )
        }

    @Test
    fun aFailureLeavesNothingOfTheQuickUpdate() =
        runTest {
            assets.addValuation(valuation("a-dec6", "a", dec6, "150"))

            val failed =
                runCatching {
                    repository.save(
                        quickUpdate(),
                        listOf(valuation("a-q", "a", dec6, "200", "q1"), valuation("x-q", "nobody", dec6, "1", "q1")),
                        replacedIds = listOf("a-dec6"),
                    )
                }.isFailure

            assertTrue(failed)
            assertEquals(null, repository.get("q1"))
            assertEquals(listOf("a-dec6", "a-first"), ids("a"))
        }

    @Test
    fun aHundredValuationsAreSavedWithinASecond() =
        runTest {
            (1..97).forEach { assets.create(deposit("n$it"), valuation("n$it-first", "n$it", dec1, "1")) }
            val all = listOf("a", "b", "c") + (1..97).map { "n$it" }

            val started = System.nanoTime()
            repository.save(quickUpdate(), all.map { valuation("$it-q", it, dec6, "2", "q1") }, emptyList())
            val millis = (System.nanoTime() - started) / 1_000_000

            assertTrue("took $millis ms", millis < 1_000)
            assertEquals(2, ids("n50").size)
        }

    @Test
    fun theLatestQuickUpdateIsTheNewestDayThenTheLastSavedAndFollowsEachSave() =
        runTest {
            repository.observeLatest().test {
                assertNull(awaitItem())

                repository.save(QuickUpdate("dec6-early", dec6, 10L, 1, 0), emptyList(), emptyList())
                assertEquals("dec6-early", awaitItem()?.id)

                repository.save(QuickUpdate("dec1-late", dec1, 50L, 1, 0), emptyList(), emptyList())
                repository.save(QuickUpdate("dec6-late", dec6, 20L, 1, 0), emptyList(), emptyList())
                var latest = awaitItem()
                while (latest?.id != "dec6-late") {
                    assertEquals("dec6-early", latest?.id)
                    latest = awaitItem()
                }
                cancelAndIgnoreRemainingEvents()
            }
            assertEquals(dec6, repository.observeLatest().first()?.valuationDate)
        }
}
