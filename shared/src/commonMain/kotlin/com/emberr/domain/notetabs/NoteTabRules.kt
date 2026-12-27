// The rules of the phone's tabs: which notes can be tabs, their order and limit, closing and reopening them, and when a picture is too old.
package com.emberr.domain.notetabs

import com.emberr.data.local.room.entity.NoteKind
import com.emberr.data.local.room.entity.NoteMetadataEntity

internal const val MAX_NOTE_TABS = 20

/** Which tabs to close, seen from the tab that was picked. */
enum class NoteTabsToClose { THIS, OTHERS }

/** A closed tab with the place it had, so it can be put back there. */
internal data class ClosedNoteTab(val noteId: String, val position: Int)

/** True for notes, canvases and tables; daily pages, people and templates never become tabs. */
internal fun NoteMetadataEntity.canBeTab(): Boolean =
    !isDaily && !isTemplate && kind != NoteKind.PERSON

/** True when the note is not in the trash and belongs to the space. */
internal fun NoteMetadataEntity.canShowAsTabIn(spaceId: String): Boolean =
    trashedAt == null && this.spaceId == spaceId

/** Puts the note first and drops the tabs used longest ago when there are too many. */
internal fun List<String>.withLastUsedNote(noteId: String): List<String> =
    (listOf(noteId) + (this - noteId)).take(MAX_NOTE_TABS)

/** Lists the tabs to close with their places, in tab order; none when the picked tab is already gone. */
internal fun List<String>.placesOfTabsToClose(pickedNoteId: String, tabsToClose: NoteTabsToClose): List<ClosedNoteTab> {
    val pickedPosition = indexOf(pickedNoteId)
    if (pickedPosition < 0) return emptyList()
    return withPlaces().filter { tab ->
        when (tabsToClose) {
            NoteTabsToClose.THIS -> tab.position == pickedPosition
            NoteTabsToClose.OTHERS -> tab.position != pickedPosition
        }
    }
}

/** Lists every tab with its place. */
internal fun List<String>.withPlaces(): List<ClosedNoteTab> =
    mapIndexed { position, noteId -> ClosedNoteTab(noteId, position) }

/** Puts a closed tab back in its old place, or as near to it as the tabs allow; a note that is open again stays where it is. */
internal fun List<String>.withReopenedTab(closedTab: ClosedNoteTab): List<String> {
    if (closedTab.noteId in this) return this
    val position = closedTab.position.coerceAtMost(size).coerceAtMost(MAX_NOTE_TABS - 1)
    return (take(position) + closedTab.noteId + drop(position)).take(MAX_NOTE_TABS)
}

/** Lists the notes in tab order, without deleted notes and notes moved to another space. */
internal fun showableTabNotes(
    noteIds: List<String>,
    notes: List<NoteMetadataEntity>,
    spaceId: String
): List<NoteMetadataEntity> {
    val notesById = notes.associateBy { note -> note.noteId }
    return noteIds
        .mapNotNull { noteId -> notesById[noteId] }
        .filter { note -> note.canShowAsTabIn(spaceId) }
}

/** True when the note was saved after its picture was taken, so the picture may show old content. */
internal fun isPictureOutdated(noteSavedAt: Long, pictureTakenAt: Long): Boolean = noteSavedAt > pictureTakenAt
