// Remembers which notes are open as tabs on the phone, for each space on this device.
package com.emberr.domain.notetabs

import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.space.ActiveSpaceStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Reads and saves the note tabs, and lets every screen showing them follow a change at once. */
@OptIn(ExperimentalCoroutinesApi::class)
class NoteTabsStore(
    private val settingsManager: SettingsManager,
    private val activeSpaceStore: ActiveSpaceStore,
    private val noteRepository: NoteRepository
) {
    private val noteIdsBySpaceId = MutableStateFlow<Map<String, List<String>>>(emptyMap())

    /** Watches the notes open as tabs in the space on screen, the last used first. */
    val tabNotes: Flow<List<NoteMetadataEntity>> = activeSpaceStore.activeSpaceId.flatMapLatest { spaceId ->
        noteIdsIn(spaceId).flatMapLatest { noteIds ->
            noteRepository.observeNotesByIds(noteIds).map { notes -> showableTabNotes(noteIds, notes, spaceId) }
        }
    }

    /** Puts a note first in the tabs of its space, adding it when it has no tab. */
    suspend fun addOrMoveToFront(noteId: String) {
        val note = noteRepository.getNoteById(noteId) ?: return
        if (!note.canBeTab()) return
        change(note.spaceId) { noteIds -> noteIds.withLastUsedNote(noteId) }
    }

    /** Closes the tab of a note in the space on screen; the note itself stays. */
    fun close(noteId: String) {
        change(activeSpaceStore.currentActiveSpaceId()) { noteIds -> noteIds - noteId }
    }

    /** Closes every tab of the space on screen; the notes themselves stay. */
    fun closeAll() {
        change(activeSpaceStore.currentActiveSpaceId()) { emptyList() }
    }

    /** Watches the ids of the notes open as tabs in a space. */
    private fun noteIdsIn(spaceId: String): Flow<List<String>> {
        loadIfNeeded(spaceId)
        return noteIdsBySpaceId.map { noteIds -> noteIds[spaceId].orEmpty() }.distinctUntilChanged()
    }

    /** Applies a change to the tabs of a space and saves the result. */
    private fun change(spaceId: String, update: (List<String>) -> List<String>) {
        loadIfNeeded(spaceId)
        val updatedNoteIds = noteIdsBySpaceId.updateAndGet { noteIds ->
            noteIds + (spaceId to update(noteIds[spaceId].orEmpty()))
        }
        settingsManager.saveNoteTabsJson(spaceId, encodeNoteTabs(updatedNoteIds.getValue(spaceId)))
    }

    /** Reads the saved tabs of a space the first time they are needed. */
    private fun loadIfNeeded(spaceId: String) {
        if (spaceId in noteIdsBySpaceId.value) return
        val savedNoteIds = decodeNoteTabs(settingsManager.getNoteTabsJson(spaceId))
        noteIdsBySpaceId.update { noteIds -> if (spaceId in noteIds) noteIds else noteIds + (spaceId to savedNoteIds) }
    }
}

/** Writes the ids of the open notes as JSON. */
internal fun encodeNoteTabs(noteIds: List<String>): String = Json.encodeToString(noteIds)

/** Reads the ids of the open notes; missing or damaged text gives no tabs. */
internal fun decodeNoteTabs(rawJson: String?): List<String> {
    if (rawJson == null) return emptyList()
    return try {
        Json.decodeFromString<List<String>>(rawJson)
    } catch (_: SerializationException) {
        emptyList()
    }
}
