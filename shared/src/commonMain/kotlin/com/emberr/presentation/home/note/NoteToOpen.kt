package com.emberr.presentation.home.note

import com.emberr.data.local.room.entity.NoteKind
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.model.NoteContent
import com.emberr.domain.repository.NoteRepository

class PreloadedNote(val metadata: NoteMetadataEntity, val content: NoteContent?)

class NoteToOpen(val kind: NoteKind, val preloadedNote: PreloadedNote?)

suspend fun loadNoteToOpen(noteRepository: NoteRepository, noteId: String): NoteToOpen {
    val metadata = noteRepository.getNoteById(noteId) ?: return NoteToOpen(NoteKind.NOTE, preloadedNote = null)
    if (metadata.kind == NoteKind.CANVAS) return NoteToOpen(NoteKind.CANVAS, preloadedNote = null)
    return NoteToOpen(metadata.kind, PreloadedNote(metadata, noteRepository.getNoteContent(noteId)))
}
