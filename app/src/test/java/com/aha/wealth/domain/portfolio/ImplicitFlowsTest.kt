package com.aha.wealth.domain.portfolio

import com.aha.wealth.domain.asset.Asset
import com.aha.wealth.domain.asset.AssetStatus
import com.aha.wealth.domain.asset.Valuation
import com.aha.wealth.domain.asset.ValuationSource
import com.aha.wealth.domain.transaction.CashFlow
import com.aha.wealth.domain.transaction.TransactionStatus
import com.aha.wealth.domain.transaction.TransactionType
import com.aha.wealth.domain.transaction.testTransaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

/** PS6 (a new asset brings its first value in) and PS7 (a stopped asset takes its value out), less what was recorded. */
class ImplicitFlowsTest {
    private val q1 = PortfolioFixtureA.q1
    private val q2 = PortfolioFixtureA.q2
    private val q3 = PortfolioFixtureA.q3
    private val dec1 = PortfolioFixtureA.dec1

    private fun stopped(
        asset: Asset,
        day: LocalDate,
    ) = asset.copy(
        status = AssetStatus.STOPPED,
        stoppedAt =
            day
                .atTime(12, 0)
                .atZone(PortfolioFixtureA.zone)
                .toInstant()
                .toEpochMilli(),
    )

    private fun valuation(
        asset: Asset,
        id: String,
        day: LocalDate,
        value: String,
        createdAt: Long = 100L,
    ) = Valuation(id, asset.id, day, null, null, BigDecimal(value), "VND", ValuationSource.MANUAL, createdAt)

    private fun deposit(
        assetId: String,
        amount: String,
        day: LocalDate,
        id: String = "d-$assetId-$amount",
        status: TransactionStatus = TransactionStatus.ACTIVE,
    ) = testTransaction(TransactionType.DEPOSIT, amount, id = id, assetId = assetId, date = day, status = status)

    private fun newAssetFlow(transactions: List<com.aha.wealth.domain.transaction.AssetTransaction>): PortfolioFlow? {
        val ledger = PortfolioFixtureA.ledger(transactions = transactions)
        return PortfolioFlows.newAssetDeposit(ledger, ledger.assets.first { it.id == "sav-d" })
    }

    // ---- PS6 ----

    @Test
    fun aNewAssetBringsItsFirstValueInOnItsFirstDay() {
        val flow = newAssetFlow(emptyList())!!

        assertEquals(dec1, flow.date)
        assertEquals(BigDecimal("50000000"), flow.amount)
        assertEquals(CashFlow.IN, flow.direction)
        assertEquals(FlowSource.NewAsset(BigDecimal("50000000"), BigDecimal.ZERO), flow.source)
    }

    @Test
    fun aDepositOfTheSameAmountMakesTheImplicitDepositZeroAndTheTotalStaysTheSame() {
        val ledger =
            PortfolioFixtureA.ledger(
                transactions =
                    PortfolioFixtureA.transactions + deposit("sav-d", "50000000", dec1),
            )

        val flows = PortfolioFlows.between(ledger, q2, q3)

        assertNull(PortfolioFlows.newAssetDeposit(ledger, ledger.assets.first { it.id == "sav-d" }))
        assertEquals(BigDecimal("63000000"), flows.deposits)
    }

    @Test
    fun aSmallerDepositLeavesTheRestAsAnImplicitDeposit() {
        val flow = newAssetFlow(listOf(deposit("sav-d", "20000000", dec1)))!!

        assertEquals(BigDecimal("30000000"), flow.amount)
        assertEquals(FlowSource.NewAsset(BigDecimal("50000000"), BigDecimal("20000000")), flow.source)
    }

    @Test
    fun aDepositRecordedBeforeTheFirstValuationCountsToo() {
        assertNull(newAssetFlow(listOf(deposit("sav-d", "50000000", dec1.minusDays(3)))))
    }

    @Test
    fun aDepositRecordedAfterTheFirstValuationDoesNot() {
        assertEquals(
            BigDecimal("50000000"),
            newAssetFlow(listOf(deposit("sav-d", "50000000", dec1.plusDays(1))))!!.amount,
        )
    }

