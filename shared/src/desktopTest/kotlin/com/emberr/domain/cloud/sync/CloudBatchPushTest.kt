// Checks that notes and events sent to Emberr Cloud in batches lose no edit and leave nothing out.
package com.emberr.domain.cloud.sync

import com.emberr.data.local.room.entity.CalendarEventEntity
import com.emberr.data.local.room.entity.DEFAULT_SPACE_ID
import com.emberr.domain.cloud.api.CloudBlobTransferException
import com.emberr.domain.cloud.sync.batch.CloudBatchItem
import com.emberr.domain.cloud.sync.batch.MAX_ITEMS_PER_BATCH
import com.emberr.domain.cloud.sync.batch.takeNextBatch
import com.emberr.domain.database.databaseNoteId
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

private const val DATABASE_ID = "books"
private const val FIRST_LINE_POSITION = "V"
private const val SECOND_LINE_POSITION = "X"
private const val MORE_THAN_THE_LARGEST_EVENT = 1024 * 1024 + 1

/** An item that is nothing but an id and a size. */
private class SizedItem(override val itemId: String, override val sizeInBatch: Long) : CloudBatchItem

/** Syncs test devices against one fake server. */
class CloudBatchPushTest {

    private val server = FakeCloudServer()
    private val devices = mutableListOf<CloudSyncTestDevice>()

    /** Closes every device's in-memory database. */
    @AfterTest
    fun closeDatabases() {
        devices.forEach { device -> device.appDatabase.close() }
    }

    /** Two devices edit different lines of one note while the second also has a new note to send. */
    @Test
    fun aConflictInsideABatchKeepsBothEditsAndTheOtherNotesAreSaved() = runTest {
        val laptop = newDevice()
        val phone = newDevice()
        laptop.saveNote("shared", updatedAt = 100L)
        laptop.saveLine("shared", "first", FIRST_LINE_POSITION, "old first", updatedAt = 100L)
        laptop.saveLine("shared", "second", SECOND_LINE_POSITION, "old second", updatedAt = 100L)
        laptop.pushNotes()
        phone.pullNote(server.savedItem("shared"))
        phone.saveNote("shared", updatedAt = 200L)
        phone.saveLine("shared", "second", SECOND_LINE_POSITION, "phone edit", updatedAt = 200L)
        phone.pushNotes()
        laptop.saveNote("shared", updatedAt = 300L)
        laptop.saveLine("shared", "first", FIRST_LINE_POSITION, "laptop edit", updatedAt = 300L)
        laptop.saveNote("other", updatedAt = 300L)

        val counts = laptop.pushNotes()

        val bothEdits = mapOf("first" to "laptop edit", "second" to "phone edit")
        assertEquals(2, counts.sentCount)
        assertEquals(300L, laptop.cloudSyncedAtOf("other"))
        assertEquals(bothEdits, laptop.linesOf("shared"))
        val tablet = newDevice()
        tablet.pullNote(server.savedItem("shared"))
        assertEquals(bothEdits, tablet.linesOf("shared"))
    }

    /** The page's key is locked by the database note's key, so the database note must be saved first. */
    @Test
    fun aNewDatabaseNoteAndItsPageAreBothSentInOnePass() = runTest {
        val databaseNote = databaseNoteId(DATABASE_ID)
        val device = newDevice()
        device.saveNote("page", updatedAt = 200L, databaseId = DATABASE_ID)
        device.saveNote(databaseNote, updatedAt = 200L, databaseId = DATABASE_ID)

        val counts = device.pushNotes()

        assertEquals(listOf(databaseNote, "page"), server.committedBatches.flatten().map { it.itemId })
        assertEquals(DEFAULT_SPACE_ID, server.savedItem(databaseNote).parentId)
        assertEquals(databaseNote, server.savedItem("page").parentId)
        assertEquals(0, counts.notSentCount)
    }

    /** Only the copy that was uploaded may count as synced. */
    @Test
    fun anEditMadeDuringTheUploadIsSentOnTheNextSync() = runTest {
        val device = newDevice()
        device.saveNote("note", updatedAt = 100L)
        device.saveLine("note", "line", FIRST_LINE_POSITION, "before", updatedAt = 100L)
        server.beforeFileIsStored = {
            device.saveNote("note", updatedAt = 200L)
            device.saveLine("note", "line", FIRST_LINE_POSITION, "edited during the upload", updatedAt = 200L)
        }
        device.pushNotes()
        assertEquals(100L, device.cloudSyncedAtOf("note"))
        server.beforeFileIsStored = {}

        device.pushNotes()

        val otherDevice = newDevice()
        otherDevice.pullNote(server.savedItem("note"))
        assertEquals(mapOf("line" to "edited during the upload"), otherDevice.linesOf("note"))
    }

    /** The other device already has the note, so the deletion in the old space must not remove it there. */
    @Test
    fun aNoteThatChangesSpaceLeavesTheOldOneAndOpensInTheNewOneOnAnotherDevice() = runTest {
        val laptop = newDevice()
        val phone = newDevice()
        saveAndSendNote(laptop)
        phone.pullNote(server.savedItem("note"))
        laptop.saveNote("note", updatedAt = 200L, spaceId = SECOND_TEST_SPACE_ID)

        laptop.pushNotes()

        val oldCopy = server.savedItem("note")
        val newCopy = server.savedItem("note", SECOND_TEST_SPACE_REF)
        assertTrue(oldCopy.deleted)
        assertEquals(SECOND_TEST_SPACE_ID, newCopy.parentId)
        assertEquals(200L, laptop.cloudSyncedAtOf("note"))
        phone.pullNotes(mapOf(DEFAULT_SPACE_ID to oldCopy, SECOND_TEST_SPACE_ID to newCopy))
        assertEquals(SECOND_TEST_SPACE_ID, phone.appDatabase.noteDao().getNoteById("note")?.spaceId)
        assertEquals(mapOf("line" to "text"), phone.linesOf("note"))
    }

