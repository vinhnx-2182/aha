package com.aha.wealth.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.aha.wealth.presentation.asset.category.CategoryAssetsRoute
import com.aha.wealth.presentation.asset.category.CategoryPickerRoute
import com.aha.wealth.presentation.asset.category.form.CategoryFormRoute
import com.aha.wealth.presentation.asset.category.manage.CategoryListRoute
import com.aha.wealth.presentation.asset.form.AssetEditRoute
import com.aha.wealth.presentation.asset.form.AssetFormRoute
import com.aha.wealth.presentation.assets.AssetsSection
import com.aha.wealth.presentation.assets.AssetsTabScreen
import com.aha.wealth.presentation.csvimport.ImportCsvRoute
import com.aha.wealth.presentation.dashboard.DashboardRoute
import com.aha.wealth.presentation.quickupdate.QuickUpdateRoute

@Composable
fun AhaNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
) {
    var assetsSection by rememberSaveable { mutableStateOf(AssetsSection.ASSETS) }
    // F-011: "Tạo mục tiêu" on G-S6 opens the goals tab with G-S3 open.
    var openGoalForm by rememberSaveable { mutableStateOf(false) }
    // F-013: "Xem tất cả" on S7 opens the history tab on that asset.
    var historyAssetId by rememberSaveable { mutableStateOf<String?>(null) }
    // F-102: the "Phần đầu tư" card on S-201 opens the history tab on "Báo cáo", period "Lần trước".
    var historyShowsReports by rememberSaveable { mutableStateOf(false) }
    // F-016: an import just saved; the assets tab says "Đã nhập {n} tài sản" once.
    var importedCount by rememberSaveable { mutableStateOf<Int?>(null) }
    NavHost(
        navController = navController,
        startDestination = TopLevelDestination.OVERVIEW.route,
        modifier = modifier,
    ) {
        composable(TopLevelDestination.OVERVIEW.route) {
            DashboardRoute(
                onAddAsset = { navController.navigate(AssetRoutes.ADD) },
                onOpenCategory = { navController.navigate(AssetRoutes.category(it)) },
                onOpenPlatform = { navController.navigate(PlatformRoutes.detail(it)) },
                onOpenAssets = {
                    assetsSection = AssetsSection.ASSETS
                    navController.navigateToTopLevel(TopLevelDestination.ASSETS)
                },
                onOpenQuickUpdate = { navController.navigate(QuickUpdateRoutes.QUICK_UPDATE) },
                onOpenSettings = { navController.navigate(SettingsRoutes.SETTINGS) },
                onOpenGoal = { navController.navigate(GoalRoutes.detail(it)) },
                onRecordTransaction = { navController.navigate(TransactionRoutes.new()) },
                onOpenInvestment = {
                    historyShowsReports = true
                    navController.navigateToTopLevel(TopLevelDestination.HISTORY)
                },
            )
        }
        composable(TopLevelDestination.ASSETS.route) {
            AssetsTabScreen(
                section = assetsSection,
                onSectionChange = { assetsSection = it },
                onAddPlatform = { navController.navigate(PlatformRoutes.ADD) },
                onOpenPlatform = { navController.navigate(PlatformRoutes.detail(it)) },
                onAddAsset = { navController.navigate(AssetRoutes.ADD) },
                onOpenAsset = { navController.navigate(AssetRoutes.detail(it)) },
                onQuickUpdate = { navController.navigate(QuickUpdateRoutes.QUICK_UPDATE) },
                onImportCsv = { navController.navigate(ImportRoutes.CSV) },
                importedCount = importedCount,
                onImportedShown = { importedCount = null },
            )
        }
        composable(ImportRoutes.CSV) {
            ImportCsvRoute(
                onBack = { navController.popBackStack() },
                onImported = { count ->
                    importedCount = count
                    assetsSection = AssetsSection.ASSETS
                    // Off the back stack first: the assets tab must not bring the import screen back.
                    navController.popBackStack()
                    navController.navigateToTopLevel(TopLevelDestination.ASSETS)
                },
            )
        }
        composable(QuickUpdateRoutes.QUICK_UPDATE) {
            QuickUpdateRoute(
                onClose = { navController.popBackStack() },
                onAddAsset = { navController.navigate(AssetRoutes.ADD) },
            )
        }
        composable(AssetRoutes.ADD) {
            CategoryPickerRoute(
                onPick = { navController.navigate(AssetRoutes.form(it)) },
                onClose = { navController.popBackStack() },
                onAddCategory = { navController.navigate(CategoryRoutes.NEW_TO_PICK) },
                onManageCategories = { navController.navigate(CategoryRoutes.MANAGE) },
            )
        }
        composable(CategoryRoutes.MANAGE) {
            CategoryListRoute(
                onBack = { navController.popBackStack() },
                onAddCategory = { navController.navigate(CategoryRoutes.NEW) },
                onOpenCategory = { navController.navigate(CategoryRoutes.edit(it)) },
            )
        }
        composable(CategoryRoutes.EDIT) {
            CategoryFormRoute(
                onSaved = { navController.popBackStack() },
                onExit = { navController.popBackStack() },
            )
        }
        composable(
            CategoryRoutes.NEW_PATTERN,
            arguments = listOf(navArgument(CategoryRoutes.ARG_PICK) { defaultValue = false }),
        ) { entry ->
            val pick = entry.arguments?.getBoolean(CategoryRoutes.ARG_PICK) == true
            CategoryFormRoute(
                onSaved = { id ->
                    if (pick) {
                        navController.navigate(AssetRoutes.form(id)) {
                            popUpTo(CategoryRoutes.NEW_PATTERN) { inclusive = true }
                        }
                    } else {
                        navController.popBackStack()
                    }
                },
                onExit = { navController.popBackStack() },
            )
        }
        composable(AssetRoutes.FORM) { entry ->
            val picked by entry.savedStateHandle.getStateFlow<String?>(PlatformRoutes.PICKED_ID, null).collectAsState()
            AssetFormRoute(
                onExit = { navController.popBackStack() },
                onOverview = { navController.popBackStack(TopLevelDestination.OVERVIEW.route, inclusive = false) },
                onAddAnother = {
                    navController.navigate(AssetRoutes.ADD) { popUpTo(AssetRoutes.ADD) { inclusive = true } }
                },
                onLeave = { navController.popBackStack(AssetRoutes.ADD, inclusive = true) },
                onAddPlatform = { navController.navigate(PlatformRoutes.ADD_TO_PICK) },
                pickedPlatformId = picked,
                onPickedPlatformHandled = { entry.savedStateHandle.remove<String>(PlatformRoutes.PICKED_ID) },
            )
        }
        composable(AssetRoutes.CATEGORY) {
            CategoryAssetsRoute(
                onBack = { navController.popBackStack() },
                onOpenAsset = { navController.navigate(AssetRoutes.detail(it)) },
            )
        }
        assetDetail(
            navController,
            onCreateGoal = {
                openGoalForm = true
                navController.navigateToTopLevel(TopLevelDestination.GOALS)
            },
            onSeeAllTransactions = {
                historyAssetId = it
                navController.navigateToTopLevel(TopLevelDestination.HISTORY)
            },
        )
        composable(AssetRoutes.EDIT) { entry ->
            val picked by entry.savedStateHandle.getStateFlow<String?>(PlatformRoutes.PICKED_ID, null).collectAsState()
            AssetEditRoute(
                onSaved = { navController.popBackStack() },
                onExit = { navController.popBackStack() },
                onAddPlatform = { navController.navigate(PlatformRoutes.ADD_TO_PICK) },
                pickedPlatformId = picked,
                onPickedPlatformHandled = { entry.savedStateHandle.remove<String>(PlatformRoutes.PICKED_ID) },
            )
        }
        goalGraph(navController, openForm = { openGoalForm }, onFormOpened = { openGoalForm = false })
        transactionGraph(navController)
        historyGraph(
            navController,
            showAssetId = { historyAssetId },
            onAssetShown = { historyAssetId = null },
            showReports = { historyShowsReports },
            onReportsShown = { historyShowsReports = false },
        )
        analyticsGraph(navController)
        platformGraph(navController)
        settingsGraph(navController)
    }
}
