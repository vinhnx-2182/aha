package com.aha.wealth.presentation.asset.category.manage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.core.designsystem.AhaTopAppBar
import com.aha.wealth.domain.asset.CategoryListItem
import com.aha.wealth.presentation.platform.list.ArchivedHeader
import com.aha.wealth.presentation.platform.list.DashedAddButton
import com.aha.wealth.presentation.platform.list.GroupedRow

@Composable
fun CategoryListRoute(
    onBack: () -> Unit,
    onAddCategory: () -> Unit,
    onOpenCategory: (categoryId: String) -> Unit,
    viewModel: CategoryListViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    CategoryListScreen(
        state = state,
        onBack = onBack,
        onAddCategory = onAddCategory,
        onOpenCategory = onOpenCategory,
        onToggleArchived = viewModel::toggleArchived,
    )
}

/** S8: the default groups, then the owner's, active first, the archived ones folded at the end. */
@Composable
fun CategoryListScreen(
    state: CategoryListUiState,
    onBack: () -> Unit,
    onAddCategory: () -> Unit,
    onOpenCategory: (categoryId: String) -> Unit,
    onToggleArchived: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0),
        topBar = { AhaTopAppBar(title = stringResource(R.string.category_list_title), onBack = onBack) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (!state.isLoading) CategoryList(state, onAddCategory, onOpenCategory, onToggleArchived)
        }
    }
}

@Composable
private fun CategoryList(
    state: CategoryListUiState,
    onAddCategory: () -> Unit,
    onOpenCategory: (categoryId: String) -> Unit,
    onToggleArchived: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding =
            PaddingValues(start = AhaSpace.screenPadding, end = AhaSpace.screenPadding, bottom = AhaSpace.lg),
    ) {
        item(key = INTRO_KEY) {
            Text(
                text = stringResource(R.string.category_list_intro),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = AhaSpace.md),
            )
        }
        if (state.defaults.isNotEmpty()) {
            item(key = DEFAULTS_HEADER_KEY) { SectionHeader(stringResource(R.string.category_list_defaults_title)) }
            categoryRows(state.defaults, onOpenCategory, showsMethod = false)
        }
        if (state.active.isNotEmpty()) {
            item(key = OWN_HEADER_KEY) { SectionHeader(stringResource(R.string.category_list_own_title)) }
            categoryRows(state.active, onOpenCategory)
        }
        item(key = ADD_BUTTON_KEY) {
            if (state.hasNoOwnGroup) {
                EmptyCategories(onAddCategory)
            } else {
                DashedAddButton(
                    text = stringResource(R.string.category_new),
                    onClick = onAddCategory,
                    modifier = Modifier.padding(vertical = AhaSpace.md),
                )
            }
        }
        if (state.archived.isNotEmpty()) {
            item(key = ARCHIVED_HEADER_KEY) {
                ArchivedHeader(
                    count = state.archived.size,
                    expanded = state.archivedExpanded,
                    onToggle = onToggleArchived,
                )
            }
            if (state.archivedExpanded) categoryRows(state.archived, onOpenCategory)
        }
    }
}

private fun LazyListScope.categoryRows(
    items: List<CategoryListItem>,
    onOpenCategory: (categoryId: String) -> Unit,
    showsMethod: Boolean = true,
) = itemsIndexed(items, key = { _, item -> item.category.id }) { index, item ->
    GroupedRow(index, items.size) {
        CategoryRow(item, showsMethod = showsMethod, onClick = { onOpenCategory(item.category.id) })
    }
}

@Composable
private fun EmptyCategories(onAddCategory: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = AhaSpace.xl, vertical = AhaSpace.xl),
        verticalArrangement = Arrangement.spacedBy(AhaSpace.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.category_list_empty_title),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.category_list_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Button(onClick = onAddCategory) { Text(stringResource(R.string.category_list_create)) }
    }
}

private const val INTRO_KEY = "intro"
private const val DEFAULTS_HEADER_KEY = "defaults-header"
private const val OWN_HEADER_KEY = "own-header"
private const val ADD_BUTTON_KEY = "add-button"
private const val ARCHIVED_HEADER_KEY = "archived-header"
