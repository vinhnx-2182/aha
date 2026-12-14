package com.aha.wealth.presentation.settings.cashflowprompt

import com.aha.wealth.domain.settings.InMemoryAppSettingsRepository
import com.aha.wealth.testing.MainDispatcherRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.math.BigDecimal

/** S-206 of F-103: the threshold form, checked on save (QP6) and then while it is edited. */
class CashFlowPromptSettingsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private suspend fun CashFlowPromptSettingsViewModel.loaded() = uiState.first { !it.isLoading }

    @Test
    fun theFieldShowsTheSavedThreshold() =
        runTest {
            assertEquals("2", CashFlowPromptSettingsViewModel(InMemoryAppSettingsRepository()).loaded().text)
            val settings = InMemoryAppSettingsRepository(cashFlowPromptPercent = BigDecimal("2.5"))
            assertEquals("2,5", CashFlowPromptSettingsViewModel(settings).loaded().text)
        }

    @Test
    fun aWrongValueIsOnlyFlaggedOnSaveAndNothingIsSaved() =
        runTest {
            val settings = InMemoryAppSettingsRepository()
            val viewModel = CashFlowPromptSettingsViewModel(settings)
            viewModel.loaded()

            viewModel.onTextChange("0,4")
            assertFalse(viewModel.uiState.value.showError)

            viewModel.save()

            assertTrue(viewModel.uiState.value.showError)
            assertFalse(viewModel.uiState.value.saved)
            assertEquals(BigDecimal("2"), settings.cashFlowPromptPercent.value)
        }

    @Test
    fun afterAFailedSaveTheFieldIsCheckedWhileTyping() =
        runTest {
            val viewModel = CashFlowPromptSettingsViewModel(InMemoryAppSettingsRepository())
            viewModel.loaded()
            viewModel.onTextChange("0,4")
            viewModel.save()

            viewModel.onTextChange("5")
            assertFalse(viewModel.uiState.value.showError)

            viewModel.onTextChange("51")
            assertTrue(viewModel.uiState.value.showError)
        }

    @Test
    fun aGoodValueIsSaved() =
        runTest {
            val settings = InMemoryAppSettingsRepository()
            val viewModel = CashFlowPromptSettingsViewModel(settings)
            viewModel.loaded()

            viewModel.onTextChange("5")
            viewModel.save()

            assertEquals(BigDecimal("5"), settings.cashFlowPromptPercent.value)
            assertTrue(viewModel.uiState.value.saved)
        }

    @Test
    fun leavingWithoutAChangeNeedsNoQuestion() =
        runTest {
            val viewModel = CashFlowPromptSettingsViewModel(InMemoryAppSettingsRepository())
            viewModel.loaded()

            viewModel.requestExit()

            assertTrue(viewModel.uiState.value.exitRequested)
            assertFalse(viewModel.uiState.value.showDiscardDialog)
        }

    @Test
    fun leavingAfterAChangeAsksFirst() =
        runTest {
            val settings = InMemoryAppSettingsRepository()
            val viewModel = CashFlowPromptSettingsViewModel(settings)
            viewModel.loaded()
            viewModel.onTextChange("5")

            viewModel.requestExit()
            assertTrue(viewModel.uiState.value.showDiscardDialog)
            assertFalse(viewModel.uiState.value.exitRequested)

            viewModel.dismissDiscard()
            assertFalse(viewModel.uiState.value.showDiscardDialog)

            viewModel.requestExit()
            viewModel.confirmDiscard()
            assertTrue(viewModel.uiState.value.exitRequested)
            assertEquals(BigDecimal("2"), settings.cashFlowPromptPercent.value)
        }

    @Test
    fun typingBackTheSavedNumberIsNotAChange() =
        runTest {
            val viewModel = CashFlowPromptSettingsViewModel(InMemoryAppSettingsRepository())
            viewModel.loaded()
            viewModel.onTextChange("3")
            viewModel.onTextChange("2")

            viewModel.requestExit()

            assertTrue(viewModel.uiState.value.exitRequested)
            assertFalse(viewModel.uiState.value.showDiscardDialog)
        }
}
