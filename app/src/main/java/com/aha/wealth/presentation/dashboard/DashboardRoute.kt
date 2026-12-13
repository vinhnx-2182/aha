package com.aha.wealth.presentation.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.AhaSize
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.core.designsystem.AhaTheme
import com.aha.wealth.core.designsystem.AmountVisibility
import com.aha.wealth.core.designsystem.LocalAmountVisibility
import com.aha.wealth.domain.history.HistoryPeriod
import com.aha.wealth.presentation.stale.StaleSummaryBanner

@Composable
fun DashboardRoute(
    onAddAsset: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenCategory: (String) -> Unit = {},
    onOpenPlatform: (String) -> Unit = {},
    onOpenAssets: () -> Unit = {},
    onOpenQuickUpdate: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenGoal: (String) -> Unit = {},
    onRecordTransaction: () -> Unit = {},
    onOpenInvestment: () -> Unit = {},
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    DashboardScreen(
        state = state,
        onAddAsset = onAddAsset,
        modifier = modifier,
        onRecordTransaction = onRecordTransaction,
        onOpenCategory = onOpenCategory,
        onOpenPlatform = onOpenPlatform,
        onOpenAssets = onOpenAssets,
        onOpenQuickUpdate = onOpenQuickUpdate,
        onOpenSettings = onOpenSettings,
        onSelectTab = viewModel::selectTab,
        onSelectPeriod = viewModel::selectPeriod,
        onHideAmounts = viewModel::setHideAmounts,
        onOpenGoal = onOpenGoal,
        onOpenInvestment = onOpenInvestment,
    )
}
