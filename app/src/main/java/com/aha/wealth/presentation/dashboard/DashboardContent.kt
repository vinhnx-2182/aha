package com.aha.wealth.presentation.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.aha.wealth.core.designsystem.AhaSize
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.domain.history.HistoryPeriod
import com.aha.wealth.presentation.stale.StaleSummaryBanner

/** S0 with numbers: the total, the stale banner, the investment card (F-102), the history and the allocation cards. */
@Composable
internal fun DashboardContent(
    state: DashboardUiState.Content,
    onSelectTab: (AllocationTab) -> Unit,
    onOpenCategory: (String) -> Unit,
    onOpenPlatform: (String) -> Unit,
    onOpenAssets: () -> Unit,
    onOpenQuickUpdate: () -> Unit,
    onSelectPeriod: (HistoryPeriod) -> Unit,
    onOpenGoal: (String) -> Unit,
    onOpenInvestment: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AhaSpace.screenPadding, vertical = AhaSpace.sm),
        verticalArrangement = Arrangement.spacedBy(AhaSpace.cardGap),
    ) {
        TotalCard(state.dashboard, onClick = onOpenAssets)
        state.dashboard.stale?.let { StaleSummaryBanner(it, onClick = onOpenQuickUpdate) }
        state.investment?.let { InvestmentCard(it, onClick = onOpenInvestment) }
        WealthHistoryCard(state.history, state.period, onSelectPeriod)
        AllocationCard(
            state.dashboard,
            state.tab,
            onSelectTab,
            onOpenCategory,
            onOpenPlatform,
            state.goalShares,
            onOpenGoal,
        )
        Spacer(Modifier.heightIn(min = AhaSize.fab + AhaSpace.xl))
    }
}
