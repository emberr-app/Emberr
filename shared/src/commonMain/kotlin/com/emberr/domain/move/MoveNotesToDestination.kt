// Moves notes or table rows to a folder of their own space or into a note there, without letting a failed save crash the caller.
package com.emberr.domain.move

import com.emberr.domain.duplicate.isLiveTableRow
import com.emberr.domain.repository.NoteRepository
import kotlinx.coroutines.CancellationException

/** Moves each note to the destination folder or top level, or into the destination note as a page, turning table rows into pages, and returns whether every move worked, printing failures instead of throwing them. */
suspend fun NoteRepository.moveNotesTo(noteIds: Collection<String>, destination: NoteDestination): Boolean {
    var everyMoveWorked = true
    for (noteId in noteIds) {
        try {
            val isMoved = moveNoteTo(noteId, destination)
            if (!isMoved) everyMoveWorked = false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
            everyMoveWorked = false
        }
    }
    return everyMoveWorked
}

/** Moves one note to the destination, a table row becoming a page there, and returns false when the note is gone, the destination is in another space, or the move is refused. */
private suspend fun NoteRepository.moveNoteTo(noteId: String, destination: NoteDestination): Boolean {
    val note = getNoteById(noteId) ?: return false
    if (note.spaceId != destination.spaceId) return false
    val parentNoteId = destination.noteId
    if (parentNoteId != null) return moveNoteIntoNote(noteId, parentNoteId)
    if (note.isLiveTableRow()) return turnDatabaseRowIntoPage(noteId, destination.spaceId, destination.folderId)
    moveNoteToFolder(noteId, destination.folderId)
    return true
}
