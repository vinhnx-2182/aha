package com.aha.wealth.domain.transaction

import com.aha.wealth.domain.asset.testPlatform
import com.aha.wealth.domain.platform.InMemoryPlatformRepository
import com.aha.wealth.domain.portfolio.PortfolioFixtureA
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

/** S-203 opens one transaction by its id and keeps it current. */
class ObserveTransactionRowUseCaseTest {
    private val seeded = PortfolioFixtureA.seed()

    private fun TestScope.useCase() =
        ObserveTransactionRowUseCase(
            seeded.transactions,
            seeded.assets,
            InMemoryPlatformRepository(listOf(testPlatform())),
            seeded.categories,
            StandardTestDispatcher(testScheduler),
        )

    @Test
    fun theRowNamesTheAssetAndTellsHowTheMoneyMoved() =
        runTest {
            val row = useCase()("tx-fund").first()!!

            assertEquals("Quỹ mở C", row.assetName)
            assertEquals(BigDecimal("5000000"), row.transaction.amount)
            assertEquals(CashFlow.IN, row.cashFlow)
            assertNull(row.targetName)
        }

    @Test
    fun anUnknownIdGivesNoRow() =
        runTest {
            assertNull(useCase()("nope").first())
        }

    @Test
    fun aCanceledTransactionIsStillAvailableAndNoLongerMovesMoney() =
        runTest {
            seeded.transactions.update(
                PortfolioFixtureA.transactions
                    .first { it.id == "tx-fund" }
                    .copy(status = TransactionStatus.CANCELED, canceledAt = 2L),
                assetCostBasis = BigDecimal("45000000"),
            )

            val row = useCase()("tx-fund").first()!!

            assertEquals(TransactionStatus.CANCELED, row.transaction.status)
            assertEquals(CashFlow.NONE, row.cashFlow)
        }
}
