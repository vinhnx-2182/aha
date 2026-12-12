package com.aha.wealth.presentation.asset.category.form

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aha.wealth.core.common.NameNormalizer
import com.aha.wealth.core.navigation.CategoryRoutes
import com.aha.wealth.domain.asset.AssetCategoryRepository
import com.aha.wealth.domain.asset.AssetCategoryStatus
import com.aha.wealth.domain.asset.AssetRepository
import com.aha.wealth.domain.asset.AssetStatus
import com.aha.wealth.domain.asset.CategoryActionResult
import com.aha.wealth.domain.asset.CategoryError
import com.aha.wealth.domain.asset.CategoryInput
import com.aha.wealth.domain.asset.CategoryResult
import com.aha.wealth.domain.asset.CategoryValidation
import com.aha.wealth.domain.asset.CreateCategoryUseCase
import com.aha.wealth.domain.asset.UpdateCategoryUseCase
import com.aha.wealth.domain.asset.ValuationMethod
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal
import javax.inject.Inject

/** S9: adds a custom group (F-004 G1–G3) or edits one (G4). */
@HiltViewModel
class CategoryFormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val createCategory: CreateCategoryUseCase,
    private val updateCategory: UpdateCategoryUseCase,
    private val lifecycle: CategoryLifecycle,
    private val repository: AssetCategoryRepository,
    private val assets: AssetRepository,
) : ViewModel() {
    private val editingId: String? = savedStateHandle[CategoryRoutes.ARG_ID]
    private val state =
        MutableStateFlow(CategoryFormUiState(isEditing = editingId != null, isLoading = editingId != null))
    val uiState: StateFlow<CategoryFormUiState> = state.asStateFlow()

    init {
        editingId?.let { id -> viewModelScope.launch { load(id) } }
    }

    /** A default group opens for its switch alone (F-101); a group that does not exist leaves the form. */
    private suspend fun load(id: String) {
        val category = repository.get(id)
        val canDelete = category != null && !category.isDefault && repository.assetCount(id) == 0
        state.update {
            if (category == null) {
                it.copy(isLoading = false, exitRequested = true)
            } else {
                val name = category.name.orEmpty()
                it.copy(
                    isLoading = false,
                    isDefault = category.isDefault,
                    categoryId = id,
                    name = name,
                    method = category.defaultMethod,
                    initialName = name,
                    initialMethod = category.defaultMethod,
                    countsAsInvestment = category.countsAsInvestment,
                    initialCountsAsInvestment = category.countsAsInvestment,
                    status = category.status,
                    canDelete = canDelete,
                )
            }
        }
    }

    /** After the first attempt the length rules follow the typing; a name clash waits for the next save. */
    fun onNameChange(name: String) =
        state.update {
            it.copy(
                name = name,
                nameError = if (it.attempted) CategoryValidation.nameError(NameNormalizer.displayName(name)) else null,
            )
        }

    fun onMethodChange(method: ValuationMethod) = state.update { it.copy(method = method) }

    fun onCountsAsInvestmentChange(on: Boolean) = state.update { it.copy(countsAsInvestment = on) }

    fun save() {
        val current = state.value
        if (current.isSaving || current.isLoading) return
        state.update { it.copy(isSaving = true, attempted = true) }
        viewModelScope.launch {
            val question = recalculateQuestion(current)
            if (question == null) store(current) else state.update { it.copy(isSaving = false, dialog = question) }
        }
    }

    /** S-207: "Bật / Tắt và tính lại" stores the switch the owner gestured. */
    fun confirmRecalculate() {
        val current = state.value
        state.update { it.copy(dialog = null, isSaving = true) }
        viewModelScope.launch { store(current) }
    }

    private suspend fun store(current: CategoryFormUiState) {
        val input = CategoryInput(current.name, current.method, current.countsAsInvestment)
        val result = editingId?.let { updateCategory(it, input) } ?: createCategory(input)
        state.update {
            when (result) {
                is CategoryResult.Saved -> it.copy(isSaving = false, savedCategoryId = result.id)
                is CategoryResult.Invalid -> it.afterError(result.error)
            }
        }
    }

    /** S-207: asked only when the switch changed on a group that holds, or once held, an asset (stopped included). */
    private suspend fun recalculateQuestion(current: CategoryFormUiState): CategoryFormDialog.ConfirmRecalculate? {
        val id = editingId ?: return null
        if (current.countsAsInvestment == current.initialCountsAsInvestment ||
            repository.assetCount(id) == 0
        ) {
            return null
        }
        val tracked =
            assets
                .observeAll()
                .first()
                .filter { it.asset.categoryId == id && it.asset.status == AssetStatus.TRACKED }
        return CategoryFormDialog.ConfirmRecalculate(
            tracked.size,
            tracked.fold(BigDecimal.ZERO) { sum, item -> sum + item.current.value },
            current.countsAsInvestment,
        )
    }

    private fun CategoryFormUiState.afterError(error: CategoryError) =
        when (error) {
            CategoryError.NotFound, CategoryError.NotEditable -> copy(isSaving = false, exitRequested = true)
            else -> copy(isSaving = false, nameError = error)
        }

    /** G5 is checked before asking, so a blocked archive explains itself instead of asking. */
    fun requestArchive() {
        val id = editingId ?: return
        viewModelScope.launch {
            val tracked = repository.trackedAssetCount(id)
            val dialog =
                if (tracked >
                    0
                ) {
                    CategoryFormDialog.ArchiveBlocked(tracked)
                } else {
                    CategoryFormDialog.ConfirmArchive
                }
            state.update { it.copy(dialog = dialog) }
        }
    }

    fun confirmArchive() = act(lifecycle.archive::invoke) { copy(dialog = null, exitRequested = true) }

    fun restore() = act(lifecycle.restore::invoke) { copy(status = AssetCategoryStatus.ACTIVE) }

    fun requestDelete() = state.update { it.copy(dialog = CategoryFormDialog.ConfirmDelete) }

    fun confirmDelete() = act(lifecycle.delete::invoke) { copy(dialog = null, exitRequested = true) }

    fun dismissDialog() = state.update { it.copy(dialog = null) }

    /** G3: brings the archived namesake back and goes on as if it had just been saved. */
    fun restoreArchived() {
        val archived = state.value.nameError as? CategoryError.NameArchived ?: return
        viewModelScope.launch {
            val result = lifecycle.restore(archived.id)
            state.update {
                if (result == CategoryActionResult.Done) {
                    it.copy(savedCategoryId = archived.id)
                } else {
                    it.copy(nameError = null)
                }
            }
        }
    }

    private fun act(
        action: suspend (String) -> CategoryActionResult,
        onDone: CategoryFormUiState.() -> CategoryFormUiState,
    ) {
        val id = editingId ?: return
        viewModelScope.launch {
            val result = action(id)
            state.update {
                when (result) {
                    CategoryActionResult.Done -> {
                        it.onDone()
                    }

                    is CategoryActionResult.TrackedAssetsRemain -> {
                        it.copy(
                            dialog = CategoryFormDialog.ArchiveBlocked(result.count),
                        )
                    }

                    CategoryActionResult.HasAssetHistory -> {
                        it.copy(dialog = null, canDelete = false)
                    }

                    CategoryActionResult.NotFound, CategoryActionResult.NotEditable -> {
                        it.copy(
                            dialog = null,
                            exitRequested = true,
                        )
                    }
                }
            }
        }
    }

    fun requestExit() =
        state.update { if (it.hasChanges) it.copy(showDiscardDialog = true) else it.copy(exitRequested = true) }

    fun confirmDiscard() = state.update { it.copy(showDiscardDialog = false, exitRequested = true) }

    fun dismissDiscard() = state.update { it.copy(showDiscardDialog = false) }
}