    /** The old Cloud copy is already gone by then, so the note must wait on this device and go up later. */
    @Test
    fun aNoteThatChangesSpaceWhileStorageIsFullIsSentOnTheNextSync() = runTest {
        val device = newDevice()
        saveAndSendNote(device)
        device.saveNote("note", updatedAt = 200L, spaceId = SECOND_TEST_SPACE_ID)
        server.itemIdsRefusedAnUploadUrl += "note"

        val counts = device.pushNotes()

        assertEquals(CloudSyncResult.UploadsRefused(CloudUploadsRefusedReason.STORAGE_FULL), counts.passResult())
        assertTrue(server.savedItem("note").deleted)
        assertEquals(mapOf("line" to "text"), device.linesOf("note"))
        assertEquals(100L, device.cloudSyncedAtOf("note"))

        server.itemIdsRefusedAnUploadUrl.clear()
        device.pushNotes()

        assertEquals(200L, device.cloudSyncedAtOf("note"))
        val otherDevice = newDevice()
        otherDevice.pullNotes(mapOf(SECOND_TEST_SPACE_ID to server.savedItem("note", SECOND_TEST_SPACE_REF)))
        assertEquals(mapOf("line" to "text"), otherDevice.linesOf("note"))
    }

    /** The files that arrived must not be wasted, and the one that didn't must stay unsent. */
    @Test
    fun aFailedFileUploadStillSavesTheOtherNotesAndIsSentOnTheNextSync() = runTest {
        val device = newDevice()
        listOf("first", "failing", "last").forEach { noteId -> device.saveNote(noteId, updatedAt = 100L) }
        server.itemIdsWhoseUploadFails += "failing"

        assertFailsWith<CloudBlobTransferException> { device.pushNotes() }

        assertEquals(setOf("first", "last"), server.committedBatches.single().map { it.itemId }.toSet())
        assertEquals(100L, device.cloudSyncedAtOf("first"))
        assertEquals(100L, device.cloudSyncedAtOf("last"))
        assertEquals(0L, device.cloudSyncedAtOf("failing"))

        server.itemIdsWhoseUploadFails.clear()
        device.pushNotes()

        assertEquals(listOf("failing"), server.committedBatches.last().map { it.itemId })
        assertEquals(100L, device.cloudSyncedAtOf("failing"))
    }

    /** An event over the server's limit is counted, and the others still go in full batches. */
    @Test
    fun eventsAreSentAHundredAtATimeAndATooLargeOneStopsNoOther() = runTest {
        val device = newDevice()
        val eventIds = (1..MAX_ITEMS_PER_BATCH + 1).map { number -> "event-$number" }
        eventIds.forEach { eventId -> device.appDatabase.calendarEventDao().upsert(event(eventId)) }
        val tooLargeEvent = event("too-large").copy(description = "x".repeat(MORE_THAN_THE_LARGEST_EVENT))
        device.appDatabase.calendarEventDao().upsert(tooLargeEvent)

        val counts = device.pushEvents()

        assertEquals(listOf(MAX_ITEMS_PER_BATCH, 1), server.committedBatches.map { it.size })
        assertEquals(1, counts.notSentCount)
        val savedRows = device.appDatabase.cloudItemDao().getItemsInSpace(TEST_ACCOUNT_SPACE_REF)
        assertEquals(eventIds.toSet(), savedRows.map { it.itemId }.toSet())
    }

    /** Items after a full batch must stay unprepared, so they are read as late as possible. */
    @Test
    fun aBatchEndsWhenItIsFull() = runTest {
        val idsLeft = ArrayDeque(listOf("60", "50", "10"))
        val preparedIds = mutableListOf<String>()
        val batch = takeNextBatch(idsLeft, maxBatchSize = 100L) { localId ->
            preparedIds += localId
            SizedItem(itemId = localId, sizeInBatch = localId.toLong())
        }
        assertEquals(listOf("60", "50"), batch.map { it.itemId })
        assertEquals(listOf("60", "50"), preparedIds)
    }

    /** The server must never see one item id twice in a request. */
    @Test
    fun aBatchEndsBeforeARepeatedItemId() = runTest {
        val idsLeft = ArrayDeque(listOf("daily-1", "daily-2", "daily-3"))
        val batch = takeNextBatch(idsLeft, maxBatchSize = 100L) {
            SizedItem(itemId = "same-day", sizeInBatch = 1L)
        }
        assertEquals(1, batch.size)
        assertEquals(listOf("daily-2", "daily-3"), idsLeft.toList())
    }

    /** Puts a note with one line in the default space and in the Cloud. */
    private suspend fun saveAndSendNote(device: CloudSyncTestDevice) {
        device.saveNote("note", updatedAt = 100L)
        device.saveLine("note", "line", FIRST_LINE_POSITION, "text", updatedAt = 100L)
        device.pushNotes()
    }

    /** A device with an empty database, closed after the test. */
    private fun newDevice(): CloudSyncTestDevice = CloudSyncTestDevice(server).also { device -> devices += device }

    /** A short event that was never synced. */
    private fun event(eventId: String) = CalendarEventEntity(
        eventId = eventId,
        title = eventId,
        startDate = "2026-01-05",
        startTimestamp = 0L,
        createdAt = 100L,
        updatedAt = 100L
    )
}
