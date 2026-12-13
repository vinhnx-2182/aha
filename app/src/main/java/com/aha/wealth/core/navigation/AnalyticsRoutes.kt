package com.aha.wealth.core.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.aha.wealth.presentation.analytics.calculation.CalculationRoute
import java.time.LocalDate

object AnalyticsRoutes {
    const val ARG_START = "start"
    const val ARG_END = "end"

    /** S-203 of F-102; the two update days are epoch days. */
    const val CALCULATION = "analytics/calculation/{$ARG_START}/{$ARG_END}"

    fun calculation(
        start: LocalDate,
        end: LocalDate,
    ) = "analytics/calculation/${start.toEpochDay()}/${end.toEpochDay()}"
}

internal fun NavGraphBuilder.analyticsGraph(navController: NavHostController) {
    composable(
        AnalyticsRoutes.CALCULATION,
        arguments =
            listOf(
                navArgument(AnalyticsRoutes.ARG_START) { type = NavType.LongType },
                navArgument(AnalyticsRoutes.ARG_END) { type = NavType.LongType },
            ),
    ) {
        CalculationRoute(
            onBack = { navController.popBackStack() },
            onEditTransaction = { navController.navigate(TransactionRoutes.edit(it)) },
            onOpenAsset = { navController.navigate(AssetRoutes.detail(it)) },
            onOpenCategories = { navController.navigate(CategoryRoutes.MANAGE) },
        )
    }
}
