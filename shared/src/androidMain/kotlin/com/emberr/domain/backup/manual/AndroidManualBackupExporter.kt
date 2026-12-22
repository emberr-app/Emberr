// Builds Emberr backup zips on Android, for both manual exports and automatic backups.
package com.emberr.domain.backup.manual

import android.content.Context
import android.net.Uri
import androidx.room.RoomDatabase
import com.emberr.data.local.room.AppDatabase
import com.emberr.data.local.room.getDatabaseBuilder
import com.emberr.data.local.room.getRoomDatabase
import com.emberr.domain.backup.exportPlainSqliteCopy
import com.emberr.domain.credentials.CredentialVault
import java.io.File
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.message_backup_could_not_open_file_for_saving

/** Writes the chosen notes, calendar, media and saved credentials into a backup zip. */
class AndroidManualBackupExporter(
    private val context: Context,
    private val appDatabase: AppDatabase,
    private val databasePassphrase: ByteArray,
    private val credentialVault: CredentialVault
) {

    /** Exports only the spaces and content picked in the export sheet. */
    suspend fun exportToZip(uri: Uri, choice: BackupContentChoice) {
        exportSpacesToZip(uri, choice, tempDatabaseFileName = "emberr_manual_export_temp.db")
    }

    /** Exports every space plus daily notes and the calendar, as automatic backups need. */
    suspend fun exportAllSpacesToZip(uri: Uri) {
        val allSpaceIds = appDatabase.spaceDao().getAllSpacesOnce().map { it.spaceId }.toSet()
        val everything = BackupContentChoice(allSpaceIds, includesDailyNotes = true, includesCalendar = true)
        exportSpacesToZip(uri, everything, tempDatabaseFileName = "emberr_export_temp.db")
    }

    /** Decrypts a temporary database copy, trims it to [choice] and zips it with its media into [uri]. */
    private suspend fun exportSpacesToZip(uri: Uri, choice: BackupContentChoice, tempDatabaseFileName: String) {
        val plainDbFile = File(context.cacheDir, tempDatabaseFileName)
        val plainDbJournalFile = File(context.cacheDir, "$tempDatabaseFileName-journal")
        plainDbFile.delete()
        plainDbJournalFile.delete()

        try {
            exportPlainSqliteCopy(appDatabase, databasePassphrase, plainDbFile)
            check(plainDbFile.length() > 0L) { "sqlcipher_export produced an empty file" }
            val mediaFileNames = keepOnlyChosenContentInCopy(plainDbFile, choice)
            val credentialKeys = credentialVault.allReadableKeys()
            val outputStream = context.contentResolver.openOutputStream(uri)
                ?: throw BackupFileException(Res.string.message_backup_could_not_open_file_for_saving)
            outputStream.use { writeBackupZip(it, plainDbFile, File(context.filesDir, "media"), mediaFileNames, credentialKeys) }
        } finally {
            plainDbFile.delete()
            plainDbJournalFile.delete()
        }
    }

    /** Removes unchosen content from the plain copy and returns the media file names still in use. */
    private suspend fun keepOnlyChosenContentInCopy(plainDbFile: File, choice: BackupContentChoice): Set<String> {
        val copyDatabase = getRoomDatabase(
            getDatabaseBuilder(context, plainDbFile.absolutePath).setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
        )
        return try {
            copyDatabase.keepOnlySpacesForExport(choice.spaceIds, choice.includesDailyNotes, choice.includesCalendar)
        } finally {
            copyDatabase.close()
        }
    }
}
