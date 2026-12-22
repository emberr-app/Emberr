// Background job that writes an automatic backup into the chosen folder and keeps the newest few.
package com.emberr.domain.backup.automatic

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.domain.backup.manual.AndroidManualBackupExporter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.emberr.R

/** Runs one automatic backup, then schedules the next one. */
class BackupWorker(
    appContext: Context,
    workerParams: WorkerParameters,
    private val settingsManager: SettingsManager,
    private val backupNotifier: BackupNotifier,
    private val backupExporter: AndroidManualBackupExporter,
    private val backupScheduler: BackupScheduler
) : CoroutineWorker(appContext, workerParams) {

    /** Backs up off the main thread and always schedules the next run, even after a failure. */
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val result = runBackup()
        scheduleNextRun()
        result
    }

    /** Writes a new backup file and reports success or the reason it failed in a notification. */
    private suspend fun runBackup(): Result {
        try {
            deleteUnfinishedBackupFromLastRun()

            val isEnabled = settingsManager.autoBackupEnabledFlow.first()
            if (!isEnabled) return Result.success()

            val uriString = settingsManager.backupDirectoryUriFlow.first()
            if (uriString.isNullOrBlank()) {
                backupNotifier.showBackupFailedNotification(
                    applicationContext.getString(R.string.notification_backup_failed),
                    applicationContext.getString(R.string.notification_backup_no_folder_selected)
                )
                return Result.failure()
            }

            val treeUri = Uri.parse(uriString)
            val pickedDir = DocumentFile.fromTreeUri(applicationContext, treeUri)

            if (pickedDir == null || !pickedDir.canWrite()) {
                settingsManager.saveAutoBackupEnabled(false)
                backupNotifier.showBackupFailedNotification(
                    applicationContext.getString(R.string.notification_backup_folder_missing),
                    applicationContext.getString(R.string.notification_backup_folder_access_lost)
                )
                return Result.failure()
            }

            val timeStamp = SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.getDefault()).format(Date())
            val fileName = "$AUTO_BACKUP_FILE_NAME_PREFIX$timeStamp.emberr"

            val newBackupFile = pickedDir.createFile("application/zip", fileName)
                ?: throw java.io.IOException(applicationContext.getString(R.string.message_backup_could_not_create_file))

            rememberUnfinishedBackup(newBackupFile.uri)
            try {
                backupExporter.exportAllSpacesToZip(newBackupFile.uri)
            } catch (e: Exception) {
                newBackupFile.delete()
                throw e
            } finally {
                forgetUnfinishedBackup()
            }
            deleteOldAutoBackups(pickedDir, keepCount = 3)
            backupNotifier.showBackupSuccessNotification(fileName)

            Log.d("BackupWorker", "Background backup completed successfully: $fileName")

            return Result.success()

        } catch (e: CancellationException) {
            throw e

        } catch (e: SecurityException) {
            e.printStackTrace()
            backupNotifier.showBackupFailedNotification(
                applicationContext.getString(R.string.notification_backup_permission_denied),
                applicationContext.getString(R.string.notification_backup_no_write_permission)
            )
            return Result.failure()

        } catch (e: Exception) {
            e.printStackTrace()
            backupNotifier.showBackupFailedNotification(
                applicationContext.getString(R.string.notification_backup_failed),
                applicationContext.getString(R.string.notification_backup_something_went_wrong, e.message)
            )
            return Result.failure()
        }
    }

    /** Queues the next backup from the saved frequency, time and day while backups stay on. */
    private suspend fun scheduleNextRun() {
        val isEnabled = settingsManager.autoBackupEnabledFlow.first()
        if (isEnabled) {
            val freq = settingsManager.backupFrequencyFlow.first()
            val time = settingsManager.backupTimeFlow.first()
            val day = settingsManager.backupDayFlow.first()
            backupScheduler.scheduleBackup(freq, time, day, forceReplace = true)
        }
    }

    /** Deletes all but the newest [keepCount] automatic backups in [dir]. */
    private fun deleteOldAutoBackups(dir: DocumentFile, keepCount: Int) {
        try {
            dir.listFiles()
                .filter { it.name?.startsWith(AUTO_BACKUP_FILE_NAME_PREFIX) == true }
                .sortedByDescending { it.lastModified() }
                .drop(keepCount)
                .forEach { it.delete() }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /** Deletes the half-written file of a run whose process died, so it never counts as a kept backup. */
    private fun deleteUnfinishedBackupFromLastRun() {
        val markerFile = unfinishedBackupMarkerFile()
        if (!markerFile.exists()) return
        val unfinishedBackupUri = Uri.parse(markerFile.readText())
        DocumentFile.fromSingleUri(applicationContext, unfinishedBackupUri)?.delete()
        markerFile.delete()
    }

    /** Saves the address of the backup file being written, for the next run to clean up if this process dies. */
    private fun rememberUnfinishedBackup(backupFileUri: Uri) {
        unfinishedBackupMarkerFile().writeText(backupFileUri.toString())
    }

    /** Drops the saved address once the backup file is complete or already deleted. */
    private fun forgetUnfinishedBackup() {
        unfinishedBackupMarkerFile().delete()
    }

    /** Points to the app-private file that holds the address of the backup being written. */
    private fun unfinishedBackupMarkerFile(): File =
        File(applicationContext.noBackupFilesDir, UNFINISHED_BACKUP_MARKER_FILE_NAME)

    private companion object {
        const val AUTO_BACKUP_FILE_NAME_PREFIX = "EmberrAutoBackup_"
        const val UNFINISHED_BACKUP_MARKER_FILE_NAME = "unfinished_auto_backup_uri.txt"
    }
}
