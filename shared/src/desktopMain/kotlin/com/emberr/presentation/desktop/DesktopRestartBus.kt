// Passes requests to restart the app to the place that can close its windows.
package com.emberr.presentation.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Holds whether a restart was asked for. */
object DesktopRestartBus {

    var isRestartRequested: Boolean by mutableStateOf(false)
        private set

    /** Asks for the app to save everything and start again. */
    fun requestRestart() {
        isRestartRequested = true
    }

    /** Forgets the request when the app can't close, so a later one works again. */
    fun cancelRestart() {
        isRestartRequested = false
    }
}
