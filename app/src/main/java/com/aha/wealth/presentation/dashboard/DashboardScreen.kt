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
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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

/** S0 of F-007: the wordmark, then the total, history (F-010) and allocation cards, or the empty state. */
@Composable
fun DashboardScreen(
    state: DashboardUiState,
    onAddAsset: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenCategory: (String) -> Unit = {},
    onSelectTab: (AllocationTab) -> Unit = {},
    onOpenPlatform: (String) -> Unit = {},
    onOpenAssets: () -> Unit = {},
    onOpenQuickUpdate: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onHideAmounts: (Boolean) -> Unit = {},
    onSelectPeriod: (HistoryPeriod) -> Unit = {},
    onOpenGoal: (String) -> Unit = {},
    onRecordTransaction: () -> Unit = {},
    onOpenInvestment: () -> Unit = {},
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    var adding by rememberSaveable { mutableStateOf(false) }
    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Wordmark(onOpenSettings, onHideAmounts)
            when (state) {
                DashboardUiState.Loading -> {
                    Unit
                }

                is DashboardUiState.Empty -> {
                    DashboardEmpty(state.stoppedOnly, onAddAsset)
                }

                is DashboardUiState.Content -> {
                    DashboardContent(
                        state,
                        onSelectTab,
                        onOpenCategory,
                        onOpenPlatform,
                        onOpenAssets,
                        onOpenQuickUpdate,
                        onSelectPeriod,
                        onOpenGoal,
                        onOpenInvestment,
                    )
                }
            }
        }
        if (state is DashboardUiState.Content) {
            FloatingActionButton(
                onClick = { adding = true },
                modifier = Modifier.align(Alignment.BottomEnd).padding(AhaSpace.lg),
            ) {
                Icon(painterResource(R.drawable.ic_add), contentDescription = stringResource(R.string.add_new))
            }
        }
        SnackbarHost(snackbar, modifier = Modifier.align(Alignment.BottomCenter))
    }
    if (adding) {
        AddNewSheet(
            onAddAsset = {
                adding = false
                onAddAsset()
            },
            onRecordTransaction = {
                adding = false
                onRecordTransaction()
            },
            onDismiss = { adding = false },
        )
    }
}

/**
 * The wordmark, then the eye that hides or shows every amount (F-009) and the gear that opens the settings (F-019),
 * in every state of S0.
 */
@Composable
private fun Wordmark(
    onOpenSettings: () -> Unit,
    onHideAmounts: (Boolean) -> Unit,
) {
    val accent = AhaTheme.extendedColors.accentText
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = AhaSize.touchTarget)
                .padding(start = AhaSpace.screenPadding, end = AhaSpace.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text =
                buildAnnotatedString {
                    append(stringResource(R.string.dashboard_wordmark))
                    withStyle(SpanStyle(color = accent)) { append(".") }
                },
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
            modifier = Modifier.weight(1f),
        )
        HideAmountsButton(onHideAmounts)
        IconButton(onClick = onOpenSettings) {
            Icon(painterResource(R.drawable.ic_settings), contentDescription = stringResource(R.string.settings_title))
        }
    }
}

/** Open eye "Ẩn số tiền" while amounts show, crossed eye "Hiện số tiền" while they are hidden; a toggle for TalkBack. */
@Composable
private fun HideAmountsButton(onHideAmounts: (Boolean) -> Unit) {
    val hidden = LocalAmountVisibility.current == AmountVisibility.HIDDEN
    IconToggleButton(checked = hidden, onCheckedChange = onHideAmounts) {
        Icon(
            painter = painterResource(if (hidden) R.drawable.ic_visibility_off else R.drawable.ic_visibility),
            contentDescription =
                stringResource(if (hidden) R.string.dashboard_show_amounts else R.string.dashboard_hide_amounts),
        )
    }
}
