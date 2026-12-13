package com.aha.wealth.domain.asset

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class ObserveCategoriesUseCaseTest {
    private fun asset(
        id: String,
        categoryId: String,
        status: AssetStatus = AssetStatus.TRACKED,
    ) = storedAsset(id, id, status = status).copy(categoryId = categoryId)

    private fun valueOf(assetId: String) =
        Valuation("$assetId-v", assetId, testToday, null, null, BigDecimal.TEN, "VND", ValuationSource.MANUAL, 1L)

    private suspend fun groupsOf(
        categories: List<AssetCategory>,
        vararg assets: Asset,
    ): CategoryGroups {
        val assetRepository = InMemoryAssetRepository(assets.toList(), assets.map { valueOf(it.id) })
        return ObserveCategoriesUseCase(InMemoryAssetCategoryRepository(categories), assetRepository)().first()
    }

    @Test
    fun onlyTheOwnersGroupsAreListedInTheirOrderSplitByStatus() =
        runTest {
            val groups =
                groupsOf(
                    DefaultAssetCategories.all +
                        listOf(
                            customCategory("c2", "Bảo hiểm", sortOrder = 101),
                            customCategory("c1", "Tiền điện tử", sortOrder = 100),
                            customCategory("c3", "Xe", status = AssetCategoryStatus.ARCHIVED, sortOrder = 102),
                        ),
                )

            assertEquals(listOf("c1", "c2"), groups.active.map { it.category.id })
            assertEquals(listOf("c3"), groups.archived.map { it.category.id })
        }

    @Test
    fun eachGroupCountsItsTrackedAssetsOnly() =
        runTest {
            val groups =
                groupsOf(
                    DefaultAssetCategories.all + customCategory("c1", "Tiền điện tử"),
                    asset("btc", "c1"),
                    asset("eth", "c1", AssetStatus.STOPPED),
                    asset("fpt", "stock"),
                )

            assertEquals(listOf(1), groups.active.map { it.trackedCount })
        }

    @Test
    fun noOwnGroupGivesTwoEmptyLists() =
        runTest {
            val groups = groupsOf(DefaultAssetCategories.all, asset("fpt", "stock"))

            assertEquals(emptyList<CategoryListItem>(), groups.active)
            assertEquals(emptyList<CategoryListItem>(), groups.archived)
        }

    @Test
    fun theNineDefaultGroupsComeInTheirOrderWithTheirTrackedAssetsAndInvestmentFlag() =
        runTest {
            val groups =
                groupsOf(
                    DefaultAssetCategories.all.reversed() + customCategory("c1", "Tiền điện tử"),
                    asset("fpt", "stock"),
                    asset("abc", "stock"),
                    asset("old", "stock", AssetStatus.STOPPED),
                    asset("flat", "real_estate"),
                )

            assertEquals(DefaultAssetCategories.all.map { it.id }, groups.defaults.map { it.category.id })
            assertEquals(
                listOf(0, 0, 0, 2, 0, 0, 0, 1, 0),
                groups.defaults.map { it.trackedCount },
            )
            assertEquals(
                listOf(false, true, true, true, true, true, true, false, true),
                groups.defaults.map { it.category.countsAsInvestment },
            )
        }
}
