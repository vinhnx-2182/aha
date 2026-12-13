package com.aha.wealth.domain.analytics

import com.aha.wealth.domain.portfolio.FlowSource
import com.aha.wealth.domain.portfolio.PortfolioFixtureA
import com.aha.wealth.domain.portfolio.PortfolioFlow
import com.aha.wealth.domain.transaction.CashFlow
import com.aha.wealth.domain.transaction.InMemoryTransactionRepository
import com.aha.wealth.domain.transaction.TransactionType
import com.aha.wealth.domain.transaction.testTransaction
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

/** S-203's lines: each flow with the name of its asset and, for a transfer, of the asset on the other side. */
class ObserveFlowLinesUseCaseTest {
    private val fixture = PortfolioFixtureA
    private val seeded = fixture.seed()

    private fun TestScope.useCase(transactions: InMemoryTransactionRepository = seeded.transactions) =
        ObserveFlowLinesUseCase(seeded.assets, transactions, StandardTestDispatcher(testScheduler))

    private fun lastUpdateFlows() =
        (GainBreakdown.of(fixture.ledger(), PeriodChoice.LastUpdate, fixture.today) as GainResult.Available).flows

    @Test
    fun linesAreOrderedByDayThenByAssetName() =
        runTest {
            val lines = useCase()(lastUpdateFlows()).first()

            assertEquals(
                listOf(
                    "Quỹ mở C" to fixture.q2.plusDays(5),
                    "Sổ tiết kiệm B" to fixture.dec1,
                    "Sổ tiết kiệm D" to fixture.dec1,
                    "Sổ tiết kiệm A" to fixture.q3,
                ),
                lines.map { it.assetName to it.flow.date },
            )
            assertEquals(listOf(null, null, null, null), lines.map { it.otherName })
        }

    @Test
    fun aTransferIntoThePortfolioNamesWhereItCameFrom() =
        runTest {
            val transfer =
                testTransaction(
                    TransactionType.TRANSFER,
                    "3000000",
                    id = "move",
                    assetId = fixture.vietcombank.id,
                    counterAssetId = fixture.fundC.id,
                    date = fixture.q3,
                )
            val flow =
                PortfolioFlow(
                    fixture.q3,
                    BigDecimal("3000000"),
                    CashFlow.IN,
                    fixture.fundC.id,
                    FlowSource.Transaction("move", TransactionType.TRANSFER),
                )

            val line =
                useCase(
                    InMemoryTransactionRepository(seeded.assets, listOf(transfer)),
                )(listOf(flow)).first().single()

            assertEquals("Quỹ mở C", line.assetName)
            assertEquals("Tài khoản Vietcombank", line.otherName)
        }

    @Test
    fun aTransferOutOfThePortfolioNamesWhereItWent() =
        runTest {
            val transfer =
                testTransaction(
                    TransactionType.TRANSFER,
                    "3000000",
                    id = "move",
                    assetId = fixture.fundC.id,
                    counterAssetId = fixture.vietcombank.id,
                    date = fixture.q3,
                )
            val flow =
                PortfolioFlow(
                    fixture.q3,
                    BigDecimal("3000000"),
                    CashFlow.OUT,
                    fixture.fundC.id,
                    FlowSource.Transaction("move", TransactionType.TRANSFER),
                )

            val line =
                useCase(
                    InMemoryTransactionRepository(seeded.assets, listOf(transfer)),
                )(listOf(flow)).first().single()

            assertEquals("Quỹ mở C", line.assetName)
            assertEquals("Tài khoản Vietcombank", line.otherName)
        }

    @Test
    fun aDepositHasNoOtherSide() =
        runTest {
            val line = useCase()(lastUpdateFlows().filter { it.date == fixture.q3 }).first().single()

            assertNull(line.otherName)
        }
}
