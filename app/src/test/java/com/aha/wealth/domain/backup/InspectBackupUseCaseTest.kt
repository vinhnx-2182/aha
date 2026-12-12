package com.aha.wealth.domain.backup

import com.aha.wealth.data.backup.BackupCipher
import com.aha.wealth.data.backup.BackupFileFormat
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

/** B3 steps 1 and 2: everything that can be told before the password is asked. */
class InspectBackupUseCaseTest {
    private val format = BackupFileFormat(BackupCipher(iterations = 1_000))
    private val inspect = InspectBackupUseCase(format) { 9 }

    private fun file(schemaVersion: Int) =
        ByteArrayOutputStream()
            .also { format.write(it, ByteArray(100), "12345678", schemaVersion, 77L) }
            .toByteArray()

    private fun source(bytes: ByteArray) = BackupSource { ByteArrayInputStream(bytes) }

    @Test
    fun aFileFromTheSameVersionAsksForThePassword() =
        runTest {
            assertEquals(
                InspectResult.NeedsPassword(BackupHeader(9, 77L), upgrades = false),
                inspect(source(file(9))),
            )
        }

    @Test
    fun anOlderFileAsksForThePasswordAndSaysItWillBeUpgraded() =
        runTest {
            assertEquals(
                InspectResult.NeedsPassword(BackupHeader(2, 77L), upgrades = true),
                inspect(source(file(2))),
            )
        }

    @Test
    fun aNewerFileIsRefusedBeforeAnyPassword() =
        runTest {
            assertEquals(InspectResult.Failed(BackupError.NewerApp), inspect(source(file(10))))
        }

    @Test
    fun aSpreadsheetIsNotAnAhaFile() =
        runTest {
            val xlsx = byteArrayOf(0x50, 0x4B, 0x03, 0x04) + ByteArray(500)

            assertEquals(InspectResult.Failed(BackupError.NotAhaFile), inspect(source(xlsx)))
        }

    @Test
    fun aFileOfThreeBytesIsNotAnAhaFile() =
        runTest {
            assertEquals(InspectResult.Failed(BackupError.NotAhaFile), inspect(source(byteArrayOf(1, 2, 3))))
        }

    @Test
    fun theNotAhaFileCheckComesBeforeTheVersionCheck() =
        runTest {
            val unknownFormat = file(9).also { it[4] = 2 }

            assertEquals(InspectResult.Failed(BackupError.NotAhaFile), inspect(source(unknownFormat)))
        }
}
