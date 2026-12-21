// A place a note can be moved or copied to, the notes it can go into, the list of those places in one space, the place some notes already share, and one note's choices.
package com.emberr.domain.move

import com.emberr.data.local.room.entity.FolderEntity
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.data.local.room.entity.SpaceEntity

/** One place a note can go: a space's top level when folderId and noteId are null, a folder, or a note it becomes a page inside when noteId is set. */
data class NoteDestination(
    val spaceId: String,
    val spaceName: String,
    val folderId: String?,
    val folderName: String?,
    val noteId: String? = null,
    val noteTitle: String? = null
)

/** True for a space's top level, which is neither a folder nor a note. */
val NoteDestination.isSpaceTopLevel: Boolean get() = folderId == null && noteId == null

/** A note others can go into: its folder when it sits in the notes list, or the note it is a page inside, and when it was last edited. */
data class NoteTarget(
    val noteId: String,
    val spaceId: String,
    val title: String,
    val folderId: String?,
    val parentNoteId: String?,
    val updatedAt: Long
)

/** Where one note can go: the places in its own space, the one it sits in now, and the places in the other spaces. */
data class NoteDestinationChoices(
    val moveDestinations: List<NoteDestination>,
    val currentDestination: NoteDestination?,
    val otherSpaceDestinations: List<NoteDestination>
)

/** The choices while no note is loaded: nowhere to move or copy it. */
val NO_NOTE_DESTINATION_CHOICES = NoteDestinationChoices(emptyList(), currentDestination = null, emptyList())

/** Lists the space's top level, then its live folders sorted by name with their notes after their subfolders and pages after their note; notes in leftOutNoteIds and the pages inside them are skipped. */
fun destinationsInSpace(
    space: SpaceEntity,
    folders: List<FolderEntity>,
    notes: List<NoteTarget> = emptyList(),
    leftOutNoteIds: Set<String> = emptySet()
): List<NoteDestination> {
    val foldersByParentId = folders
        .filter { folder -> folder.spaceId == space.spaceId && !folder.isDeleted }
        .groupBy { folder -> folder.parentFolderId }
    val notesInSpace = notes.filter { note -> note.spaceId == space.spaceId && note.noteId !in leftOutNoteIds }
    val notesByFolderId = notesInSpace.filter { note -> note.parentNoteId == null }.groupBy { note -> note.folderId }
    val pagesByParentNoteId = notesInSpace.filter { note -> note.parentNoteId != null }.groupBy { note -> note.parentNoteId }
    val addedNoteIds = HashSet<String>()
    val destinations = mutableListOf(
        NoteDestination(space.spaceId, space.displayName, folderId = null, folderName = null)
    )

    /** Adds the note, then the pages inside it, skipping a note already added so a loop of pages can't repeat forever. */
    fun addNote(note: NoteTarget) {
        if (!addedNoteIds.add(note.noteId)) return
        destinations += NoteDestination(space.spaceId, space.displayName, folderId = null, folderName = null, note.noteId, note.title)
        for (page in pagesByParentNoteId[note.noteId].orEmpty().sortedBy { it.title.lowercase() }) addNote(page)
    }

    /** Adds the folders inside parentFolderId, each followed by its own subfolders and then its notes. */
    fun addFoldersInside(parentFolderId: String?) {
        for (folder in foldersByParentId[parentFolderId].orEmpty().sortedBy { it.name.lowercase() }) {
            destinations += NoteDestination(space.spaceId, space.displayName, folder.folderId, folder.name)
            addFoldersInside(folder.folderId)
            for (note in notesByFolderId[folder.folderId].orEmpty().sortedBy { it.title.lowercase() }) addNote(note)
        }
    }

    addFoldersInside(parentFolderId = null)
    for (note in notesByFolderId[null].orEmpty().sortedBy { it.title.lowercase() }) addNote(note)
    return destinations
}

/** Finds the folder or top level every one of the notes already sits in, or null when they sit in different folders. */
fun List<NoteDestination>.currentPlaceOf(notes: Collection<NoteMetadataEntity>): NoteDestination? {
    if (notes.isEmpty()) return null
    val folderId = notes.first().folderId
    if (notes.any { note -> note.folderId != folderId }) return null
    return firstOrNull { destination -> destination.noteId == null && destination.folderId == folderId }
}
