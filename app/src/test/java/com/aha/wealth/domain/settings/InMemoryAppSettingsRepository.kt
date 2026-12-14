package com.aha.wealth.domain.settings

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.math.BigDecimal

class InMemoryAppSettingsRepository(
    hideAmounts: Boolean = false,
    reminderDays: Int = UpdateReminderDays.DEFAULT,
    cashFlowPromptPercent: BigDecimal = CashFlowPromptPercent.DEFAULT,
) : AppSettingsRepository {
    val hideAmounts = MutableStateFlow(hideAmounts)
    val reminderDays = MutableStateFlow(reminderDays)
    val cashFlowPromptPercent = MutableStateFlow(cashFlowPromptPercent)

    override fun observeHideAmounts(): Flow<Boolean> = hideAmounts

    override suspend fun setHideAmounts(hide: Boolean) {
        hideAmounts.value = hide
    }

    override fun observeReminderDays(): Flow<Int> = reminderDays

    override suspend fun setReminderDays(days: Int) {
        require(UpdateReminderDays.isValid(days))
        reminderDays.value = days
    }

    override fun observeCashFlowPromptPercent(): Flow<BigDecimal> = cashFlowPromptPercent

    override suspend fun setCashFlowPromptPercent(value: BigDecimal) {
        require(CashFlowPromptPercent.isValid(value))
        cashFlowPromptPercent.value = value
    }
}
