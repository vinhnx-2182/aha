package com.aha.wealth.data.settings

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.cash.turbine.test
import com.aha.wealth.core.database.AhaDatabase
import com.aha.wealth.core.database.withAhaSetup
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

/**
 * F-009: `hide_amounts` in `app_setting`; a missing or unreadable value means amounts are shown.
 * F-019 R1: `update_reminder_days`; a missing value means 30 days.
 * F-103 QP6: `cash_flow_prompt_percent`; a missing or unreadable value means 2.
 */
class RoomAppSettingsRepositoryTest {
    private val database =
        Room
            .inMemoryDatabaseBuilder<AhaDatabase>()
            .setDriver(BundledSQLiteDriver())
            .withAhaSetup()
            .build()
    private val dao = database.appSettingDao()
    private val repository = RoomAppSettingsRepository(dao)

    @After
    fun closeDatabase() = database.close()

    @Test
    fun aMissingKeyMeansAmountsAreShown() =
        runTest {
            assertFalse(repository.observeHideAmounts().first())
        }

    @Test
    fun turningHidingOnAndOffIsSavedAndEmittedAgain() =
        runTest {
            repository.observeHideAmounts().test {
                assertFalse(awaitItem())

                repository.setHideAmounts(true)
                assertTrue(awaitItem())
                assertEquals(AppSettingEntity("hide_amounts", "true"), dao.get("hide_amounts"))

                repository.setHideAmounts(false)
                assertFalse(awaitItem())
                assertEquals(AppSettingEntity("hide_amounts", "false"), dao.get("hide_amounts"))
            }
        }

    @Test
    fun anUnreadableValueMeansAmountsAreShown() =
        runTest {
            dao.upsert(AppSettingEntity("hide_amounts", "abc"))

            assertFalse(repository.observeHideAmounts().first())
        }

    @Test
    fun aMissingReminderValueMeansThirtyDays() =
        runTest {
            assertEquals(30, repository.observeReminderDays().first())
        }

    @Test
    fun changingTheReminderIsSavedAndEmittedAgain() =
        runTest {
            repository.observeReminderDays().test {
                assertEquals(30, awaitItem())

                repository.setReminderDays(60)
                assertEquals(60, awaitItem())
                assertEquals(AppSettingEntity("update_reminder_days", "60"), dao.get("update_reminder_days"))

                repository.setReminderDays(0)
                assertEquals(0, awaitItem())
                assertEquals(AppSettingEntity("update_reminder_days", "0"), dao.get("update_reminder_days"))
            }
        }

    @Test
    fun aReminderValueThatIsNotOfferedIsRefusedAndNothingIsSaved() =
        runTest {
            assertThrows(IllegalArgumentException::class.java) { runBlocking { repository.setReminderDays(7) } }

            assertNull(dao.get("update_reminder_days"))
        }

    @Test
    fun anUnreadableReminderValueMeansThirtyDays() =
        runTest {
            dao.upsert(AppSettingEntity("update_reminder_days", "abc"))

            assertEquals(30, repository.observeReminderDays().first())
        }

    @Test
    fun aMissingPromptPercentMeansTwo() =
        runTest {
            assertEquals(BigDecimal("2"), repository.observeCashFlowPromptPercent().first())
        }

    @Test
    fun changingThePromptPercentIsSavedAndEmittedAgain() =
        runTest {
            repository.observeCashFlowPromptPercent().test {
                assertEquals(BigDecimal("2"), awaitItem())

                repository.setCashFlowPromptPercent(BigDecimal("2.5"))
                assertEquals(BigDecimal("2.5"), awaitItem())
                assertEquals(AppSettingEntity("cash_flow_prompt_percent", "2.5"), dao.get("cash_flow_prompt_percent"))
            }
        }

    @Test
    fun anUnreadablePromptPercentMeansTwo() =
        runTest {
            dao.upsert(AppSettingEntity("cash_flow_prompt_percent", "abc"))
            assertEquals(BigDecimal("2"), repository.observeCashFlowPromptPercent().first())

            dao.upsert(AppSettingEntity("cash_flow_prompt_percent", "99"))
            assertEquals(BigDecimal("2"), repository.observeCashFlowPromptPercent().first())
        }

    @Test
    fun aPromptPercentOutsideTheRangeIsRefusedAndNothingIsSaved() =
        runTest {
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { repository.setCashFlowPromptPercent(BigDecimal("0.4")) }
            }

            assertNull(dao.get("cash_flow_prompt_percent"))
        }
}
