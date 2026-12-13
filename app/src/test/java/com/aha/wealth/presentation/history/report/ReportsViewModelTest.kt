package com.aha.wealth.presentation.history.report

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.aha.wealth.domain.analytics.ObserveGainUseCase
import com.aha.wealth.domain.analytics.ObserveUpdateDaysUseCase
import com.aha.wealth.domain.asset.InMemoryAssetCategoryRepository
import com.aha.wealth.domain.asset.InMemoryAssetRepository
import com.aha.wealth.domain.asset.ObserveAssetsUseCase
import com.aha.wealth.domain.asset.fixedAssetClock
import com.aha.wealth.domain.asset.testPlatform
import com.aha.wealth.domain.asset.testToday
import com.aha.wealth.domain.asset.testZone
import com.aha.wealth.domain.platform.InMemoryPlatformRepository
import com.aha.wealth.domain.portfolio.ObservePortfolioLedgerUseCase
import com.aha.wealth.domain.quickupdate.InMemoryQuickUpdateRepository
import com.aha.wealth.domain.report.ObserveCashFlowReportUseCase
import com.aha.wealth.domain.report.ObserveCostValueReportUseCase
import com.aha.wealth.domain.report.ReportPeriod
import com.aha.wealth.domain.report.ReportSampleTransactions
import com.aha.wealth.domain.transaction.InMemoryTransactionRepository
import com.aha.wealth.domain.transaction.ObserveTransactionsUseCase
import com.aha.wealth.domain.transaction.TransactionStatus
import com.aha.wealth.domain.transaction.sampleAssets
import com.aha.wealth.domain.transaction.sampleValuation
import com.aha.wealth.domain.transaction.sampleValuations
import com.aha.wealth.testing.MainDispatcherRule
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.math.BigDecimal

class ReportsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(StandardTestDispatcher())

    private val assets = InMemoryAssetRepository(sampleAssets, sampleValuations)
    private val transactions = InMemoryTransactionRepository(assets, ReportSampleTransactions.all)

    private fun viewModel(): ReportsViewModel {
        val dispatcher = mainDispatcherRule.dispatcher
        val quickUpdates = InMemoryQuickUpdateRepository(assets)
        val observeTransactions =
            ObserveTransactionsUseCase(
                transactions,
                assets,
                InMemoryPlatformRepository(listOf(testPlatform("tcbs", "TCBS"), testPlatform())),
                InMemoryAssetCategoryRepository(),
                fixedAssetClock,
                testZone,
                dispatcher,
            )
        val observeAssets =
            ObserveAssetsUseCase(
                assets,
                InMemoryPlatformRepository(listOf(testPlatform("tcbs", "TCBS"), testPlatform())),
                InMemoryAssetCategoryRepository(),
                fixedAssetClock,
                testZone,
            )
        val ledger =
            ObservePortfolioLedgerUseCase(
                InMemoryAssetCategoryRepository(),
                assets,
                transactions,
                quickUpdates,
                testZone,
                dispatcher,
            )
        return ReportsViewModel(
            SavedStateHandle(),
            ObserveGainUseCase(ledger, fixedAssetClock, testZone, dispatcher),
            ObserveUpdateDaysUseCase(quickUpdates),
            ObserveCashFlowReportUseCase(ledger, fixedAssetClock, testZone, dispatcher),
            ObserveCostValueReportUseCase(observeAssets, dispatcher),
            fixedAssetClock,
            testZone,
        )
    }

    @Test
    fun itOpensOnSixMonths() =
        runTest(mainDispatcherRule.dispatcher) {
            viewModel().uiState.test {
                assertNull(awaitItem().cashFlow)
                val state = awaitItem()
                assertEquals(BigDecimal("10000000"), state.costValue!!.total!!.gain)
                val report = state.cashFlow!!
                assertEquals(ReportPeriod.SIX_MONTHS, report.period)
                assertEquals(6, report.months.size)
                assertEquals(BigDecimal("59013500"), report.deposits)
            }
        }

    @Test
    fun changingThePeriodReportsTwelveMonths() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = viewModel()
            viewModel.uiState.test {
                skipItems(2)

                viewModel.onPeriodChange(ReportPeriod.TWELVE_MONTHS)

                val report = awaitItem().cashFlow!!
                assertEquals(ReportPeriod.TWELVE_MONTHS, report.period)
                assertEquals(12, report.months.size)
            }
        }

    @Test
    fun aNewValueChangesTheGain() =
        runTest(mainDispatcherRule.dispatcher) {
            viewModel().uiState.test {
                skipItems(2)

                assets.addValuation(sampleValuation("fund-b", "40000000", date = testToday).copy(id = "v-new"), null)

                assertEquals(BigDecimal("0"), awaitItem().costValue!!.total!!.gain)
            }
        }

    @Test
    fun cancelingATransactionChangesTheNumbers() =
        runTest(mainDispatcherRule.dispatcher) {
            viewModel().uiState.test {
                skipItems(2)

                transactions.update(
                    ReportSampleTransactions.buy.copy(status = TransactionStatus.CANCELED, canceledAt = 2L),
                    assetCostBasis = BigDecimal("80000000"),
                )

                assertEquals(BigDecimal("50000000"), awaitItem().cashFlow!!.deposits)
            }
        }
}
