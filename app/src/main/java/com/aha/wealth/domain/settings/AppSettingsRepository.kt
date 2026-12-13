package com.aha.wealth.domain.settings

import kotlinx.coroutines.flow.Flow
import java.math.BigDecimal

/** The settings that travel with a backup (F-019 `app_setting`). */
interface AppSettingsRepository {
    /** F-009 H1: whether every read-only amount is masked; false until the owner turns it on. */
    fun observeHideAmounts(): Flow<Boolean>

    suspend fun setHideAmounts(hide: Boolean)

    /** F-019 R1: the days without a quick update before the reminder; [UpdateReminderDays.OFF] when it is off. */
    fun observeReminderDays(): Flow<Int>

    /** Only [UpdateReminderDays.OFF] or one of [UpdateReminderDays.CHOICES]. */
    suspend fun setReminderDays(days: Int)

    /** F-103 QP6: the percent a total-value row must change by before quick update asks about it; [CashFlowPromptPercent.DEFAULT] when unset. */
    fun observeCashFlowPromptPercent(): Flow<BigDecimal>

    /** Only a value [CashFlowPromptPercent.isValid] accepts. */
    suspend fun setCashFlowPromptPercent(value: BigDecimal)
}
