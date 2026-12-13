package com.aha.wealth.presentation.history.report

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.rememberMoneyFormatter
import com.aha.wealth.domain.analytics.AffectedMetric
import com.aha.wealth.domain.analytics.DataStatus
import com.aha.wealth.domain.analytics.DataStatusRules
import com.aha.wealth.presentation.asset.AssetFormat
import com.aha.wealth.presentation.asset.label

/** DS7: a warning is the stale share; the rest is information. [onClick] is null for an item that opens nothing. */
internal enum class ItemLevel(
    @param:DrawableRes val icon: Int,
) {
    WARNING(R.drawable.ic_warning),
    INFO(R.drawable.ic_info),
    EXCLUDED(R.drawable.ic_close),
}

internal class DataStatusItem(
    val level: ItemLevel,
    val title: String,
    val detail: String,
    val onClick: (() -> Unit)?,
)

/** The items of S-202's "Độ tin cậy của số liệu" in the order of DS7; none when the data has nothing to say. */
@Composable
internal fun dataStatusItems(
    status: DataStatus,
    onOpenCalculation: (() -> Unit)?,
    onOpenCategories: () -> Unit,
): List<DataStatusItem> =
    listOfNotNull(
        staleItem(status, onOpenCalculation),
        startedItem(status, onOpenCalculation),
        withoutCostItem(status),
        excludedItem(status, onOpenCategories),
    )

@Composable
private fun affects(metrics: List<AffectedMetric>): String =
    metrics
        .map {
            stringResource(
                when (it) {
                    AffectedMetric.GAIN -> R.string.data_status_metric_gain
                    AffectedMetric.COST_TABLE -> R.string.data_status_metric_cost_table
                },
            )
        }.joinToString(", ")

/** DS2: the end of the period says "{x}% giá trị đang là số liệu cũ", with the start as a clause; the start alone says so itself. */
@Composable
private fun staleItem(
    status: DataStatus,
    onClick: (() -> Unit)?,
): DataStatusItem? {
    val end = status.staleAtEnd
    val start = status.staleAtStart
    val endPercent = end?.percent?.let(AssetFormat::percent)
    val startPercent = start?.percent?.let(AssetFormat::percent)
    val affected = affects(DataStatusRules.staleAffects)
    return when {
        end != null && endPercent != null -> {
            val clause =
                if (start != null && startPercent != null) {
                    stringResource(R.string.data_status_stale_start_clause, startPercent, start.assets.size)
                } else {
                    null
                }
            val detail = stringResource(R.string.data_status_stale_end_detail, end.assets.size, affected)
            DataStatusItem(
                ItemLevel.WARNING,
                stringResource(R.string.data_status_stale_end, endPercent),
                listOfNotNull(detail, clause).joinToString(" "),
                onClick,
            )
        }

        start != null && startPercent != null -> {
            DataStatusItem(
                ItemLevel.WARNING,
                stringResource(R.string.data_status_stale_start, startPercent),
                stringResource(R.string.data_status_stale_start_detail, start.assets.size, affected),
                onClick,
            )
        }

        else -> {
            null
        }
    }
}

/** DS3: "{a} tài sản mới, {b} tài sản ngừng theo dõi trong kỳ"; a part that is zero is left out. */
@Composable
private fun startedItem(
    status: DataStatus,
    onClick: (() -> Unit)?,
): DataStatusItem? {
    val changed = status.startedOrStopped ?: return null
    val parts =
        listOfNotNull(
            changed.started.size
                .takeIf { it > 0 }
                ?.let { stringResource(R.string.data_status_started, it) },
            changed.stopped.size
                .takeIf { it > 0 }
                ?.let { stringResource(R.string.data_status_stopped, it) },
        )
    return DataStatusItem(
        ItemLevel.INFO,
        stringResource(R.string.data_status_in_period, parts.joinToString(", ")),
        stringResource(R.string.data_status_started_detail),
        onClick,
    )
}

/** DS4: not about the period, and it opens nothing. */
@Composable
private fun withoutCostItem(status: DataStatus): DataStatusItem? {
    if (status.withoutCost.isEmpty()) return null
    return DataStatusItem(
        ItemLevel.INFO,
        stringResource(R.string.data_status_no_cost, status.withoutCost.size),
        stringResource(R.string.data_status_no_cost_detail, affects(DataStatusRules.withoutCostAffects)),
        null,
    )
}

/** DS5: the groups that are switched off, by sort order, and what they hold at the end of the period. */
@Composable
private fun excludedItem(
    status: DataStatus,
    onClick: () -> Unit,
): DataStatusItem? {
    if (status.excludedGroups.isEmpty()) return null
    val money = rememberMoneyFormatter()
    return DataStatusItem(
        ItemLevel.EXCLUDED,
        stringResource(
            R.string.data_status_excluded,
            status.excludedGroups.map { it.category.label() }.joinToString(", "),
        ),
        stringResource(R.string.data_status_excluded_detail, money(status.excludedTotal)),
        onClick,
    )
}
