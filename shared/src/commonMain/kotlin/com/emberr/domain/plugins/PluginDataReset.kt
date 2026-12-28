// Clears what one plugin saved, leaving its on or off switch as it is.
package com.emberr.domain.plugins

import com.emberr.data.local.prefs.SettingsManager
import com.emberr.domain.repository.NoteRepository

/** Resets the saved data of one plugin at a time; sync carries note changes to the other devices. */
class PluginDataReset(
    private val noteRepository: NoteRepository,
    private val settingsManager: SettingsManager
) {

    /** Clears everything this plugin saved, such as every in-progress mark for In-progress to-dos; Smart Math and Tabs have nothing to clear. */
    suspend fun reset(plugin: Plugin) {
        when (plugin) {
            Plugin.IN_PROGRESS_TODOS -> noteRepository.clearInProgressMarks()
            Plugin.WIDTH_PER_NOTE -> settingsManager.clearOwnNoteWidths()
            Plugin.SMART_MATH, Plugin.TABS -> Unit
        }
    }
}
