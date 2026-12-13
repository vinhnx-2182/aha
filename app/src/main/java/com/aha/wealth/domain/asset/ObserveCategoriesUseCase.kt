package com.aha.wealth.domain.asset

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

data class CategoryListItem(
    val category: AssetCategory,
    /** Assets still tracked in the group; stopped ones are not counted (S8). */
    val trackedCount: Int,
)

data class CategoryGroups(
    val active: List<CategoryListItem>,
    val archived: List<CategoryListItem>,
    /** F-101: the nine default groups by sort order, for S8's "Nhóm có sẵn". */
    val defaults: List<CategoryListItem> = emptyList(),
)

/** S8: the nine default groups and the owner's own, split by status. */
class ObserveCategoriesUseCase @Inject constructor(
    private val categories: AssetCategoryRepository,
    private val assets: AssetRepository,
) {
    operator fun invoke(): Flow<CategoryGroups> =
        combine(categories.observeAll(), assets.observeAll()) { all, held ->
            val tracked =
                held
                    .filter { it.asset.status == AssetStatus.TRACKED }
                    .groupingBy { it.asset.categoryId }
                    .eachCount()
            val (defaults, own) =
                all
                    .sortedBy { it.sortOrder }
                    .map { CategoryListItem(it, tracked[it.id] ?: 0) }
                    .partition { it.category.isDefault }
            val (active, archived) = own.partition { it.category.status == AssetCategoryStatus.ACTIVE }
            CategoryGroups(active, archived, defaults)
        }
}
