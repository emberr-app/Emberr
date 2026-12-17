// Redraws the widgets that show in-progress marks when the In-progress to-dos switch flips, on this device or through sync.
package com.emberr.presentation.widget.plugins

import android.content.Context
import com.emberr.domain.plugins.Plugin
import com.emberr.domain.plugins.PluginSettingsRepository
import com.emberr.presentation.widget.WidgetLog
import com.emberr.presentation.widget.note.refreshNoteWidgets
import com.emberr.presentation.widget.tasks.refreshTaskWidgets
import com.emberr.presentation.widget.todaytasks.refreshTodayTasksWidgets
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

private const val ReadingsToSkipAtStart = 1

/** Watches the In-progress to-dos switch while the app runs and redraws the note, Tasks and Today widgets when it flips. */
class PluginSwitchWidgetCoordinator(
    private val context: Context,
    private val pluginSettingsRepository: PluginSettingsRepository
) {
    private val coordinatorScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Starts watching the switch; its value at start is skipped because the widget coordinators already draw with it. */
    fun start() {
        // Redraws the widgets each time the switch flips, for as long as the app process runs.
        coordinatorScope.launch {
            try {
                pluginSettingsRepository.observeEnabled(Plugin.IN_PROGRESS_TODOS)
                    .drop(ReadingsToSkipAtStart)
                    .collect { redrawWidgetsWithInProgressMarks() }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (cause: Exception) {
                WidgetLog.e("Stopped watching the plugin switches", cause)
            }
        }
    }

    /** Rebuilds every widget that can draw an in-progress mark; each one redraws only when its content changed. */
    private suspend fun redrawWidgetsWithInProgressMarks() {
        refreshNoteWidgets(context)
        refreshTaskWidgets(context)
        refreshTodayTasksWidgets(context)
    }
}
