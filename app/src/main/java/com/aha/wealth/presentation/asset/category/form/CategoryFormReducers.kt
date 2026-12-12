package com.aha.wealth.presentation.asset.category.form

import com.aha.wealth.domain.asset.CategoryActionResult
import com.aha.wealth.domain.asset.CategoryError

/** What a failed save does to the form: a vanished group leaves it, any other error shows at the name. */
internal fun CategoryFormUiState.afterError(error: CategoryError) =
    when (error) {
        CategoryError.NotFound, CategoryError.NotEditable -> copy(isSaving = false, exitRequested = true)
        else -> copy(isSaving = false, nameError = error)
    }

/** What an archive, restore or delete does to the form; [onDone] is the change for a success. */
internal fun CategoryFormUiState.after(
    result: CategoryActionResult,
    onDone: CategoryFormUiState.() -> CategoryFormUiState,
): CategoryFormUiState =
    when (result) {
        CategoryActionResult.Done -> onDone()
        is CategoryActionResult.TrackedAssetsRemain -> copy(dialog = CategoryFormDialog.ArchiveBlocked(result.count))
        CategoryActionResult.HasAssetHistory -> copy(dialog = null, canDelete = false)
        CategoryActionResult.NotFound, CategoryActionResult.NotEditable -> copy(dialog = null, exitRequested = true)
    }
