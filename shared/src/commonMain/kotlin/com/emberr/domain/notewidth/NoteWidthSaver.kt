// Decides where a changed note width is saved: for one note or for every note.
package com.emberr.domain.notewidth

import com.emberr.data.local.prefs.SettingsManager

/** Saves a note width for this note alone or for every note, depending on the Width per Note plugin. */
class NoteWidthSaver(private val settingsManager: SettingsManager) {

    /** Saves the width for this note alone when each note has its own width, otherwise for every note, dropping their own widths. */
    fun save(noteId: String, width: Float, eachNoteHasOwnWidth: Boolean) {
        if (eachNoteHasOwnWidth) {
            settingsManager.saveOwnNoteWidth(noteId, width)
        } else {
            settingsManager.saveDesktopNoteWidth(width)
            settingsManager.clearOwnNoteWidths()
        }
    }
}
