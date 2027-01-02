// Reads backup files on desktop.
package com.emberr.domain.backup.manual

import androidx.room.RoomDatabase
import com.emberr.data.local.room.getDatabaseBuilder
import com.emberr.data.local.room.getRoomDatabase
import java.io.File

/** Opens backup files; their media goes into the media folder of one set of data. */
class DesktopEmberrBackupFileReader(private val mediaDirectory: File) : EmberrBackupFileReader {

    /** Opens the backup at this path. */
    override suspend fun readBackupFile(location: String): EmberrBackupFile =
        openEmberrBackupZip(
            pickedName = File(location).name,
            zipFileOnDisk = File(location),
            temporaryDatabaseFile = File(System.getProperty("java.io.tmpdir"), "emberr_backup_import_${System.nanoTime()}.db"),
            mediaDirectory = mediaDirectory,
            openDatabaseCopy = { databasePath ->
                getRoomDatabase(getDatabaseBuilder(databasePath).setJournalMode(RoomDatabase.JournalMode.TRUNCATE))
            }
        )
}
