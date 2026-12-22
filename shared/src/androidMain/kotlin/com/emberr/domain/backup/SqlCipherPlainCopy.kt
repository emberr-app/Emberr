// Writes a decrypted copy of the encrypted app database for backups.
package com.emberr.domain.backup

import com.emberr.core.security.SqlCipherRuntime
import com.emberr.data.local.room.AppDatabase
import net.zetetic.database.sqlcipher.SQLiteDatabase
import java.io.File

/** Exports the app database into [destination] as plain SQLite through a separate connection, so Room's own connection is never reset. */
fun exportPlainSqliteCopy(appDatabase: AppDatabase, databasePassphrase: ByteArray, destination: File) {
    val liveDatabasePath = checkNotNull(appDatabase.openHelper.writableDatabase.path) { "The app database has no file path" }
    val openFlagsThatLetAttachCreateTheCopy = SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.CREATE_IF_NECESSARY
    val exportConnection = SQLiteDatabase.openDatabase(
        liveDatabasePath,
        SqlCipherRuntime.asRawKey(databasePassphrase),
        null,
        openFlagsThatLetAttachCreateTheCopy,
        null
    )
    try {
        exportConnection.execSQL("ATTACH DATABASE '${destination.absolutePath}' AS plaintext KEY ''")
        exportConnection.query("SELECT sqlcipher_export('plaintext')").use { it.moveToFirst() }
    } finally {
        exportConnection.close()
    }
}
