package com.aha.wealth.presentation.asset.category.manage

import com.aha.wealth.domain.asset.AssetCategoryStatus
import com.aha.wealth.domain.asset.DefaultAssetCategories
import com.aha.wealth.domain.asset.InMemoryAssetCategoryRepository
import com.aha.wealth.domain.asset.InMemoryAssetRepository
import com.aha.wealth.domain.asset.ObserveCategoriesUseCase
import com.aha.wealth.domain.asset.customCategory
import com.aha.wealth.testing.MainDispatcherRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CategoryListViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun viewModel(vararg custom: com.aha.wealth.domain.asset.AssetCategory) =
        CategoryListViewModel(
            ObserveCategoriesUseCase(
                InMemoryAssetCategoryRepository(DefaultAssetCategories.all + custom),
                InMemoryAssetRepository(),
            ),
        )

    @Test
    fun theGroupsArriveSplitByStatusWithTheArchivedOnesFolded() =
        runTest {
            val viewModel =
                viewModel(
                    customCategory("c1", "Tiền điện tử"),
                    customCategory("c2", "Xe", status = AssetCategoryStatus.ARCHIVED, sortOrder = 101),
                )
            viewModel.uiState.launchIn(backgroundScope)

            val state = viewModel.uiState.first { !it.isLoading }

            assertEquals(listOf("c1"), state.active.map { it.category.id })
            assertEquals(listOf("c2"), state.archived.map { it.category.id })
            assertFalse(state.archivedExpanded)
            assertFalse(state.hasNoOwnGroup)
        }

    @Test
    fun noOwnGroupIsTheEmptyState() =
        runTest {
            val viewModel = viewModel()
            viewModel.uiState.launchIn(backgroundScope)

            val state = viewModel.uiState.first { !it.isLoading }
            assertTrue(state.hasNoOwnGroup)
            assertEquals(9, state.defaults.size)
        }

    @Test
    fun theArchivedSectionOpensAndFoldsAgain() =
        runTest {
            val viewModel = viewModel(customCategory("c2", "Xe", status = AssetCategoryStatus.ARCHIVED))
            viewModel.uiState.launchIn(backgroundScope)
            viewModel.uiState.first { !it.isLoading }

            viewModel.toggleArchived()
            assertTrue(viewModel.uiState.first { !it.isLoading }.archivedExpanded)

            viewModel.toggleArchived()
            assertFalse(viewModel.uiState.first { !it.isLoading }.archivedExpanded)
        }
}
