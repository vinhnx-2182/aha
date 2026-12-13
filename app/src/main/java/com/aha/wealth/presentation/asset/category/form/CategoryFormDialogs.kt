package com.aha.wealth.presentation.asset.category.form

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.domain.asset.AssetCategoryStatus

/** S9 in edit mode: the menu, its questions and the G3 restore button. */
class CategoryLifecycleActions(
    val onArchive: () -> Unit = {},
    val onRestore: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onConfirmArchive: () -> Unit = {},
    val onConfirmDelete: () -> Unit = {},
    val onDismissDialog: () -> Unit = {},
    val onRestoreArchived: () -> Unit = {},
    val onConfirmRecalculate: () -> Unit = {},
)

@Composable
internal fun CategoryFormMenu(
    state: CategoryFormUiState,
    actions: CategoryLifecycleActions,
) {
    var expanded by remember { mutableStateOf(false) }

    @Composable
    fun Item(
        label: Int,
        onClick: () -> Unit,
    ) = DropdownMenuItem(
        text = { Text(stringResource(label)) },
        onClick = {
            expanded = false
            onClick()
        },
    )

    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(painterResource(R.drawable.ic_more_vert), contentDescription = stringResource(R.string.more_options))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            when (state.status) {
                AssetCategoryStatus.ACTIVE -> Item(R.string.category_archive, actions.onArchive)
                AssetCategoryStatus.ARCHIVED -> Item(R.string.category_restore, actions.onRestore)
            }
            if (state.canDelete) Item(R.string.category_delete, actions.onDelete)
        }
    }
}

@Composable
internal fun CategoryArchivedBanner() {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.small,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(top = AhaSpace.sm, bottom = AhaSpace.lg)
                .semantics(mergeDescendants = true) {},
    ) {
        Text(
            text = stringResource(R.string.category_archived_banner),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = AhaSpace.md, vertical = AhaSpace.sm),
        )
    }
}

/** The questions name the group as stored ([storedName]), not as being typed. */
@Composable
internal fun CategoryFormDialogHost(
    dialog: CategoryFormDialog?,
    storedName: String,
    actions: CategoryLifecycleActions,
) {
    when (dialog) {
        null -> {
            Unit
        }

        CategoryFormDialog.ConfirmArchive -> {
            ConfirmDialog(
                title = stringResource(R.string.category_archive_confirm_title, storedName),
                text = stringResource(R.string.category_archive_confirm_text),
                confirmLabel = stringResource(R.string.category_archive),
                onConfirm = actions.onConfirmArchive,
                onDismiss = actions.onDismissDialog,
            )
        }

        CategoryFormDialog.ConfirmDelete -> {
            ConfirmDialog(
                title = stringResource(R.string.category_delete_confirm_title, storedName),
                text = null,
                confirmLabel = stringResource(R.string.category_delete),
                onConfirm = actions.onConfirmDelete,
                onDismiss = actions.onDismissDialog,
            )
        }

        is CategoryFormDialog.ConfirmRecalculate -> {
            RecalculateDialog(
                groupName = storedName,
                question = dialog,
                onConfirm = actions.onConfirmRecalculate,
                onDismiss = actions.onDismissDialog,
            )
        }

        is CategoryFormDialog.ArchiveBlocked -> {
            AlertDialog(
                onDismissRequest = actions.onDismissDialog,
                text = { Text(stringResource(R.string.category_archive_blocked, dialog.trackedCount)) },
                confirmButton = {
                    TextButton(onClick = actions.onDismissDialog) { Text(stringResource(R.string.action_understood)) }
                },
            )
        }
    }
}

@Composable
private fun ConfirmDialog(
    title: String,
    text: String?,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = text?.let { { Text(it) } },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
