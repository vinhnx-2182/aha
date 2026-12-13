package com.aha.wealth.domain.asset

data class CategoryInput(
    val name: String,
    val defaultMethod: ValuationMethod,
    /** F-013: S9's "Tính vào phần đầu tư", on for a new group. */
    val countsAsInvestment: Boolean = true,
)

sealed interface CategoryResult {
    data class Saved(
        val id: String,
    ) : CategoryResult

    data class Invalid(
        val error: CategoryError,
    ) : CategoryResult
}

sealed interface CategoryError {
    data object NameEmpty : CategoryError

    data object NameTooLong : CategoryError

    /** G2: a default group or an active custom group already has this name. */
    data object NameTaken : CategoryError

    /** G3: an archived group has this name; the screen offers to restore it. */
    data class NameArchived(
        val id: String,
        val name: String,
    ) : CategoryError

    data object NotFound : CategoryError
}

internal fun AssetCategory.asNameConflict(): CategoryError =
    if (!isDefault && status == AssetCategoryStatus.ARCHIVED) {
        CategoryError.NameArchived(id, name.orEmpty())
    } else {
        CategoryError.NameTaken
    }
