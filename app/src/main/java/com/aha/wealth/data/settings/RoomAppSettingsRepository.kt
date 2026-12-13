package com.aha.wealth.data.settings

import com.aha.wealth.domain.settings.AppSettingsRepository
import com.aha.wealth.domain.settings.CashFlowPromptPercent
import com.aha.wealth.domain.settings.UpdateReminderDays
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.math.BigDecimal
import javax.inject.Inject

class RoomAppSettingsRepository
    @Inject
    constructor(
        private val dao: AppSettingDao,
    ) : AppSettingsRepository {
        // A missing row, or a value that is not "true", means the default: amounts are shown.
        override fun observeHideAmounts(): Flow<Boolean> =
            dao.observe(HIDE_AMOUNTS).map { it == true.toString() }.distinctUntilChanged()

        override suspend fun setHideAmounts(hide: Boolean) = dao.upsert(AppSettingEntity(HIDE_AMOUNTS, hide.toString()))

        override fun observeReminderDays(): Flow<Int> =
            dao.observe(REMINDER_DAYS).map(UpdateReminderDays::parse).distinctUntilChanged()

        override suspend fun setReminderDays(days: Int) {
            require(UpdateReminderDays.isValid(days)) { "Not an offered reminder: $days" }
            dao.upsert(AppSettingEntity(REMINDER_DAYS, days.toString()))
        }

        override fun observeCashFlowPromptPercent(): Flow<BigDecimal> =
            dao
                .observe(CASH_FLOW_PROMPT_PERCENT)
                .map { CashFlowPromptPercent.parse(it) ?: CashFlowPromptPercent.DEFAULT }
                .distinctUntilChanged()

        override suspend fun setCashFlowPromptPercent(value: BigDecimal) {
            require(CashFlowPromptPercent.isValid(value)) { "Not a valid prompt percent: $value" }
            dao.upsert(AppSettingEntity(CASH_FLOW_PROMPT_PERCENT, CashFlowPromptPercent.store(value)))
        }

        private companion object {
            const val HIDE_AMOUNTS = "hide_amounts"
            const val REMINDER_DAYS = "update_reminder_days"
            const val CASH_FLOW_PROMPT_PERCENT = "cash_flow_prompt_percent"
        }
    }
