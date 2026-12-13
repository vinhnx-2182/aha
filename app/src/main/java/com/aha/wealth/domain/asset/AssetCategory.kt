package com.aha.wealth.domain.asset

import com.aha.wealth.domain.stale.DefaultStaleThresholds

enum class AssetCategoryStatus { ACTIVE, ARCHIVED }

/**
 * An asset group. The nine default groups take their units from [DefaultAssetCategories]; a group the owner
 * creates offers both valuation methods with the unit "đơn vị", like "Tài sản khác" (F-004).
 */
data class AssetCategory(
    val id: String,
    val defaultMethod: ValuationMethod,
    val units: List<AssetUnit>,
    val isDefault: Boolean = true,
    val name: String? = null,
    val status: AssetCategoryStatus = AssetCategoryStatus.ACTIVE,
    val sortOrder: Int = 0,
    val archivedAt: Long? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    /** F-008: days the current valuation may age before the group's assets read as stale. */
    val staleAfterDays: Int = DefaultStaleThresholds.of(id),
    /** F-013 T5, F-101 PS1: whether the group is in the portfolio; cash and real estate are not, the rest are. */
    val countsAsInvestment: Boolean = id != CASH_ID && id != REAL_ESTATE_ID,
) {
    fun allows(method: ValuationMethod): Boolean = method == ValuationMethod.TOTAL_VALUE || units.isNotEmpty()

    companion object {
        const val CASH_ID = "cash"
        const val REAL_ESTATE_ID = "real_estate"

        val CUSTOM_UNITS = listOf(AssetUnit.UNIT)

        /** A group id with no row, which the foreign key rules out; it sorts last and reads as "Tài sản khác". */
        fun unknown(id: String) = AssetCategory(id, ValuationMethod.TOTAL_VALUE, emptyList(), sortOrder = Int.MAX_VALUE)
    }
}

object DefaultAssetCategories {
    val all: List<AssetCategory> =
        listOf(
            AssetCategory("cash", ValuationMethod.TOTAL_VALUE, emptyList(), sortOrder = 1),
            AssetCategory("deposit", ValuationMethod.TOTAL_VALUE, emptyList(), sortOrder = 2),
            AssetCategory(
                "gold",
                ValuationMethod.QUANTITY_PRICE,
                listOf(AssetUnit.CHI, AssetUnit.LUONG, AssetUnit.GRAM),
                sortOrder = 3,
            ),
            AssetCategory("stock", ValuationMethod.QUANTITY_PRICE, listOf(AssetUnit.SHARE), sortOrder = 4),
            AssetCategory("etf", ValuationMethod.QUANTITY_PRICE, listOf(AssetUnit.FUND_CERT), sortOrder = 5),
            AssetCategory("fund", ValuationMethod.TOTAL_VALUE, listOf(AssetUnit.FUND_CERT), sortOrder = 6),
            AssetCategory("bond", ValuationMethod.QUANTITY_PRICE, listOf(AssetUnit.BOND), sortOrder = 7),
            AssetCategory("real_estate", ValuationMethod.TOTAL_VALUE, emptyList(), sortOrder = 8),
            AssetCategory("other", ValuationMethod.TOTAL_VALUE, listOf(AssetUnit.UNIT), sortOrder = 9),
        )

    fun byId(id: String): AssetCategory? = all.firstOrNull { it.id == id }
}
