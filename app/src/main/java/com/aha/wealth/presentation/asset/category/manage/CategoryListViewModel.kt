package com.aha.wealth.presentation.asset.category.manage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aha.wealth.domain.asset.CategoryListItem
import com.aha.wealth.domain.asset.ObserveCategoriesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import javax.inject.Inject

data class CategoryListUiState(
    val isLoading: Boolean = true,
    /** F-101: the nine default groups, shown above the owner's. */
    val defaults: List<CategoryListItem> = emptyList(),
    val active: List<CategoryListItem> = emptyList(),
    val archived: List<CategoryListItem> = emptyList(),
    val archivedExpanded: Boolean = false,
) {
    /** No group of the owner's yet, so the list invites to make one. */
    val hasNoOwnGroup: Boolean get() = active.isEmpty() && archived.isEmpty()
}

/** S8: the default groups and the owner's. */
@HiltViewModel
class CategoryListViewModel @Inject constructor(
    observeCategories: ObserveCategoriesUseCase,
) : ViewModel() {
    private val archivedExpanded = MutableStateFlow(false)

    val uiState: StateFlow<CategoryListUiState> =
        combine(observeCategories(), archivedExpanded) { groups, expanded ->
            CategoryListUiState(
                isLoading = false,
                defaults = groups.defaults,
                active = groups.active,
                archived = groups.archived,
                archivedExpanded = expanded,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CategoryListUiState())

    fun toggleArchived() = archivedExpanded.update { !it }
}
