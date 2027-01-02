// Opens the app database on desktop.
package com.emberr.data.local.room

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import java.io.File

/** Prepares to open the database in this file, creating the folder around it when it is missing. */
fun getDatabaseBuilder(databaseFile: File): RoomDatabase.Builder<AppDatabase> {
    databaseFile.parentFile?.mkdirs()
    return getDatabaseBuilder(databaseFile.absolutePath)
}

/** Prepares to open the database at this path. */
fun getDatabaseBuilder(dbFilePath: String): RoomDatabase.Builder<AppDatabase> {
    return Room.databaseBuilder<AppDatabase>(
        name = dbFilePath
    )
}

actual fun getRoomDatabase(builder: RoomDatabase.Builder<AppDatabase>): AppDatabase {
    return builder
        .setDriver(BundledSQLiteDriver())
        .addMigrations(GiveBlocksPositionsMigration, SeparateCalendarEventsFromTasksMigration)
        .build()
}