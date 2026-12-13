package com.smartdebt.manager.utils.backup

import android.content.Context
import android.net.Uri
import com.smartdebt.manager.data.local.database.SmartDebtDatabase
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupManager @Inject constructor(
    @ApplicationContext private val context: Context
) {

    suspend fun createBackup(): File = withContext(Dispatchers.IO) {
        val dbFile = context.getDatabasePath(SmartDebtDatabase.DATABASE_NAME)
        val backupDir = File(context.getExternalFilesDir(null), "backups").apply { mkdirs() }
        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ENGLISH).format(Date())
        val backupFile = File(backupDir, "smart_debt_backup_$timeStamp.db")

        dbFile.inputStream().use { input ->
            backupFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        backupFile
    }

    suspend fun restoreBackup(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val dbFile = context.getDatabasePath(SmartDebtDatabase.DATABASE_NAME)
            // Ensure WAL and journal files are closed/cleared if any
            context.contentResolver.openInputStream(uri)?.use { input ->
                dbFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            true
        } catch (e: Exception) {
            false
        }
    }
}
