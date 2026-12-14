package com.aha.wealth.presentation.asset.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aha.wealth.core.navigation.AssetRoutes
import com.aha.wealth.domain.analytics.holding.HoldingProfitLoss
import com.aha.wealth.domain.analytics.holding.ObserveHoldingProfitLossUseCase
import com.aha.wealth.domain.asset.AssetActionResult
import com.aha.wealth.domain.asset.AssetDetail
import com.aha.wealth.domain.asset.DeleteAssetUseCase
import com.aha.wealth.domain.asset.ObserveAssetDetailUseCase
import com.aha.wealth.domain.asset.ReopenAssetUseCase
import com.aha.wealth.domain.asset.StopTrackingAssetUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface AssetDetailUiState {
    data object Loading : AssetDetailUiState

    data object Missing : AssetDetailUiState

    data class Loaded(
        val detail: AssetDetail,
    ) : AssetDetailUiState
}

sealed interface AssetDetailDialog {
    data object ConfirmStop : AssetDetailDialog

    data object ConfirmDelete : AssetDetailDialog

    /** A6: reopening waits until the platform is restored. */
    data class PlatformArchived(
        val platformName: String,
    ) : AssetDetailDialog

    /** G9: reopening waits until the group is restored. */
    data class CategoryArchived(
        val categoryName: String,
    ) : AssetDetailDialog

    /** A6: a tracked asset on the same platform already has this name. */
    data object NameTaken : AssetDetailDialog
}

@HiltViewModel
class AssetDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    observeAssetDetail: ObserveAssetDetailUseCase,
    observeProfitLoss: ObserveHoldingProfitLossUseCase,
    private val stopTracking: StopTrackingAssetUseCase,
    private val reopenAsset: ReopenAssetUseCase,
    private val deleteAsset: DeleteAssetUseCase,
) : ViewModel() {
    private val assetId: String = checkNotNull(savedStateHandle[AssetRoutes.ARG_ID])

    val uiState: StateFlow<AssetDetailUiState> =
        observeAssetDetail(assetId)
            .map { detail -> detail?.let(AssetDetailUiState::Loaded) ?: AssetDetailUiState.Missing }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AssetDetailUiState.Loading)

    /** S-208's figures; null outside the portfolio (HP1) and until the first load. */
    val profitLoss: StateFlow<HoldingProfitLoss?> =
        observeProfitLoss(assetId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _dialog = MutableStateFlow<AssetDetailDialog?>(null)
    val dialog: StateFlow<AssetDetailDialog?> = _dialog.asStateFlow()

    fun requestStop() {
        _dialog.value = AssetDetailDialog.ConfirmStop
    }

    fun confirmStop() {
        _dialog.value = null
        viewModelScope.launch { stopTracking(assetId) }
    }

    fun reopen() {
        viewModelScope.launch {
            _dialog.value =
                when (val result = reopenAsset(assetId)) {
                    is AssetActionResult.PlatformArchived -> AssetDetailDialog.PlatformArchived(result.platformName)
                    is AssetActionResult.CategoryArchived -> AssetDetailDialog.CategoryArchived(result.categoryName)
                    AssetActionResult.NameTaken -> AssetDetailDialog.NameTaken
                    else -> null
                }
        }
    }

    fun requestDelete() {
        _dialog.value = AssetDetailDialog.ConfirmDelete
    }

    /** Once deleted, the detail flow emits nothing and the screen goes back on its own. */
    fun confirmDelete() {
        _dialog.value = null
        viewModelScope.launch { deleteAsset(assetId) }
    }

    fun dismissDialog() {
        _dialog.value = null
    }
}
