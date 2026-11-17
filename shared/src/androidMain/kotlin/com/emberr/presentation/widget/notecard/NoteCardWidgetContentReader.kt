// Loads one note's title, icon and cover for the card widget to draw.
package com.emberr.presentation.widget.notecard

import com.emberr.data.local.room.dao.NoteDao
import com.emberr.data.local.room.entity.NoteKind
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.icons.emojiIconOrNull
import com.emberr.domain.util.media.MediaStorageHelper
import com.emberr.presentation.shared.components.loadNoteTitleNames
import com.emberr.presentation.widget.WidgetLog
import com.emberr.presentation.widget.WidgetNoteIconFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class NoteCardWidgetContentReader(
    private val noteDao: NoteDao,
    private val mediaStorageHelper: MediaStorageHelper,
    private val widgetNoteIconFiles: WidgetNoteIconFiles
) {

    suspend fun readContentOnce(noteId: String): NoteCardWidgetContent? =
        withContext(Dispatchers.IO) {
            val note = try {
                noteDao.getNoteById(noteId)
            } catch (cause: Exception) {
                WidgetLog.e("Could not read the note behind the card", cause)
                return@withContext null
            }
            if (note == null || note.trashedAt != null) null else buildContent(note)
        }

    private suspend fun buildContent(note: NoteMetadataEntity): NoteCardWidgetContent {
        val isCanvas = note.kind == NoteKind.CANVAS
        val iconImage = widgetNoteIconFiles.imageFor(note.icon)
        return NoteCardWidgetContent(
            noteId = note.noteId,
            title = loadNoteTitleNames().shown(note.title.trim()),
            icon = emojiIconOrNull(note.icon)?.trim()?.takeIf { it.isNotEmpty() },
            isFavorite = note.isFavorite,
            isCanvas = isCanvas,
            coverImageAbsolutePath = note.coverImagePath?.let { path -> mediaStorageHelper.getAbsoluteMediaPath(path) },
            iconImageAbsolutePath = iconImage?.absolutePath,
            isIconImageTintable = iconImage?.isTintable == true
        )
    }
}
