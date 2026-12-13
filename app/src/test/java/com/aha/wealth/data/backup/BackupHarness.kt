package com.aha.wealth.data.backup

import android.content.Context
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.aha.wealth.domain.backup.AppRestarter
import com.aha.wealth.domain.backup.BackupDestination
import com.aha.wealth.domain.backup.BackupSource
import com.aha.wealth.domain.backup.ExportBackupUseCase
import com.aha.wealth.domain.backup.FakeBackupStorage
import com.aha.wealth.domain.backup.InMemoryBackupSettings
import com.aha.wealth.domain.backup.RestoreBackupUseCase
import com.aha.wealth.domain.backup.UndoRestoreUseCase
import com.aha.wealth.domain.lock.MutableClock
import kotlinx.coroutines.Dispatchers
import java.io.ByteArrayInputStream
import java.io.File

/** What a restart does in the real app: [DatabaseSwapper.completePending] runs before Room opens. */
class SimulatedRestart(
    private val swapper: DatabaseSwapper,
    var finishSwap: Boolean = true,
) : AppRestarter {
    var restarts = 0

    override fun restart() {
        restarts++
        if (finishSwap) swapper.completePending()
    }
}

/** The backup collaborators wired over real files in the test's directories, for the restore tests. */
class BackupHarness(
    private val context: Context,
    name: String,
) {
    val liveDb: File = context.getDatabasePath("$name.db").also { it.parentFile!!.mkdirs() }
    val workDir = File(context.cacheDir, "$name-work").apply { mkdirs() }
    val filesDir = File(context.filesDir, "$name-files").apply { mkdirs() }
    val paths = BackupPaths(liveDb, workDir, filesDir)
    val format = BackupFileFormat(BackupCipher(iterations = 1_000))
    val snapshotter = DatabaseSnapshotter()
    val counter = BackupCounter()
    val swapper = DatabaseSwapper(liveDb)
    val settings = InMemoryBackupSettings()
    val clock = MutableClock(now = 1_765_000_000_000L)
    val storage = FakeBackupStorage()
    val restart = SimulatedRestart(swapper)

    private val verifier =
        BackupVerifier(context, format, snapshotter, counter, paths, { 9 }, Dispatchers.Unconfined)

    fun export() = ExportBackupUseCase(snapshotter, format, storage, paths, settings, clock, Dispatchers.Unconfined)

    fun restore() =
        RestoreBackupUseCase(
            verifier,
            counter,
            snapshotter,
            swapper,
            paths,
            settings,
            clock,
            restart,
            Dispatchers.Unconfined,
        )

    fun undo() = UndoRestoreUseCase(swapper, paths, settings, restart, Dispatchers.Unconfined)

    suspend fun exportBytes(password: String = PASSWORD): ByteArray {
        export()(BackupDestination("content://test/backup.aha"), password)
        return storage.bytes
    }

    fun source(bytes: ByteArray) = BackupSource { ByteArrayInputStream(bytes) }

    /** Every row of every user table, as text, in a stable order: what "same content" means in B9. */
    fun dump(file: File = liveDb): Map<String, List<String>> =
        BundledSQLiteDriver().open(file.absolutePath).use { connection ->
            val tables =
                connection
                    .prepare(
                        "SELECT name FROM sqlite_master WHERE type = 'table' " +
                            "AND name NOT LIKE 'sqlite_%' AND name NOT IN ('room_master_table') ORDER BY name",
                    ).use { statement -> buildList { while (statement.step()) add(statement.getText(0)) } }
            tables.associateWith { table ->
                connection.prepare("SELECT * FROM $table").use { statement ->
                    buildList {
                        while (statement.step()) {
                            add(
                                (0 until statement.getColumnCount()).joinToString("|") {
                                    if (statement.isNull(it)) "∅" else statement.getText(it)
                                },
                            )
                        }
                    }.sorted()
                }
            }
        }

    companion object {
        const val PASSWORD = "mật khẩu 123"
    }
}
