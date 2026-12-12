package com.aha.wealth.presentation.asset.category.form

import com.aha.wealth.domain.asset.AssetCategoryStatus
import com.aha.wealth.domain.asset.CategoryError
import com.aha.wealth.domain.asset.ValuationMethod
import com.aha.wealth.domain.platform.PlatformValidation
import java.math.BigDecimal

data class CategoryFormUiState(
    val name: String = "",
    val method: ValuationMethod = ValuationMethod.TOTAL_VALUE,
    val initialName: String = "",
    val initialMethod: ValuationMethod = ValuationMethod.TOTAL_VALUE,
    /** F-013: "Tính vào phần đầu tư", on for a new group. */
    val countsAsInvestment: Boolean = true,
    val initialCountsAsInvestment: Boolean = true,
    val nameError: CategoryError? = null,
    /** After the first save attempt, errors follow the typing (S9). */
    val attempted: Boolean = false,
    val isEditing: Boolean = false,
    /** F-101: a default group opens with its name and method read-only; only the switch changes. */
    val isDefault: Boolean = false,
    val categoryId: String? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val showDiscardDialog: Boolean = false,
    val savedCategoryId: String? = null,
    val exitRequested: Boolean = false,
    val status: AssetCategoryStatus = AssetCategoryStatus.ACTIVE,
    /** G7: only a group that never held an asset offers "Xoá". */
    val canDelete: Boolean = false,
    val dialog: CategoryFormDialog? = null,
) {
    val nameCount: Int get() = PlatformValidation.charCount(name)
    val hasChanges: Boolean
        get() = name != initialName || method != initialMethod || countsAsInvestment != initialCountsAsInvestment
}

sealed interface CategoryFormDialog {
    data object ConfirmArchive : CategoryFormDialog

    data object ConfirmDelete : CategoryFormDialog

    /**
     * S-207 (F-101): the switch changed on a group that holds assets; saving it recalculates every period. The count
     * and total are those of the tracked assets, and may be 0 when only stopped ones remain.
     */
    data class ConfirmRecalculate(
        val trackedCount: Int,
        val trackedTotal: BigDecimal,
        val turningOn: Boolean,
    ) : CategoryFormDialog

    /** G5: tracked assets keep the group from being archived. */
    data class ArchiveBlocked(
        val trackedCount: Int,
    ) : CategoryFormDialog
}
