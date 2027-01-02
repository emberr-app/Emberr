// Checks that a set of data that was closed can't be written to by something left over.
package com.emberr.data.local.room

import com.emberr.data.local.room.entity.SpaceEntity
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.time.Duration.Companion.seconds

/** Uses a database file, because one in memory has other connections than the app's. */
class CloseDatabaseTest {

    private val folder: File = Files.createTempDirectory("emberr-close-database").toFile()
    private val databaseFile = File(folder, "emberr_database.db")

    /** Removes the folder of the test. */
    @AfterTest
    fun deleteFolder() {
        folder.deleteRecursively()
    }

    /** Keeps what was written before, and refuses an object of the old side that writes late. */
    @Test
    fun aClosedDatabaseKeepsItsDataAndTakesNoMoreWrites() = runBlocking {
        val closedDatabase = getRoomDatabase(getDatabaseBuilder(databaseFile))
        val spaceDaoOfClosedDatabase = closedDatabase.spaceDao()
        spaceDaoOfClosedDatabase.insertOrUpdateSpace(SpaceEntity(spaceId = "before", displayName = "Before", createdAt = 1L))

        withTimeout(10.seconds) { closedDatabase.closeOnceIdle() }

        assertFails { spaceDaoOfClosedDatabase.insertOrUpdateSpace(SpaceEntity(spaceId = "after", displayName = "After", createdAt = 2L)) }
        val reopenedDatabase = getRoomDatabase(getDatabaseBuilder(databaseFile))
        assertEquals(listOf("before"), reopenedDatabase.spaceDao().getAllSpacesOnce().map { it.spaceId })
        reopenedDatabase.close()
    }
}
