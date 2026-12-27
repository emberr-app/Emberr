// Loads the saved tabs of a space and leaves out what can't be shown any more.
package com.emberr.presentation.desktop.tabs

import com.emberr.data.local.prefs.SettingsManager
import com.emberr.domain.repository.NoteRepository
import com.emberr.presentation.desktop.DetailPane
import com.emberr.presentation.desktop.detailPane
import com.emberr.presentation.home.overview.OverviewSection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import java.io.File

/** Reads the tabs saved for a space, without deleted notes, missing files and hidden screens. */
internal suspend fun loadShowableTabs(
    spaceId: String,
    settingsManager: SettingsManager,
    noteRepository: NoteRepository,
    today: LocalDate,
    isDailyNotesEnabled: Boolean,
    visibleOverviewSections: List<OverviewSection>
): SavedTabs {
    val savedTabs = decodeSavedTabs(settingsManager.getOpenDesktopTabs(spaceId), today)
    val openableNoteIds = savedTabs.noteIds.filter { noteId -> noteRepository.canOpenNote(noteId) }.toSet()
    val existingFilePaths = withContext(Dispatchers.IO) {
        savedTabs.textFilePaths.filter { path -> File(path).isFile }.toSet()
    }
    return savedTabs.keepingOnly { pane ->
        when (pane) {
            is DetailPane.Note -> pane.noteId in openableNoteIds
            is DetailPane.TextFile -> pane.path in existingFilePaths
            is DetailPane.Daily -> isDailyNotesEnabled
            DetailPane.Empty -> !isDailyNotesEnabled
            else -> !isHiddenOverviewScreen(pane, visibleOverviewSections)
        }
    }
}

/** True when the note exists and is not in the trash. */
private suspend fun NoteRepository.canOpenNote(noteId: String): Boolean {
    val note = getNoteById(noteId)
    return note != null && note.trashedAt == null
}

/** True for an overview screen, such as Tasks or Images, that is turned off in the settings. */
private fun isHiddenOverviewScreen(pane: DetailPane, visibleOverviewSections: List<OverviewSection>): Boolean {
    val overviewSection = OverviewSection.entries.firstOrNull { section -> section.detailPane() == pane }
    return overviewSection != null && overviewSection !in visibleOverviewSections
}
