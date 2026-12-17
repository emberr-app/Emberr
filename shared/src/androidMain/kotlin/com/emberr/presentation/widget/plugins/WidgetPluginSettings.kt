// Reads the plugin switches the widgets need, without stopping a widget when they can't be read.
package com.emberr.presentation.widget.plugins

import com.emberr.domain.plugins.Plugin
import com.emberr.domain.plugins.PluginSettingsRepository
import com.emberr.presentation.widget.WidgetLog
import kotlinx.coroutines.CancellationException

/** Whether widgets show in-progress marks; false when the switches can't be read, so the widget still draws its to-dos. */
suspend fun PluginSettingsRepository.inProgressTodosAreOnForWidget(): Boolean =
    try {
        isEnabled(Plugin.IN_PROGRESS_TODOS)
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (cause: Exception) {
        WidgetLog.e("Could not read the plugin switches", cause)
        false
    }