    @Test
    fun aDepositLargerThanTheFirstValueNeverMakesANegativeFlow() {
        assertNull(newAssetFlow(listOf(deposit("sav-d", "80000000", dec1))))
    }

    @Test
    fun aCanceledDepositExplainsNothing() {
        val flow = newAssetFlow(listOf(deposit("sav-d", "50000000", dec1, status = TransactionStatus.CANCELED)))!!

        assertEquals(BigDecimal("50000000"), flow.amount)
    }

    @Test
    fun aBuyWithoutNewMoneyIsTheMoneyThatBoughtTheAssetSoNothingComesIn() {
        val buy = testTransaction(TransactionType.BUY, "50000000", id = "buy", assetId = "sav-d", date = dec1)
        val ledger = PortfolioFixtureA.ledger(transactions = listOf(buy))

        assertNull(PortfolioFlows.newAssetDeposit(ledger, ledger.assets.first { it.id == "sav-d" }))
        assertEquals(BigDecimal.ZERO, PortfolioFlows.between(ledger, q2, q3).deposits)
    }

    @Test
    fun aBuyWithNewMoneyIsCountedOnceNotTwice() {
        val buy =
            testTransaction(
                TransactionType.BUY,
                "50000000",
                id = "buy",
                assetId = "sav-d",
                date = dec1,
                externalMoney = true,
            )
        val ledger = PortfolioFixtureA.ledger(transactions = listOf(buy))

        assertEquals(BigDecimal("50000000"), PortfolioFlows.between(ledger, q2, q3).deposits)
    }

    @Test
    fun aTransferIntoTheNewAssetExplainsItsFirstValue() {
        val transfer =
            testTransaction(
                TransactionType.TRANSFER,
                "50000000",
                id = "t",
                assetId = "vcb-cash",
                counterAssetId = "sav-d",
                date = dec1,
            )
        val ledger = PortfolioFixtureA.ledger(transactions = listOf(transfer))

        assertNull(PortfolioFlows.newAssetDeposit(ledger, ledger.assets.first { it.id == "sav-d" }))
        // The transfer itself crosses the border of the portfolio, so it is the deposit.
        assertEquals(BigDecimal("50000000"), PortfolioFlows.between(ledger, q2, q3).deposits)
    }

    @Test
    fun anAssetThatStartedOnTheFirstQuickUpdateDayOrBeforeIsAnOpeningBalance() {
        val ledger = PortfolioFixtureA.ledger()

        listOf("sav-a", "fund-c", "abc", "gold", "waiting").forEach { id ->
            assertNull(id, PortfolioFlows.newAssetDeposit(ledger, ledger.assets.first { it.id == id }))
        }
    }

    @Test
    fun anAssetStartedTheDayAfterTheFirstQuickUpdateIsADeposit() {
        val late = PortfolioFixtureA.savingsD.copy(id = "late")
        val ledger =
            PortfolioFixtureA.ledger(
                assets = PortfolioFixtureA.assets + late,
                valuations = PortfolioFixtureA.valuations + valuation(late, "late-1", q1.plusDays(1), "9000000"),
            )

        assertEquals(
            BigDecimal("9000000"),
            PortfolioFlows
                .newAssetDeposit(
                    ledger,
                    ledger.assets.first {
                        it.id == "late"
                    },
                )!!
                .amount,
        )
    }

    @Test
    fun withoutAnyQuickUpdateNoAssetBringsAnythingIn() {
        val ledger =
            PortfolioLedger(
                PortfolioFixtureA.ledger().categories,
                PortfolioFixtureA.ledger().assets,
                PortfolioFixtureA.transactions,
                emptyList(),
            )

        assertEquals(
            emptyList<PortfolioFlow>(),
            PortfolioFlows.all(ledger).filter { it.source !is FlowSource.Transaction },
        )
        assertEquals(BigDecimal("13000000"), PortfolioFlows.between(ledger, LocalDate.MIN, q3).deposits)
    }

