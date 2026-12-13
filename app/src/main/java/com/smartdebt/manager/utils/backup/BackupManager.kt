package com.smartdebt.manager.utils.backup

import android.content.Context
import android.net.Uri
import com.smartdebt.manager.data.local.database.SmartDebtDatabase
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: SmartDebtDatabase
) {

    suspend fun createBackup(): File = withContext(Dispatchers.IO) {
        // Flush WAL into the main database file before copying.
        database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").close()

        val dbFile = context.getDatabasePath(SmartDebtDatabase.DATABASE_NAME)
        val backupDir = File(context.getExternalFilesDir(null), "backups").apply { mkdirs() }
        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ENGLISH).format(Date())
        val backupFile = File(backupDir, "smart_debt_backup_$timeStamp.db")

        dbFile.inputStream().use { input ->
            backupFile.outputStream().use { output -> input.copyTo(output) }
        }
        backupFile
    }

    /**
     * Closes the database, replaces its file with the provided backup and removes
     * stale WAL files. The process must be restarted before the app is used again.
     */
    suspend fun restoreBackup(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            database.close()

            val dbFile = context.getDatabasePath(SmartDebtDatabase.DATABASE_NAME)
            dbFile.parentFile?.mkdirs()
            context.contentResolver.openInputStream(uri)?.use { input ->
                dbFile.outputStream().use { output -> input.copyTo(output) }
            } ?: error("Cannot read selected file")

            File(dbFile.path + "-wal").delete()
            File(dbFile.path + "-shm").delete()
            File(dbFile.path + "-journal").delete()
            true
        }.getOrDefault(false)
    }
}
