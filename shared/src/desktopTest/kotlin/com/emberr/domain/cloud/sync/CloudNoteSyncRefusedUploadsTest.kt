// Checks that full storage in the middle of a note batch keeps what was accepted and stops only new uploads.
package com.emberr.domain.cloud.sync

import com.emberr.data.local.room.entity.CloudItemEntity
import com.emberr.data.local.room.entity.DEFAULT_SPACE_ID
import com.emberr.data.local.room.entity.SelfHostDeletedNoteEntity
import com.emberr.domain.cloud.keys.CloudItemType
import com.emberr.domain.database.databaseNoteId
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val DATABASE_ID = "books"

/** Sends notes to a fake server whose storage fills up. */
class CloudNoteSyncRefusedUploadsTest {

    private val server = FakeCloudServer()
    private val device = CloudSyncTestDevice(server)

    /** Closes the device's in-memory database. */
    @AfterTest
    fun closeDatabase() {
        device.appDatabase.close()
    }

    /** One note is saved, one gets no link and one is refused at commit; the database's page is never asked for. */
    @Test
    fun fullStorageKeepsAcceptedNotesAndStopsLaterOnesButADeletionStillGoesUp() = runTest {
        val databaseNote = databaseNoteId(DATABASE_ID)
        device.saveNote("accepted", updatedAt = 200L)
        device.saveNote("without-link", updatedAt = 200L)
        device.saveNote(databaseNote, updatedAt = 200L, databaseId = DATABASE_ID)
        device.saveNote("page", updatedAt = 200L, databaseId = DATABASE_ID)
        saveDeletionOfASyncedNote("gone")
        server.itemIdsRefusedAnUploadUrl += "without-link"
        server.itemIdsRefusedAtCommit += databaseNote

        val counts = device.pushNotes()

        assertEquals(1, server.requestsSent.count { it.endsWith("/upload-urls") })
        assertEquals(setOf("accepted", databaseNote), server.committedBatches.single().map { it.itemId }.toSet())
        assertTrue("DELETE localhost/v1/spaces/$TEST_SPACE_REF/items/gone" in server.requestsSent)
        assertEquals(CloudSyncResult.UploadsRefused(CloudUploadsRefusedReason.STORAGE_FULL), counts.passResult())
        assertEquals(200L, device.cloudSyncedAtOf("accepted"))
        assertEquals(0L, device.cloudSyncedAtOf("without-link"))
        assertEquals(0L, device.cloudSyncedAtOf(databaseNote))
        assertEquals(0L, device.cloudSyncedAtOf("page"))
        assertTrue(device.appDatabase.cloudItemDao().getItemsInSpace(TEST_SPACE_REF).single { it.itemId == "gone" }.isDeleted)
    }

    /** Records a note that is still in the Cloud but was deleted on this device. */
    private suspend fun saveDeletionOfASyncedNote(noteId: String) {
        device.appDatabase.selfHostDeletedNoteDao().upsertTombstone(
            SelfHostDeletedNoteEntity(noteId = noteId, isDaily = false, dateString = null, deletedAt = 300L)
        )
        device.appDatabase.cloudItemDao().upsertItem(
            CloudItemEntity(
                spaceRef = TEST_SPACE_REF,
                itemId = noteId,
                itemType = CloudItemType.NOTE.name,
                localId = noteId,
                parentId = DEFAULT_SPACE_ID,
                encryptedKey = null,
                encryptedKeyNonce = null,
                revision = 5L,
                syncedUpdatedAt = 50L,
                isDeleted = false
            )
        )
    }
}
