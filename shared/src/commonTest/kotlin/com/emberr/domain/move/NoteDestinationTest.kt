// Checks the Move to list with notes: notes under their folders and pages under their notes, and the moved notes left out with every page inside them.
package com.emberr.domain.move

import com.emberr.data.local.room.entity.FolderEntity
import com.emberr.data.local.room.entity.SpaceEntity
import kotlin.test.Test
import kotlin.test.assertEquals

private const val SPACE_ID = "space"

/** Checks destinationsInSpace with notes. */
class NoteDestinationTest {

    private val space = SpaceEntity(spaceId = SPACE_ID, displayName = "Personal", createdAt = 1L)
    private val work = FolderEntity(folderId = "work", name = "Work", parentFolderId = null, createdAt = 1L, spaceId = SPACE_ID)
    private val archive = FolderEntity(folderId = "archive", name = "Archive", parentFolderId = "work", createdAt = 1L, spaceId = SPACE_ID)

    /** Builds a note in a folder, or a page inside parentNoteId. */
    private fun target(noteId: String, folderId: String? = null, parentNoteId: String? = null) =
        NoteTarget(noteId = noteId, spaceId = SPACE_ID, title = noteId, folderId = folderId, parentNoteId = parentNoteId, updatedAt = 0L)

    /** Lists each destination as its note or folder id, with "top" for the space's top level. */
    private fun List<NoteDestination>.ids(): List<String> =
        map { destination -> destination.noteId ?: destination.folderId ?: "top" }

    @Test
    fun notesFollowTheirFolderSubfoldersAndPagesFollowTheirNote() {
        val notes = listOf(target("plan", folderId = "work"), target("steps", parentNoteId = "plan"), target("ideas"))

        val destinations = destinationsInSpace(space, listOf(work, archive), notes)

        assertEquals(listOf("top", "work", "archive", "plan", "steps", "ideas"), destinations.ids())
    }

    @Test
    fun aMovedNoteIsLeftOutWithEveryPageInsideIt() {
        val notes = listOf(
            target("plan", folderId = "work"),
            target("steps", parentNoteId = "plan"),
            target("details", parentNoteId = "steps"),
            target("ideas")
        )

        val destinations = destinationsInSpace(space, listOf(work), notes, leftOutNoteIds = setOf("plan"))

        assertEquals(listOf("top", "work", "ideas"), destinations.ids())
    }
}
