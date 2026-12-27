// Decides which notes can be phone tabs, in what order, how many are kept, and when a tab's picture is too old.
package com.emberr.domain.notetabs

import com.emberr.data.local.room.entity.NoteKind
import com.emberr.data.local.room.entity.NoteMetadataEntity

internal const val MAX_NOTE_TABS = 20

/** True for notes, canvases and tables; daily pages, people and templates never become tabs. */
internal fun NoteMetadataEntity.canBeTab(): Boolean =
    !isDaily && !isTemplate && kind != NoteKind.PERSON

/** Puts the note first and drops the tabs used longest ago when there are too many. */
internal fun List<String>.withLastUsedNote(noteId: String): List<String> =
    (listOf(noteId) + (this - noteId)).take(MAX_NOTE_TABS)

/** Lists the notes in tab order, without deleted notes and notes moved to another space. */
internal fun showableTabNotes(
    noteIds: List<String>,
    notes: List<NoteMetadataEntity>,
    spaceId: String
): List<NoteMetadataEntity> {
    val notesById = notes.associateBy { note -> note.noteId }
    return noteIds
        .mapNotNull { noteId -> notesById[noteId] }
        .filter { note -> note.trashedAt == null && note.spaceId == spaceId }
}

/** True when the note was saved after its picture was taken, so the picture may show old content. */
internal fun isPictureOutdated(noteSavedAt: Long, pictureTakenAt: Long): Boolean = noteSavedAt > pictureTakenAt
