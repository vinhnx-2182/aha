package com.aha.wealth.domain.portfolio

import app.cash.turbine.test
import com.aha.wealth.domain.asset.AssetStatus
import com.aha.wealth.domain.portfolio.PortfolioFixtureA.saveQuickUpdates
import com.aha.wealth.domain.quickupdate.QuickUpdate
import com.aha.wealth.domain.transaction.TransactionType
import com.aha.wealth.domain.transaction.testTransaction
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class ObservePortfolioLedgerUseCaseTest {
    private val seeded = PortfolioFixtureA.seed()

    private fun TestScope.useCase() =
        ObservePortfolioLedgerUseCase(
            seeded.categories,
            seeded.assets,
            seeded.transactions,
            seeded.quickUpdates,
            PortfolioFixtureA.zone,
            StandardTestDispatcher(testScheduler),
        )

    @Test
    fun theLedgerHoldsEveryAssetValuationTransactionAndUpdateDay() =
        runTest {
            seeded.saveQuickUpdates()

            useCase()().test {
                val ledger = awaitItem()

                assertEquals(9, ledger.assets.size)
                assertEquals(9, ledger.categories.size)
                assertEquals(4, ledger.transactions.size)
                assertEquals(PortfolioFixtureA.updateDays, ledger.updateDays)
                assertEquals(PortfolioFixtureA.q1, ledger.firstUpdateDay)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun valuationsKeepTheirDayThenCreationOrderAndCarryQuantityPriceAndSource() =
        runTest {
            val shuffled = PortfolioFixtureA.valuations.reversed()

            val abc = PortfolioFixtureA.ledger(valuations = shuffled).assets.first { it.id == "abc" }

            assertEquals(
                listOf(PortfolioFixtureA.q1, PortfolioFixtureA.q2, PortfolioFixtureA.q3),
                abc.valuations.map { it.date },
            )
            assertEquals(listOf("100", "100", "150"), abc.valuations.map { it.quantity.toString() })
            assertEquals(
                "95000",
                abc.valuations
                    .last()
                    .unitPrice
                    .toString(),
            )
            assertEquals(com.aha.wealth.domain.asset.ValuationSource.MANUAL, abc.valuations.last().source)
            assertEquals(PortfolioFixtureA.q1, abc.startedOn)
        }

    @Test
    fun twoValuationsOnTheSameDayKeepTheLaterCreatedLast() =
        runTest {
            val day = LocalDate.of(2026, 12, 3)
            val first = PortfolioFixtureA.valuations.first { it.assetId == "sav-d" }
            val earlier = first.copy(id = "e", valuationDate = day, value = java.math.BigDecimal("1"), createdAt = 1L)
            val later = first.copy(id = "l", valuationDate = day, value = java.math.BigDecimal("2"), createdAt = 2L)

            val asset =
                PortfolioFixtureA
                    .ledger(valuations = listOf(later, earlier))
                    .assets
                    .first { it.id == "sav-d" }

            assertEquals(listOf("1", "2"), asset.valuations.map { it.value.toString() })
        }

    @Test
    fun aStoppedAssetKnowsItsStopDayInThisDevicesTimeZone() =
        runTest {
            val ledger = PortfolioFixtureA.ledger()

            assertEquals(LocalDate.of(2026, 12, 1), ledger.assets.first { it.id == "sav-b" }.stoppedOn)
            assertEquals(AssetStatus.STOPPED, ledger.assets.first { it.id == "sav-b" }.status)
            assertNull(ledger.assets.first { it.id == "sav-a" }.stoppedOn)
        }

    @Test
    fun anAssetStoppedLateInTheEveningStaysOnItsLocalDay() =
        runTest {
            val lateEvening =
                LocalDate
                    .of(2026, 12, 1)
                    .atTime(23, 30)
                    .atZone(PortfolioFixtureA.zone)
                    .toInstant()
            val stopped = PortfolioFixtureA.savingsB.copy(stoppedAt = lateEvening.toEpochMilli())

            val asset =
                PortfolioFixtureA
                    .ledger(assets = PortfolioFixtureA.assets.map { if (it.id == "sav-b") stopped else it })
                    .assets
                    .first { it.id == "sav-b" }

            assertEquals(LocalDate.of(2026, 12, 1), asset.stoppedOn)
            assertEquals(true, asset.countsOn(LocalDate.of(2026, 11, 30)))
            assertEquals(false, asset.countsOn(LocalDate.of(2026, 12, 1)))
        }

    @Test
    fun anAssetCountsFromItsFirstValuationAndReadsTheLatestValuationByThen() =
        runTest {
            val fund = PortfolioFixtureA.ledger().assets.first { it.id == "fund-c" }

            assertEquals(false, fund.countsOn(LocalDate.of(2026, 10, 9)))
            assertEquals(true, fund.countsOn(PortfolioFixtureA.q1))
            assertEquals("50000000", fund.valueOn(LocalDate.of(2026, 11, 20))?.toPlainString())
            assertNull(fund.valueOn(LocalDate.of(2026, 10, 9)))
        }

    @Test
    fun savingAValuationATransactionOrAQuickUpdateEmitsANewLedger() =
        runTest {
            seeded.saveQuickUpdates()

            useCase()().test {
                assertEquals(4, awaitItem().transactions.size)

                seeded.transactions.record(
                    testTransaction(
                        TransactionType.DEPOSIT,
                        "1000000",
                        id = "new",
                        assetId = "fund-c",
                        date = PortfolioFixtureA.q3,
                        createdAt = 9L,
                    ),
                    null,
                )
                assertEquals(5, awaitItem().transactions.size)

                seeded.quickUpdates.save(
                    QuickUpdate("q4", LocalDate.of(2026, 12, 11), 1L, 0, 0),
                    emptyList(),
                    emptyList(),
                )
                assertEquals(LocalDate.of(2026, 12, 11), awaitItem().updateDays.last())
                cancelAndIgnoreRemainingEvents()
            }
        }
}
