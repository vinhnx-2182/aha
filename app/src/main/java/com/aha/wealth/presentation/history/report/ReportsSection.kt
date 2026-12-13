package com.aha.wealth.presentation.history.report

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aha.wealth.R
import com.aha.wealth.core.designsystem.AhaSize
import com.aha.wealth.core.designsystem.AhaSpace
import com.aha.wealth.domain.analytics.PeriodChoice
import com.aha.wealth.domain.report.ReportPeriod
import java.time.LocalDate

data class ReportsActions(
    val onAnalysisPeriodChange: (PeriodChoice) -> Unit = {},
    val onOpenCustomPeriod: () -> Unit = {},
    val onCustomFromChange: (LocalDate) -> Unit = {},
    val onCustomToChange: (LocalDate) -> Unit = {},
    val onApplyCustomPeriod: () -> Unit = {},
    val onDismissCustomPeriod: () -> Unit = {},
    val onOpenCalculation: (start: LocalDate, end: LocalDate) -> Unit = { _, _ -> },
    val onPeriodChange: (ReportPeriod) -> Unit = {},
    val onOpenAsset: (assetId: String) -> Unit = {},
)

@Composable
fun ReportsRoute(
    onOpenAsset: (assetId: String) -> Unit,
    onOpenCalculation: (start: LocalDate, end: LocalDate) -> Unit = { _, _ -> },
    viewModel: ReportsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ReportsSection(
        state,
        ReportsActions(
            onAnalysisPeriodChange = viewModel::onAnalysisPeriodChange,
            onOpenCustomPeriod = viewModel::openCustomPeriod,
            onCustomFromChange = viewModel::onCustomFromChange,
            onCustomToChange = viewModel::onCustomToChange,
            onApplyCustomPeriod = viewModel::applyCustomPeriod,
            onDismissCustomPeriod = viewModel::dismissCustomPeriod,
            onOpenCalculation = onOpenCalculation,
            onPeriodChange = viewModel::onPeriodChange,
            onOpenAsset = onOpenAsset,
        ),
    )
}

/** S-202: the "Báo cáo" section of the history tab, the period block, the gain card, then the management notice above the older cards. */
@Composable
fun ReportsSection(
    state: ReportsUiState,
    actions: ReportsActions,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier.fillMaxSize().padding(horizontal = AhaSpace.screenPadding),
        contentPadding = PaddingValues(bottom = AhaSpace.lg),
        verticalArrangement = Arrangement.spacedBy(AhaSpace.cardGap),
    ) {
        item(key = "period") {
            PeriodSelector(state.analysisPeriod, state.gain, actions.onAnalysisPeriodChange, actions.onOpenCustomPeriod)
        }
        state.gain?.let { gain -> item(key = "gain") { GainCard(gain, actions.onOpenCalculation) } }
        item(key = "notice") { ManagementNotice() }
        state.costValue?.let { report -> item(key = "costValue") { CostValueCard(report, actions.onOpenAsset) } }
        state.cashFlow?.let { report -> item(key = "cashFlow") { CashFlowCard(report, actions.onPeriodChange) } }
    }
    state.customPeriod?.let { draft ->
        CustomPeriodSheet(
            draft,
            actions.onCustomFromChange,
            actions.onCustomToChange,
            actions.onApplyCustomPeriod,
            actions.onDismissCustomPeriod,
        )
    }
}

@Composable
private fun ManagementNotice() {
    Row(horizontalArrangement = Arrangement.spacedBy(AhaSpace.sm)) {
        Icon(
            painterResource(R.drawable.ic_info),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(AhaSize.iconSm),
        )
        Text(
            stringResource(R.string.report_notice),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
