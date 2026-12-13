package com.aha.wealth.core.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.aha.wealth.presentation.history.HistoryRoute
import com.aha.wealth.presentation.transaction.RecordTransactionRoute

/** F-013: TX-S1, recording a new transaction or editing one. */
object TransactionRoutes {
    const val ARG_ASSET_ID = "assetId"
    const val ARG_ID = "transactionId"

    /** [ARG_ASSET_ID] set (from S7): the asset is chosen and locked; absent (from S0): the user picks one. */
    const val NEW = "transaction/new?$ARG_ASSET_ID={$ARG_ASSET_ID}"
    const val EDIT = "transaction/{$ARG_ID}/edit"

    fun new(assetId: String? = null) = assetId?.let { "transaction/new?$ARG_ASSET_ID=$it" } ?: "transaction/new"

    fun edit(transactionId: String) = "transaction/$transactionId/edit"
}

internal fun NavGraphBuilder.transactionGraph(navController: NavHostController) {
    composable(
        TransactionRoutes.NEW,
        arguments =
            listOf(
                navArgument(TransactionRoutes.ARG_ASSET_ID) {
                    nullable = true
                    defaultValue = null
                },
            ),
    ) { entry ->
        val assetId = entry.arguments?.getString(TransactionRoutes.ARG_ASSET_ID)
        RecordTransactionRoute(
            onExit = { navController.popBackStack() },
            onRecordAnother = {
                navController.navigate(TransactionRoutes.new(assetId)) {
                    popUpTo(TransactionRoutes.NEW) { inclusive = true }
                }
            },
        )
    }
    composable(TransactionRoutes.EDIT) {
        RecordTransactionRoute(onExit = { navController.popBackStack() }, onRecordAnother = {})
    }
}

/**
 * F-013: H-S1, the history tab; [showAssetId] is S7's "Xem tất cả", cleared through [onAssetShown]. F-102: [showReports]
 * is S-201's card, cleared through [onReportsShown].
 */
internal fun NavGraphBuilder.historyGraph(
    navController: NavHostController,
    showAssetId: () -> String?,
    onAssetShown: () -> Unit,
    showReports: () -> Boolean,
    onReportsShown: () -> Unit,
) {
    composable(TopLevelDestination.HISTORY.route) {
        HistoryRoute(
            onEditTransaction = { navController.navigate(TransactionRoutes.edit(it)) },
            onOpenAsset = { navController.navigate(AssetRoutes.detail(it)) },
            onOpenCalculation = { start, end -> navController.navigate(AnalyticsRoutes.calculation(start, end)) },
            onOpenCategories = { navController.navigate(CategoryRoutes.MANAGE) },
            showAssetId = showAssetId(),
            onAssetShown = onAssetShown,
            showReports = showReports(),
            onReportsShown = onReportsShown,
        )
    }
}
