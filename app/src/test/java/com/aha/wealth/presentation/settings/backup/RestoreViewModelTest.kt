package com.aha.wealth.presentation.settings.backup

import android.content.Context
import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import app.cash.turbine.test
import com.aha.wealth.core.database.AhaDatabase
import com.aha.wealth.data.backup.BackupHarness
import com.aha.wealth.data.backup.insertSampleData
import com.aha.wealth.domain.backup.BackupCounts
import com.aha.wealth.domain.backup.BackupDestination
import com.aha.wealth.domain.backup.BackupError
import com.aha.wealth.domain.backup.BackupHeader
import com.aha.wealth.domain.backup.InspectBackupUseCase
import com.aha.wealth.domain.backup.RestoreNotice
import com.aha.wealth.domain.lock.ExternalFlowGuard
import com.aha.wealth.testing.MainDispatcherRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayOutputStream
import java.io.File

/** S-B3 of F-017: the steps of a restore, from the picker to the confirmation, and what each failure shows. */
@RunWith(RobolectricTestRunner::class)
class RestoreViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val harness = BackupHarness(context, "restore-vm")
    private val guard = ExternalFlowGuard()
    private val picked = BackupDestination("content://drive/aha-backup-2026-11-20.aha")

    @get:Rule
    val helper =
        MigrationTestHelper(
            instrumentation = InstrumentationRegistry.getInstrumentation(),
            file = harness.liveDb,
            driver = BundledSQLiteDriver(),
            databaseClass = AhaDatabase::class,
        )

    private fun newViewModel(): RestoreViewModel {
        harness.storage.displayName = "aha-backup-2026-11-20.aha"
        return RestoreViewModel(
            InspectBackupUseCase(harness.format) { 9 },
            harness.restore(),
            harness.storage,
            guard,
            { 9 },
            Dispatchers.Unconfined,
        )
    }

    private suspend fun givenALiveDatabaseAndAFile(password: String = BackupHarness.PASSWORD): ByteArray {
        helper.createDatabase(9).use { it.insertSampleData() }
        val bytes = harness.exportBytes(password)
        BundledSQLiteDriver().open(harness.liveDb.absolutePath).use { connection ->
            listOf("goal_allocation", "valuation", "asset_transaction", "asset").forEach {
                connection.prepare("DELETE FROM $it").use { statement -> statement.step() }
            }
        }
        harness.storage.files[picked.value] = bytes
        return bytes
    }

    private fun fileWithSchema(version: Int): ByteArray =
        ByteArrayOutputStream()
            .also {
                harness.format.write(it, ByteArray(100), BackupHarness.PASSWORD, version, 5L)
            }.toByteArray()

    private val RestoreViewModel.step get() = uiState.value.step

    /** Room does its work on its own thread, so wait for the view model to stop being busy before looking. */
    private suspend fun RestoreViewModel.settle() {
        uiState.first { !it.isBusy }
    }

    @Test
    fun startingOpensThePickerAndHoldsTheGuardUntilItAnswers() =
        runTest {
            val viewModel = newViewModel()
            viewModel.events.test {
                viewModel.start()

                assertEquals(RestoreEvent.OpenPicker, awaitItem())
                assertTrue(guard.inProgress)
                viewModel.onPicked(null)
                assertFalse(guard.inProgress)
                assertEquals(RestoreStep.Idle, viewModel.step)
            }
        }

    @Test
    fun aSpreadsheetShowsTheNotAhaFileDialog() =
        runTest {
            harness.storage.files[picked.value] = byteArrayOf(0x50, 0x4B, 3, 4) + ByteArray(300)
            val viewModel = newViewModel()

            viewModel.onPicked(picked)

            assertEquals(RestoreStep.Failed(BackupError.NotAhaFile), viewModel.step)
        }

    @Test
    fun aFileFromANewerAppShowsItsDialogWithoutAskingForAPassword() =
        runTest {
            harness.storage.files[picked.value] = fileWithSchema(10)
            val viewModel = newViewModel()

            viewModel.onPicked(picked)

            assertEquals(RestoreStep.Failed(BackupError.NewerApp), viewModel.step)
        }

    @Test
    fun aFileThatCannotBeReadAtAllIsReportedAsCorrupt() =
        runTest {
            val viewModel = newViewModel()

            viewModel.onPicked(BackupDestination("content://drive/missing"))

            assertEquals(RestoreStep.Failed(BackupError.Corrupt), viewModel.step)
        }

    @Test
    fun aReadableFileAsksForThePasswordUnderItsName() =
        runTest {
            givenALiveDatabaseAndAFile()
            val viewModel = newViewModel()

            viewModel.onPicked(picked)

            assertEquals(
                RestoreStep.AskPassword(
                    "aha-backup-2026-11-20.aha",
                    BackupHeader(9, 1_765_000_000_000L),
                    upgradesTo = null,
                ),
                viewModel.step,
            )
        }

    @Test
    fun anOlderFileSaysWhichVersionItWillBeUpgradedTo() =
        runTest {
            harness.storage.files[picked.value] = fileWithSchema(2)
            val viewModel = newViewModel()

            viewModel.onPicked(picked)

            assertEquals(9, (viewModel.step as RestoreStep.AskPassword).upgradesTo)
            assertEquals(2, (viewModel.step as RestoreStep.AskPassword).header.schemaVersion)
        }

    @Test
    fun aWrongPasswordClearsTheBoxShowsTheErrorAndAsksAgainWithoutLimit() =
        runTest {
            givenALiveDatabaseAndAFile()
            val viewModel = newViewModel()
            viewModel.onPicked(picked)

            repeat(4) {
                viewModel.onPasswordChange("sai mật khẩu $it")
                viewModel.onContinue()
                viewModel.settle()

                val ask = viewModel.step as RestoreStep.AskPassword
                assertEquals("", viewModel.uiState.value.password)
                assertTrue(ask.wrongPassword)
                assertFalse(viewModel.uiState.value.isBusy)
            }
        }

    @Test
    fun typingAfterAWrongPasswordHidesTheError() =
        runTest {
            givenALiveDatabaseAndAFile()
            val viewModel = newViewModel()
            viewModel.onPicked(picked)
            viewModel.onPasswordChange("sai mật khẩu")
            viewModel.onContinue()
            viewModel.settle()

            viewModel.onPasswordChange("a")

            assertFalse((viewModel.step as RestoreStep.AskPassword).wrongPassword)
        }

    @Test
    fun theRightPasswordAsksToConfirmWithBothSetsOfNumbers() =
        runTest {
            givenALiveDatabaseAndAFile()
            val viewModel = newViewModel()
            viewModel.onPicked(picked)
            viewModel.onPasswordChange(BackupHarness.PASSWORD)

            viewModel.onContinue()

            viewModel.settle()

            val confirm = viewModel.step as RestoreStep.AskConfirm
            assertEquals(BackupCounts(3, 2, 4, 2, 1), confirm.fileCounts)
            assertEquals(BackupCounts(0, 2, 0, 0, 1), confirm.currentCounts)
            assertEquals("", viewModel.uiState.value.password)
        }

    @Test
    fun aBodyCutShortAfterTheRightPasswordShowsTheCorruptDialog() =
        runTest {
            val bytes = givenALiveDatabaseAndAFile()
            harness.storage.files[picked.value] = bytes.copyOf(bytes.size / 2)
            val viewModel = newViewModel()
            viewModel.onPicked(picked)
            viewModel.onPasswordChange(BackupHarness.PASSWORD)

            viewModel.onContinue()

            viewModel.settle()

            assertEquals(RestoreStep.Failed(BackupError.Corrupt), viewModel.step)
        }

    @Test
    fun decliningTheConfirmationDropsTheScratchCopyAndChangesNothing() =
        runTest {
            givenALiveDatabaseAndAFile()
            val viewModel = newViewModel()
            viewModel.onPicked(picked)
            viewModel.onPasswordChange(BackupHarness.PASSWORD)
            viewModel.onContinue()
            viewModel.settle()

            viewModel.onDeclineOverwrite()

            assertEquals(RestoreStep.Idle, viewModel.step)
            assertEquals(emptyList<String>(), harness.workDir.list()!!.toList())
            assertFalse(harness.swapper.isPending)
        }

    @Test
    fun overwritingStagesTheFileAndRestartsWithTheNotice() =
        runTest {
            givenALiveDatabaseAndAFile()
            harness.restart.finishSwap = false
            val viewModel = newViewModel()
            viewModel.onPicked(picked)
            viewModel.onPasswordChange(BackupHarness.PASSWORD)
            viewModel.onContinue()
            viewModel.settle()

            viewModel.onOverwrite()

            // The restart ends the process, so the screen stays busy: there is no "done" to wait for.
            assertEquals(1, harness.restart.restarts)
            assertTrue(harness.swapper.isPending)
            assertEquals(RestoreNotice.Restored("aha-backup-2026-11-20.aha"), harness.settings.restoreNotice)
            assertTrue(viewModel.uiState.value.isBusy)
        }

    @Test
    fun aSelfBackupThatFailsShowsTheSaveFailedDialogAndKeepsTheData() =
        runTest {
            givenALiveDatabaseAndAFile()
            val viewModel = newViewModel()
            viewModel.onPicked(picked)
            viewModel.onPasswordChange(BackupHarness.PASSWORD)
            viewModel.onContinue()
            viewModel.settle()
            File(harness.liveDb.path + "-wal").delete()
            harness.liveDb.delete()
            harness.liveDb.mkdirs()

            viewModel.onOverwrite()

            viewModel.settle()

            assertEquals(RestoreStep.SaveFailed, viewModel.step)
            assertFalse(harness.swapper.isPending)
            assertEquals(0, harness.restart.restarts)
        }

    @Test
    fun closingTheErrorDialogGoesIdleAndPickingAnotherReopensThePicker() =
        runTest {
            val viewModel = newViewModel()
            viewModel.events.test {
                harness.storage.files[picked.value] = byteArrayOf(1, 2, 3)
                viewModel.onPicked(picked)

                viewModel.onCloseError()
                assertEquals(RestoreStep.Idle, viewModel.step)

                viewModel.onPicked(picked)
                viewModel.onPickAnother()
                assertEquals(RestoreStep.Idle, viewModel.step)
                assertEquals(RestoreEvent.OpenPicker, awaitItem())
            }
        }

    @Test
    fun dismissingThePasswordSheetForgetsEverything() =
        runTest {
            givenALiveDatabaseAndAFile()
            val viewModel = newViewModel()
            viewModel.onPicked(picked)
            viewModel.onPasswordChange("abc")

            viewModel.onDismiss()

            assertEquals(RestoreUiState(), viewModel.uiState.value)
        }
}
