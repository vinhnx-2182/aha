package com.aha.wealth.presentation.asset.category.manage

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.AhaSize
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.domain.asset.CategoryListItem
import com.aha.wealth.presentation.asset.categoryColor
import com.aha.wealth.presentation.asset.label
import com.aha.wealth.presentation.asset.labelRes

/** S8: one group with how many assets it holds, its valuation method (own groups) and the F-101 portfolio switch. */
@Composable
internal fun CategoryRow(
    item: CategoryListItem,
    showsMethod: Boolean,
    onClick: () -> Unit,
) {
    val category = item.category
    val invests =
        stringResource(
            if (category.countsAsInvestment) R.string.category_list_invest_on else R.string.category_list_invest_off,
        )
    ListItem(
        modifier = Modifier.clickable(onClick = onClick).semantics(mergeDescendants = true) {},
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = {
            Box(Modifier.size(AhaSize.iconSm / 2).background(categoryColor(category.id), CircleShape))
        },
        headlineContent = { Text(category.label()) },
        supportingContent = {
            Text(
                if (showsMethod) {
                    stringResource(
                        R.string.category_list_summary_own,
                        item.trackedCount,
                        stringResource(category.defaultMethod.labelRes),
                        invests,
                    )
                } else {
                    stringResource(R.string.category_list_summary, item.trackedCount, invests)
                },
            )
        },
    )
}

@Composable
internal fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = AhaSpace.lg, bottom = AhaSpace.sm).semantics { heading() },
    )
}
