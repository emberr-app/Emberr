// Loads the note list from storage and turns it into rows the widget can draw.
package com.emberr.presentation.widget.notelist

import com.emberr.data.local.room.dao.NoteDao
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.icons.emojiIconOrNull
import com.emberr.presentation.shared.components.loadNoteTitleNames
import com.emberr.presentation.widget.WidgetLog
import com.emberr.presentation.widget.WidgetNoteIconFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

private const val maximumNotesShown = 30
private const val maximumCharactersPerTitle = 120
private const val maximumCharactersPerSnippet = 120

class NoteListWidgetContentReader(
    private val noteDao: NoteDao,
    private val widgetNoteIconFiles: WidgetNoteIconFiles
) {

    fun observeNotes(): Flow<List<NoteMetadataEntity>> =
        noteDao.getAllNotesAcrossSpacesFlow()
            .flowOn(Dispatchers.IO)
            .catch { cause -> WidgetLog.e("Stopped observing the note list", cause) }

    suspend fun readContentOnce(spaceId: String): NoteListWidgetContent? =
        withContext(Dispatchers.IO) {
            val notes = try {
                noteDao.getRecentNotes(spaceId, maximumNotesShown)
            } catch (cause: Exception) {
                WidgetLog.e("Could not read the note list", cause)
                return@withContext null
            }
            buildContent(spaceId, notes)
        }

    suspend fun buildContent(spaceId: String, notes: List<NoteMetadataEntity>): NoteListWidgetContent {
        val noteTitleNames = loadNoteTitleNames()
        return NoteListWidgetContent(
            notes = notes.filter { note -> note.spaceId == spaceId }.take(maximumNotesShown).map { note ->
                val iconImage = widgetNoteIconFiles.imageFor(note.icon)
                NoteListWidgetRow(
                    noteId = note.noteId,
                    title = noteTitleNames.shown(note.title.trim()).take(maximumCharactersPerTitle),
                    snippet = note.snippet.trim().take(maximumCharactersPerSnippet),
                    icon = emojiIconOrNull(note.icon)?.trim()?.takeIf { it.isNotEmpty() },
                    iconImageAbsolutePath = iconImage?.absolutePath,
                    isIconImageTintable = iconImage?.isTintable == true
                )
            }
        )
    }
}
