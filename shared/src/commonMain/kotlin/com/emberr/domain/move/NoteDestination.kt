// A place a note can be moved or copied to, the notes it can go into, the list of those places in one space, the place some notes already share, and one note's choices.
package com.emberr.domain.move

import com.emberr.data.local.room.entity.FolderEntity
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.data.local.room.entity.SpaceEntity
import com.emberr.domain.folder.shownFolderId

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

/** Lists the space's top level, then its live folders sorted by name with their notes after their subfolders and pages after their note; what sits in a deleted folder is listed at the top level, and notes in leftOutNoteIds and the pages inside them are skipped. */
fun destinationsInSpace(
    space: SpaceEntity,
    folders: List<FolderEntity>,
    notes: List<NoteTarget> = emptyList(),
    leftOutNoteIds: Set<String> = emptySet()
): List<NoteDestination> {
    val foldersInSpace = folders.filter { folder -> folder.spaceId == space.spaceId && !folder.isDeleted }
    val liveFolderIds = foldersInSpace.map { folder -> folder.folderId }.toSet()
    val foldersByParentId = foldersInSpace.groupBy { folder -> shownFolderId(folder.parentFolderId, liveFolderIds) }
    val notesInSpace = notes.filter { note -> note.spaceId == space.spaceId && note.noteId !in leftOutNoteIds }
    val notesByFolderId = notesInSpace
        .filter { note -> note.parentNoteId == null }
        .groupBy { note -> shownFolderId(note.folderId, liveFolderIds) }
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

/** Finds the listed folder with this id, or the top level when the folder is deleted or missing; null while nothing is listed. */
fun List<NoteDestination>.placeOfFolder(folderId: String?): NoteDestination? {
    val listedFolder = firstOrNull { destination -> destination.folderId != null && destination.folderId == folderId }
    if (listedFolder != null) return listedFolder
    return firstOrNull { destination -> destination.isSpaceTopLevel }
}

/** Finds the folder or top level every one of the notes is shown in, or null when they are shown in different ones. */
fun List<NoteDestination>.currentPlaceOf(notes: Collection<NoteMetadataEntity>): NoteDestination? {
    val savedFolderIds = notes.map { note -> note.folderId }.distinct()
    val places = savedFolderIds.map { folderId -> placeOfFolder(folderId) }.distinct()
    return places.singleOrNull()
}
