// Exports a backup file on desktop.
package com.emberr.domain.backup.manual

import androidx.room.RoomDatabase
import androidx.room.execSQL
import androidx.room.useWriterConnection
import com.emberr.data.local.room.AppDatabase
import com.emberr.data.local.room.getDatabaseBuilder
import com.emberr.data.local.room.getRoomDatabase
import com.emberr.domain.credentials.CredentialVault
import java.io.File
import java.io.FileOutputStream

/** Writes the chosen content of one set of data into a backup file. */
class DesktopManualBackupExporter(
    private val appDatabase: AppDatabase,
    private val credentialVault: CredentialVault,
    private val mediaDirectory: File
) {

    /** Copies the database, keeps only the chosen content in the copy, and zips it with its media and keys. */
    suspend fun exportToZip(destinationFile: File, choice: BackupContentChoice) {
        val plainDbFile = File(System.getProperty("java.io.tmpdir"), "emberr_manual_export_temp_${System.nanoTime()}.db")
        val plainDbJournalFile = File(plainDbFile.path + "-journal")
        if (plainDbFile.exists()) plainDbFile.delete()

        try {
            appDatabase.useWriterConnection { connection ->
                connection.execSQL("VACUUM INTO '${plainDbFile.absolutePath}'")
            }
            check(plainDbFile.length() > 0L) { "VACUUM INTO produced an empty file" }
            val mediaFileNames = keepOnlyChosenContentInCopy(plainDbFile, choice)
            val credentialKeys = credentialVault.allReadableKeys()
            FileOutputStream(destinationFile).use { outputStream ->
                writeBackupZip(outputStream, plainDbFile, mediaDirectory, mediaFileNames, credentialKeys)
            }
        } finally {
            plainDbFile.delete()
            plainDbJournalFile.delete()
        }
    }

    private suspend fun keepOnlyChosenContentInCopy(plainDbFile: File, choice: BackupContentChoice): Set<String> {
        val copyDatabase = getRoomDatabase(
            getDatabaseBuilder(plainDbFile.absolutePath).setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
        )
        return try {
            copyDatabase.keepOnlySpacesForExport(choice.spaceIds, choice.includesDailyNotes, choice.includesCalendar)
        } finally {
            copyDatabase.close()
        }
    }
}
