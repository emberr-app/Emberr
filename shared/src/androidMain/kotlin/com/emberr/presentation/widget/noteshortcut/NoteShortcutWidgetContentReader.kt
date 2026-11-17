// Loads one note's name and icon for the widget to draw.
package com.emberr.presentation.widget.noteshortcut

import com.emberr.data.local.room.dao.NoteDao
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.icons.emojiIconOrNull
import com.emberr.presentation.shared.components.loadNoteTitleNames
import com.emberr.presentation.widget.WidgetLog
import com.emberr.presentation.widget.WidgetNoteIconFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class NoteShortcutWidgetContentReader(
    private val noteDao: NoteDao,
    private val widgetNoteIconFiles: WidgetNoteIconFiles
) {

    suspend fun readContentOnce(noteId: String): NoteShortcutWidgetContent? =
        withContext(Dispatchers.IO) {
            val note = try {
                noteDao.getNoteById(noteId)
            } catch (cause: Exception) {
                WidgetLog.e("Could not read the note behind the shortcut", cause)
                return@withContext null
            }
            if (note == null || note.trashedAt != null) null else buildContent(note)
        }

    suspend fun buildContent(note: NoteMetadataEntity): NoteShortcutWidgetContent {
        val iconImage = widgetNoteIconFiles.imageFor(note.icon)
        return NoteShortcutWidgetContent(
            noteId = note.noteId,
            title = loadNoteTitleNames().shown(note.title.trim()),
            icon = emojiIconOrNull(note.icon)?.trim()?.takeIf { it.isNotBlank() },
            iconImageAbsolutePath = iconImage?.absolutePath,
            isIconImageTintable = iconImage?.isTintable == true
        )
    }
}
