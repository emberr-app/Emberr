package com.emberr.domain.selfhost.sync

import com.emberr.data.local.room.entity.ACCOUNT_SPACE_ID
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.data.local.room.entity.SelfHostDeletedNoteEntity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NoteManifestEntriesTest {

    private fun dailyEntry(spaceId: String, dateString: String, updatedAt: Long) = SelfHostManifestEntry(
        entryId = dailyManifestEntryId(spaceId, dateString),
        entryType = SelfHostEntryType.DAILY,
        spaceId = spaceId,
        updatedAt = updatedAt,
        dateString = dateString
    )

    private fun accountDailyNote(noteId: String, dateString: String, updatedAt: Long) = NoteMetadataEntity(
        noteId = noteId,
        title = "Daily: $dateString",
        folderId = null,
        isDaily = true,
        dateString = dateString,
        createdAt = 1L,
        updatedAt = updatedAt,
        filePath = "",
        selfHostSyncedAt = updatedAt,
        spaceId = ACCOUNT_SPACE_ID
    )

    private fun plainNote(noteId: String, updatedAt: Long) = NoteMetadataEntity(
        noteId = noteId,
        title = noteId,
        folderId = null,
        isDaily = false,
        dateString = null,
        createdAt = 1L,
        updatedAt = updatedAt,
        filePath = ""
    )

    private fun dailyTombstone(noteId: String, dateString: String) = SelfHostDeletedNoteEntity(
        noteId = noteId,
        isDaily = true,
        dateString = dateString,
        deletedAt = 2000L,
        spaceId = ACCOUNT_SPACE_ID
    )

    @Test
    fun aDeletedDayThatNeverReachedTheServerNeedsNoFileDeleteButOneTheServerListsDoes() {
        val serverEntries = listOf(
            dailyEntry(ACCOUNT_SPACE_ID, "2026-11-20", updatedAt = 1000L),
            dailyEntry(ACCOUNT_SPACE_ID, "2026-11-22", updatedAt = 1000L).copy(isDeleted = true)
        )
        val tombstones = listOf(
            dailyTombstone("on-server", "2026-11-20"),
            dailyTombstone("never-sent", "2026-11-21"),
            dailyTombstone("already-deleted-there", "2026-11-22")
        )

        assertEquals(setOf("on-server"), noteIdsWhoseFileTheServerStillLists(tombstones, serverEntries))
    }

    private fun manifestWithDeletedGroceriesAndLocalNoteEditedAt(updatedAt: Long): List<Pair<String, Boolean>> {
        val deletion = SelfHostManifestEntry(
            entryId = "groceries",
            entryType = SelfHostEntryType.NOTE,
            updatedAt = 1000L,
            isDeleted = true
        )

        return buildNoteManifestEntries(
            serverEntries = listOf(deletion),
            localNotes = listOf(plainNote("groceries", updatedAt)),
            localTombstones = emptyList(),
            mediaFileNamesByNoteId = emptyMap(),
            noteIdsStillWaitingToUpload = emptySet(),
            oldSpaceDailyVersionsMergedHere = emptyMap()
        ).entries.map { it.entryId to it.isDeleted }
    }

    @Test
    fun oldSpaceDailyEntriesMergedHereAreRetiredWithoutEverDeletingTheAccountDailyNote() {
        val mergedDate = "2026-10-20"
        val keptOldNoteIdDate = "2026-10-21"
        val editedAfterMergeDate = "2026-10-22"
        val serverEntries = listOf(
            dailyEntry("work", mergedDate, updatedAt = 100L),
            dailyEntry(ACCOUNT_SPACE_ID, mergedDate, updatedAt = 150L),
            dailyEntry("personal", keptOldNoteIdDate, updatedAt = 200L),
            dailyEntry("work", editedAfterMergeDate, updatedAt = 400L)
        )
        val localNotes = listOf(
            accountDailyNote("account-daily", mergedDate, updatedAt = 150L),
            accountDailyNote("personal-daily", keptOldNoteIdDate, updatedAt = 200L),
            accountDailyNote("work-daily", editedAfterMergeDate, updatedAt = 300L)
        )

        val entries = buildNoteManifestEntries(
            serverEntries = serverEntries,
            localNotes = localNotes,
            localTombstones = emptyList(),
            mediaFileNamesByNoteId = emptyMap(),
            noteIdsStillWaitingToUpload = emptySet(),
            oldSpaceDailyVersionsMergedHere = mapOf(
                dailyManifestEntryId("work", mergedDate) to 100L,
                dailyManifestEntryId("personal", keptOldNoteIdDate) to 200L,
                dailyManifestEntryId("work", editedAfterMergeDate) to 300L
            )
        ).entries
        val entriesById = entries.associateBy { it.entryId }

        assertTrue(entriesById.getValue(dailyManifestEntryId("work", mergedDate)).isDeleted)
        assertTrue(entriesById.getValue(dailyManifestEntryId("personal", keptOldNoteIdDate)).isDeleted)
        assertEquals(false, entriesById.getValue(dailyManifestEntryId("work", editedAfterMergeDate)).isDeleted)
        listOf(mergedDate, keptOldNoteIdDate, editedAfterMergeDate).forEach { dateString ->
            val accountEntries = entries.filter { it.entryId == dailyManifestEntryId(ACCOUNT_SPACE_ID, dateString) }
            assertEquals(listOf(false), accountEntries.map { it.isDeleted }, "account daily note for $dateString")
        }
    }

    @Test
    fun aDeletedEventOnTheServerIsNotListedAmongTheNoteEntries() {
        val deletedEvent = SelfHostManifestEntry(
            entryId = "dentist",
            entryType = SelfHostEntryType.EVENT,
            spaceId = ACCOUNT_SPACE_ID,
            updatedAt = 1000L,
            isDeleted = true
        )

        val entries = buildNoteManifestEntries(
            serverEntries = listOf(deletedEvent),
            localNotes = emptyList(),
            localTombstones = emptyList(),
            mediaFileNamesByNoteId = emptyMap(),
            noteIdsStillWaitingToUpload = emptySet(),
            oldSpaceDailyVersionsMergedHere = emptyMap()
        ).entries

        assertEquals(emptyList<SelfHostManifestEntry>(), entries)
    }

    @Test
    fun aNoteEditedAfterItWasDeletedElsewhereComesBackIntoTheListWithoutItsDeletion() {
        assertEquals(listOf("groceries" to false), manifestWithDeletedGroceriesAndLocalNoteEditedAt(updatedAt = 1005L))
    }

    @Test
    fun aNoteEditedBeforeItWasDeletedElsewhereStaysDeletedInTheList() {
        assertEquals(listOf("groceries" to true), manifestWithDeletedGroceriesAndLocalNoteEditedAt(updatedAt = 995L))
    }
}
