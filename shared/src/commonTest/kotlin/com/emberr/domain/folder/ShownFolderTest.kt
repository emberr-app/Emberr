// Checks that notes and subfolders of a deleted folder are shown at the top level while the others stay in their folder.
package com.emberr.domain.folder

import com.emberr.data.local.room.entity.FolderEntity
import com.emberr.data.local.room.entity.SpaceEntity
import com.emberr.domain.move.NoteTarget
import com.emberr.domain.move.destinationsInSpace
import kotlin.test.Test
import kotlin.test.assertEquals

private const val SPACE_ID = "space"

/** Checks the shown folder rule on its own and in the Move to list. */
class ShownFolderTest {

    private val deletedFolder = folder("deleted", isDeleted = true)
    private val rescuedFolder = folder("rescued", parentFolderId = "deleted")
    private val work = folder("work")
    private val archive = folder("archive", parentFolderId = "work")
    private val folders = listOf(deletedFolder, rescuedFolder, work, archive)

    /** Builds a folder named after its id. */
    private fun folder(folderId: String, parentFolderId: String? = null, isDeleted: Boolean = false) =
        FolderEntity(folderId = folderId, name = folderId, parentFolderId = parentFolderId, createdAt = 1L, isDeleted = isDeleted, spaceId = SPACE_ID)

    /** Builds a note titled after its id. */
    private fun note(noteId: String, folderId: String) =
        NoteTarget(noteId = noteId, spaceId = SPACE_ID, title = noteId, folderId = folderId, parentNoteId = null, updatedAt = 0L)

    /** Checks the rule with a deleted, a missing and a live folder. */
    @Test
    fun onlyADeletedOrMissingFolderLeadsToTheTopLevel() {
        val liveFolderIds = liveFolderIdsBySpace(folders).getValue(SPACE_ID)

        assertEquals(null, shownFolderId("deleted", liveFolderIds))
        assertEquals(null, shownFolderId("missing", liveFolderIds))
        assertEquals("work", shownFolderId("work", liveFolderIds))
    }

    /** Checks the order of the Move to list when a note and a subfolder have a deleted parent. */
    @Test
    fun aRescuedFolderKeepsItsNotesAndARescuedNoteIsListedAtTheTopLevel() {
        val space = SpaceEntity(spaceId = SPACE_ID, displayName = "Personal", createdAt = 1L)
        val notes = listOf(note("orphan", "deleted"), note("inRescued", "rescued"), note("plan", "work"))

        val destinations = destinationsInSpace(space, folders, notes)

        assertEquals(
            listOf("top", "rescued", "inRescued", "work", "archive", "plan", "orphan"),
            destinations.map { destination -> destination.noteId ?: destination.folderId ?: "top" }
        )
    }
}