    @Test
    fun aNewAssetOutsideThePortfolioBringsNothingIn() {
        val flat = PortfolioFixtureA.apartment.copy(id = "flat")
        val ledger =
            PortfolioFixtureA.ledger(
                assets = PortfolioFixtureA.assets + flat,
                valuations = PortfolioFixtureA.valuations + valuation(flat, "flat-1", dec1, "900000000"),
            )

        assertNull(PortfolioFlows.newAssetDeposit(ledger, ledger.assets.first { it.id == "flat" }))
    }

    @Test
    fun anAssetCreatedAndStoppedOnTheSameDayBringsNothingInAndTakesNothingOut() {
        val oneDay = stopped(PortfolioFixtureA.savingsD, dec1)
        val ledger =
            PortfolioFixtureA.ledger(
                assets =
                    PortfolioFixtureA.assets.map {
                        if (it.id ==
                            "sav-d"
                        ) {
                            oneDay
                        } else {
                            it
                        }
                    },
            )
        val asset = ledger.assets.first { it.id == "sav-d" }

        assertNull(PortfolioFlows.newAssetDeposit(ledger, asset))
        assertNull(PortfolioFlows.stoppedAssetWithdrawal(ledger, asset))
    }

    // ---- PS7 ----

    private fun withdrawalOf(
        assetId: String,
        transactions: List<com.aha.wealth.domain.transaction.AssetTransaction>,
        stoppedOn: LocalDate = dec1,
        assets: List<Asset> = PortfolioFixtureA.assets,
        valuations: List<Valuation> = PortfolioFixtureA.valuations,
    ): PortfolioFlow? {
        val ledger =
            PortfolioFixtureA.ledger(
                assets = assets.map { if (it.id == assetId) stopped(it, stoppedOn) else it },
                valuations = valuations,
                transactions = transactions,
            )
        return PortfolioFlows.stoppedAssetWithdrawal(ledger, ledger.assets.first { it.id == assetId })
    }

    @Test
    fun aStoppedAssetTakesItsLastValueOut() {
        val flow =
            PortfolioFlows.stoppedAssetWithdrawal(
                PortfolioFixtureA.ledger(),
                PortfolioFixtureA.ledger().assets.first {
                    it.id ==
                        "sav-b"
                },
            )!!

        assertEquals(dec1, flow.date)
        assertEquals(BigDecimal("50000000"), flow.amount)
        assertEquals(CashFlow.OUT, flow.direction)
        assertEquals("sav-b", flow.assetId)
    }

    @Test
    fun aSellThatEmptiedTheAssetBeforeItWasStoppedLeavesNothingToTakeOut() {
        // Variant of sample A: no 10/12 valuation or buy of ABC; sold 100 on 05/12 for 9.200.000, stopped on 08/12.
        val sell =
            testTransaction(
                TransactionType.SELL,
                "9200000",
                id = "sell",
                assetId = "abc",
                date = LocalDate.of(2026, 12, 5),
                quantity = "100",
                unitPrice = "92000",
            )

        val flow =
            withdrawalOf(
                "abc",
                listOf(sell),
                stoppedOn = LocalDate.of(2026, 12, 8),
                valuations = PortfolioFixtureA.valuations.filterNot { it.assetId == "abc" && it.valuationDate == q3 },
            )

        assertNull(flow)
    }

    @Test
    fun aSellSmallerThanTheValueLeavesTheRestAsAWithdrawal() {
        val sell =
            testTransaction(
                TransactionType.SELL,
                "3000000",
                id = "sell",
                assetId = "fund-c",
                date = LocalDate.of(2026, 11, 20),
            )

        assertEquals(BigDecimal("47000000"), withdrawalOf("fund-c", listOf(sell))!!.amount)
    }

