// Remembers which notes are open as tabs on the phone and which tabs were just closed, for each space on this device.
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

    /** The tabs closed since the app started, the last closed first. */
    private val closedTabsBySpaceId = MutableStateFlow<Map<String, List<ClosedNoteTab>>>(emptyMap())

    /** Watches the notes open as tabs in the space on screen, the last used first. */
    val tabNotes: Flow<List<NoteMetadataEntity>> = activeSpaceStore.activeSpaceId.flatMapLatest { spaceId ->
        noteIdsIn(spaceId).flatMapLatest { noteIds ->
            noteRepository.observeNotesByIds(noteIds).map { notes -> showableTabNotes(noteIds, notes, spaceId) }
        }
    }

    /** Watches whether the space on screen has a closed tab whose note is still there to bring back. */
    val canReopenClosedTab: Flow<Boolean> = activeSpaceStore.activeSpaceId.flatMapLatest { spaceId ->
        closedNoteIdsIn(spaceId).flatMapLatest { closedNoteIds ->
            noteRepository.observeNotesByIds(closedNoteIds).map { notes -> notes.any { note -> canReopen(note, spaceId) } }
        }
    }

    /** Puts a note first in the tabs of its space, adding it when it has no tab. */
    suspend fun addOrMoveToFront(noteId: String) {
        val note = noteRepository.getNoteById(noteId) ?: return
        if (!note.canBeTab()) return
        change(note.spaceId) { noteIds -> noteIds.withLastUsedNote(noteId) }
        changeClosedTabs(note.spaceId) { closedTabs -> closedTabs.filter { closedTab -> closedTab.noteId != noteId } }
    }

    /** Closes the picked tab of the space on screen, or all the others; the notes themselves stay. */
    fun close(pickedNoteId: String, tabsToClose: NoteTabsToClose) {
        closeTabs { noteIds -> noteIds.placesOfTabsToClose(pickedNoteId, tabsToClose) }
    }

    /** Closes every tab of the space on screen; the notes themselves stay. */
    fun closeAll() {
        closeTabs { noteIds -> noteIds.withPlaces() }
    }

    /** Brings back the last closed tab of the space on screen, skipping notes that were deleted or moved since. */
    suspend fun reopenLastClosedTab() {
        val spaceId = activeSpaceStore.currentActiveSpaceId()
        for (closedTab in closedTabsBySpaceId.value[spaceId].orEmpty()) {
            changeClosedTabs(spaceId) { closedTabs -> closedTabs - closedTab }
            val note = noteRepository.getNoteById(closedTab.noteId) ?: continue
            if (!canReopen(note, spaceId)) continue
            change(spaceId) { noteIds -> noteIds.withReopenedTab(closedTab) }
            return
        }
    }

    /** True when a closed note can be a tab of the space again. */
    private fun canReopen(note: NoteMetadataEntity, spaceId: String): Boolean =
        note.canBeTab() && note.canShowAsTabIn(spaceId)

    /** Closes the chosen tabs of the space on screen and remembers them, so they can be brought back. */
    private fun closeTabs(chooseTabs: (List<String>) -> List<ClosedNoteTab>) {
        val spaceId = activeSpaceStore.currentActiveSpaceId()
        loadIfNeeded(spaceId)
        val chosenTabs = chooseTabs(noteIdsBySpaceId.value[spaceId].orEmpty())
        val noteIdsToClose = chosenTabs.map { tab -> tab.noteId }.toSet()
        change(spaceId) { noteIds -> noteIds - noteIdsToClose }
        changeClosedTabs(spaceId) { closedTabs -> (chosenTabs + closedTabs).take(MAX_NOTE_TABS) }
    }

    /** Applies a change to the closed tabs remembered for a space. */
    private fun changeClosedTabs(spaceId: String, update: (List<ClosedNoteTab>) -> List<ClosedNoteTab>) {
        closedTabsBySpaceId.update { closedTabs -> closedTabs + (spaceId to update(closedTabs[spaceId].orEmpty())) }
    }

    /** Watches the ids of the notes whose tabs were closed in a space. */
    private fun closedNoteIdsIn(spaceId: String): Flow<List<String>> =
        closedTabsBySpaceId.map { closedTabs ->
            closedTabs[spaceId].orEmpty().map { closedTab -> closedTab.noteId }
        }.distinctUntilChanged()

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
