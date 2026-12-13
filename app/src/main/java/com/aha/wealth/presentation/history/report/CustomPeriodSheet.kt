package com.aha.wealth.presentation.history.report

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.aha.wealth.core.designsystem.AhaRadius
import com.aha.wealth.presentation.asset.form.ValuationDatePicker
import java.time.LocalDate

private enum class Picking { FROM, TO }

/** S-204: the bottom sheet; a tap on a field opens the date picker, which can not go past today or the other field. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomPeriodSheet(
    draft: CustomPeriodDraft,
    onFromChange: (LocalDate) -> Unit,
    onToChange: (LocalDate) -> Unit,
    onApply: () -> Unit,
    onDismiss: () -> Unit,
) {
    var picking by remember { mutableStateOf<Picking?>(null) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = AhaRadius.bottomSheet, topEnd = AhaRadius.bottomSheet),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        CustomPeriodContent(
            draft,
            CustomPeriodActions(
                onPickFrom = { picking = Picking.FROM },
                onPickTo = { picking = Picking.TO },
                onApply = onApply,
                onCancel = onDismiss,
            ),
        )
    }
    // The picker takes the latest day a field may have as its "today": the end for the start, today for the end.
    when (picking) {
        Picking.FROM -> ValuationDatePicker(draft.from, draft.to, onFromChange) { picking = null }
        Picking.TO -> ValuationDatePicker(draft.to, draft.today, onToChange) { picking = null }
        null -> Unit
    }
}
