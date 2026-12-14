package com.aha.wealth.presentation.asset.detail

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.aha.wealth.core.navigation.AssetRoutes
import com.aha.wealth.domain.analytics.holding.HoldingProfitLoss
import com.aha.wealth.domain.analytics.holding.ObserveHoldingProfitLossUseCase
import com.aha.wealth.domain.asset.Asset
import com.aha.wealth.domain.asset.AssetCategoryStatus
import com.aha.wealth.domain.asset.AssetStatus
import com.aha.wealth.domain.asset.DeleteAssetUseCase
import com.aha.wealth.domain.asset.InMemoryAssetCategoryRepository
import com.aha.wealth.domain.asset.InMemoryAssetRepository
import com.aha.wealth.domain.asset.ObserveAssetDetailUseCase
import com.aha.wealth.domain.asset.ReopenAssetUseCase
import com.aha.wealth.domain.asset.StopTrackingAssetUseCase
import com.aha.wealth.domain.asset.Valuation
import com.aha.wealth.domain.asset.ValuationSource
import com.aha.wealth.domain.asset.customCategory
import com.aha.wealth.domain.asset.fixedAssetClock
import com.aha.wealth.domain.asset.storedAsset
import com.aha.wealth.domain.asset.testPlatform
import com.aha.wealth.domain.asset.testToday
import com.aha.wealth.domain.asset.testZone
import com.aha.wealth.domain.platform.InMemoryPlatformRepository
import com.aha.wealth.domain.platform.PlatformStatus
import com.aha.wealth.domain.portfolio.ObservePortfolioLedgerUseCase
import com.aha.wealth.domain.quickupdate.InMemoryQuickUpdateRepository
import com.aha.wealth.domain.transaction.InMemoryTransactionRepository
import com.aha.wealth.domain.transaction.TransactionType
import com.aha.wealth.domain.transaction.testTransaction
import com.aha.wealth.testing.MainDispatcherRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.math.BigDecimal

class AssetDetailViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val platforms =
        InMemoryPlatformRepository(listOf(testPlatform(), testPlatform("old", "Ngân hàng cũ", PlatformStatus.ARCHIVED)))

    private fun viewModel(
        assets: InMemoryAssetRepository,
        categories: InMemoryAssetCategoryRepository = InMemoryAssetCategoryRepository(),
        transactions: InMemoryTransactionRepository = InMemoryTransactionRepository(assets),
    ) = AssetDetailViewModel(
        SavedStateHandle(mapOf(AssetRoutes.ARG_ID to "fpt")),
        ObserveAssetDetailUseCase(assets, platforms, categories, transactions, fixedAssetClock, testZone),
        ObserveHoldingProfitLossUseCase(
            ObservePortfolioLedgerUseCase(
                categories,
                assets,
                transactions,
                InMemoryQuickUpdateRepository(assets),
                testZone,
                Dispatchers.Unconfined,
            ),
            fixedAssetClock,
            testZone,
            Dispatchers.Unconfined,
        ),
        StopTrackingAssetUseCase(assets, fixedAssetClock),
        ReopenAssetUseCase(assets, platforms, categories, fixedAssetClock),
        DeleteAssetUseCase(assets, transactions),
    )

    private fun valuation(id: String) =
        Valuation(id, "fpt", testToday, null, null, BigDecimal("5"), "VND", ValuationSource.MANUAL, 1L)

    private fun repository(
        vararg assets: Asset,
        valuations: List<Valuation> = listOf(valuation("v")),
    ) = InMemoryAssetRepository(assets.toList(), valuations)

    @Test
    fun stoppingAsksFirstThenStopsTheAsset() {
        val assets = repository(storedAsset("fpt", "FPT"))
        val viewModel = viewModel(assets)

        viewModel.requestStop()
        assertEquals(AssetDetailDialog.ConfirmStop, viewModel.dialog.value)

        viewModel.confirmStop()
        assertNull(viewModel.dialog.value)
        assertEquals(AssetStatus.STOPPED, assets.assets.single().status)
    }

    @Test
    fun dismissingTheQuestionKeepsTheAssetTracked() {
        val assets = repository(storedAsset("fpt", "FPT"))
        val viewModel = viewModel(assets)

        viewModel.requestStop()
        viewModel.dismissDialog()

        assertNull(viewModel.dialog.value)
        assertEquals(AssetStatus.TRACKED, assets.assets.single().status)
    }

    @Test
    fun reopeningTracksAStoppedAssetWithoutAsking() {
        val assets = repository(storedAsset("fpt", "FPT", status = AssetStatus.STOPPED))
        val viewModel = viewModel(assets)

        viewModel.reopen()

        assertNull(viewModel.dialog.value)
        assertEquals(AssetStatus.TRACKED, assets.assets.single().status)
    }

    @Test
    fun aRefusedReopenIsExplained() {
        val archived =
            viewModel(repository(storedAsset("fpt", "FPT", platformId = "old", status = AssetStatus.STOPPED)))
        archived.reopen()
        assertEquals(AssetDetailDialog.PlatformArchived("Ngân hàng cũ"), archived.dialog.value)

        val taken =
            viewModel(
                repository(
                    storedAsset("fpt", "FPT", status = AssetStatus.STOPPED),
                    storedAsset("fpt-2", "fpt"),
                    valuations = listOf(valuation("v"), valuation("w").copy(assetId = "fpt-2")),
                ),
            )
        taken.reopen()
        assertEquals(AssetDetailDialog.NameTaken, taken.dialog.value)
    }

    @Test
    fun deletingAsksFirstThenRemovesTheAsset() {
        val assets = repository(storedAsset("fpt", "FPT"))
        val viewModel = viewModel(assets)

        viewModel.requestDelete()
        assertEquals(AssetDetailDialog.ConfirmDelete, viewModel.dialog.value)

        viewModel.confirmDelete()
        assertNull(viewModel.dialog.value)
        assertEquals(emptyList<Asset>(), assets.assets)
    }

    @Test
    fun anAssetWithOneValuationAndATransactionIsNotDeleted() {
        val assets = repository(storedAsset("fpt", "FPT"))
        val bought = testTransaction(TransactionType.BUY, "9000000", quantity = "100", unitPrice = "90000")
        val viewModel = viewModel(assets, transactions = InMemoryTransactionRepository(assets, listOf(bought)))

        viewModel.requestDelete()
        viewModel.confirmDelete()

        assertEquals(1, assets.assets.size)
    }

    @Test
    fun anAssetWithTwoValuationsIsNotDeleted() {
        val assets = repository(storedAsset("fpt", "FPT"), valuations = listOf(valuation("a"), valuation("b")))
        val viewModel = viewModel(assets)

        viewModel.requestDelete()
        viewModel.confirmDelete()

        assertEquals(1, assets.assets.size)
    }

    @Test
    fun startsLoadingThenShowsTheAssetAndItsPlatform() =
        runTest {
            val assets =
                InMemoryAssetRepository(
                    listOf(storedAsset("fpt", "FPT")),
                    listOf(
                        Valuation(
                            "v",
                            "fpt",
                            testToday,
                            null,
                            null,
                            BigDecimal("5"),
                            "VND",
                            ValuationSource.MANUAL,
                            1L,
                        ),
                    ),
                )
            val viewModel = viewModel(assets)

            assertEquals(AssetDetailUiState.Loading, viewModel.uiState.value)
            viewModel.uiState.test {
                val loaded = awaitUntil { it is AssetDetailUiState.Loaded } as AssetDetailUiState.Loaded
                assertEquals("FPT", loaded.detail.asset.name)
                assertEquals("Vietcombank", loaded.detail.platformName)
            }
        }

    @Test
    fun theProfitFollowsAnEditedCostBasis() =
        runTest {
            val assets =
                InMemoryAssetRepository(
                    listOf(storedAsset("fpt", "FPT").copy(costBasis = BigDecimal("4"))),
                    listOf(valuation("v")),
                )
            val viewModel = viewModel(assets)

            viewModel.profitLoss.test {
                assertEquals(BigDecimal("1"), awaitUntilNotNull().unrealized)
                assets.update(assets.assets.single().copy(costBasis = BigDecimal("2")))
                assertEquals(BigDecimal("3"), awaitUntilNotNull().unrealized)
            }
        }

    @Test
    fun anAssetOutsideThePortfolioHasNoProfit() =
        runTest {
            val assets =
                InMemoryAssetRepository(
                    listOf(storedAsset("fpt", "FPT").copy(categoryId = "real_estate", costBasis = BigDecimal("4"))),
                    listOf(valuation("v")),
                )
            val viewModel = viewModel(assets)

            viewModel.uiState.test { awaitUntil { it is AssetDetailUiState.Loaded } }
            assertNull(viewModel.profitLoss.value)
        }

    private suspend fun ReceiveTurbine<HoldingProfitLoss?>.awaitUntilNotNull(): HoldingProfitLoss {
        while (true) {
            awaitItem()?.let { return it }
        }
    }

    @Test
    fun anUnknownIdIsMissing() =
        runTest {
            viewModel(InMemoryAssetRepository()).uiState.test {
                assertEquals(AssetDetailUiState.Missing, awaitUntil { it != AssetDetailUiState.Loading })
            }
        }

    private suspend fun ReceiveTurbine<AssetDetailUiState>.awaitUntil(
        predicate: (AssetDetailUiState) -> Boolean,
    ): AssetDetailUiState {
        while (true) {
            val item = awaitItem()
            if (predicate(item)) return item
        }
    }

    @Test
    fun aReopenRefusedByAnArchivedGroupNamesTheGroup() {
        val crypto = customCategory("c1", "Crypto", status = AssetCategoryStatus.ARCHIVED)
        val assets = repository(storedAsset("fpt", "FPT", status = AssetStatus.STOPPED).copy(categoryId = "c1"))
        val viewModel = viewModel(assets, InMemoryAssetCategoryRepository(listOf(crypto)))

        viewModel.reopen()

        assertEquals(AssetDetailDialog.CategoryArchived("Crypto"), viewModel.dialog.value)
        assertEquals(AssetStatus.STOPPED, assets.assets.single().status)
    }
}