    @Test
    fun aWithdrawalAndATransferOutBothExplainTheValueTakenOut() {
        val withdraw =
            testTransaction(
                TransactionType.WITHDRAW,
                "10000000",
                id = "w",
                assetId = "fund-c",
                date = LocalDate.of(2026, 11, 20),
            )
        val transfer =
            testTransaction(
                TransactionType.TRANSFER,
                "5000000",
                id = "t",
                assetId = "fund-c",
                counterAssetId = "sav-a",
                date = LocalDate.of(2026, 11, 25),
            )

        val flow = withdrawalOf("fund-c", listOf(withdraw, transfer))!!

        assertEquals(BigDecimal("35000000"), flow.amount)
        assertEquals(FlowSource.StoppedAsset(BigDecimal("50000000"), BigDecimal("15000000")), flow.source)
    }

    @Test
    fun aSellBeforeTheLastValuationIsAlreadyInThatValueAndDoesNotCount() {
        val before =
            testTransaction(TransactionType.SELL, "9000000", id = "old", assetId = "fund-c", date = q2.minusDays(1))
        val onTheDay = testTransaction(TransactionType.SELL, "1000000", id = "same", assetId = "fund-c", date = q2)

        assertEquals(BigDecimal("49000000"), withdrawalOf("fund-c", listOf(before, onTheDay))!!.amount)
    }

    @Test
    fun aSellAfterTheStopDayDoesNotCountEither() {
        val after =
            testTransaction(TransactionType.SELL, "9000000", id = "late", assetId = "fund-c", date = dec1.plusDays(1))

        assertEquals(BigDecimal("50000000"), withdrawalOf("fund-c", listOf(after))!!.amount)
    }

    @Test
    fun aBuyOrADepositDoesNotReduceWhatIsTakenOut() {
        val buy =
            testTransaction(
                TransactionType.BUY,
                "9000000",
                id = "buy",
                assetId = "fund-c",
                date = LocalDate.of(2026, 11, 20),
            )
        val deposit = deposit("fund-c", "1000000", LocalDate.of(2026, 11, 21))

        assertEquals(BigDecimal("50000000"), withdrawalOf("fund-c", listOf(buy, deposit))!!.amount)
    }

    @Test
    fun aCanceledSellExplainsNothing() {
        val sell =
            testTransaction(
                TransactionType.SELL,
                "9000000",
                id = "s",
                assetId = "fund-c",
                date = LocalDate.of(2026, 11, 20),
                status = TransactionStatus.CANCELED,
            )

        assertEquals(BigDecimal("50000000"), withdrawalOf("fund-c", listOf(sell))!!.amount)
    }

    @Test
    fun anAssetStoppedOnOrBeforeTheFirstQuickUpdateDayTakesNothingOut() {
        assertNull(withdrawalOf("sav-a", emptyList(), stoppedOn = q1))
        assertNull(withdrawalOf("sav-a", emptyList(), stoppedOn = q1.minusDays(1)))
        assertEquals(BigDecimal("200000000"), withdrawalOf("sav-a", emptyList(), stoppedOn = q1.plusDays(31))!!.amount)
    }

    @Test
    fun aStoppedAssetOutsideThePortfolioTakesNothingOut() {
        assertNull(withdrawalOf("apartment", emptyList()))
    }

    @Test
    fun anAssetStillBeingTrackedTakesNothingOut() {
        val ledger = PortfolioFixtureA.ledger()

        assertNull(PortfolioFlows.stoppedAssetWithdrawal(ledger, ledger.assets.first { it.id == "sav-a" }))
    }

    @Test
    fun aWithdrawalOnTheStopDayIsInThePeriodThatContainsThatDay() {
        val ledger = PortfolioFixtureA.ledger()

        assertEquals(
            listOf(CashFlow.OUT),
            PortfolioFlows
                .between(
                    ledger,
                    dec1.minusDays(1),
                    dec1,
                ).flows
                .filter { it.assetId == "sav-b" }
                .map { it.direction },
        )
        assertEquals(
            emptyList<PortfolioFlow>(),
            PortfolioFlows.between(ledger, dec1, dec1.plusDays(5)).flows.filter { it.assetId == "sav-b" },
        )
    }
}
