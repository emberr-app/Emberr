// Clears what one plugin saved in the user's notes, leaving its on or off switch as it is.
package com.emberr.domain.plugins

import com.emberr.domain.repository.NoteRepository

/** Resets the saved data of one plugin at a time; sync carries the reset to the other devices. */
class PluginDataReset(private val noteRepository: NoteRepository) {

    /** Clears everything this plugin saved, such as every in-progress mark for In-progress to-dos. */
    suspend fun reset(plugin: Plugin) {
        when (plugin) {
            Plugin.IN_PROGRESS_TODOS -> noteRepository.clearInProgressMarks()
        }
    }
}
