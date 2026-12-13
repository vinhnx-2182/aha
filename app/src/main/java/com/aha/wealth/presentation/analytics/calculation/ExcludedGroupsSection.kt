package com.aha.wealth.presentation.analytics.calculation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.AhaRadius
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.domain.analytics.ExcludedGroup
import com.aha.wealth.presentation.asset.label

/**
 * S-203's "Không tính vào danh mục" (DS5): the groups switched off, how many assets each holds, and where to change
 * it. The whole card opens the group list.
 */
@Composable
internal fun ExcludedGroupsSection(
    groups: List<ExcludedGroup>,
    onOpenCategories: () -> Unit,
) {
    val named = groups.map { stringResource(R.string.calc_excluded_group, it.category.label(), it.assetCount) }
    Surface(
        onClick = onOpenCategories,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(AhaRadius.card),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(AhaSpace.cardPadding), verticalArrangement = Arrangement.spacedBy(AhaSpace.xs)) {
            Text(
                stringResource(R.string.calc_excluded_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                stringResource(R.string.calc_excluded_body, named.joinToString(", ")),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
