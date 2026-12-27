// Carries a pressed search shortcut from the window to the main screen.
package com.emberr.presentation.desktop

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** Passes Ctrl+F on, which searches in the text file on screen or else in the sidebar. */
object DesktopSearchShortcutBus {
    private val _requests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val requests = _requests.asSharedFlow()

    /** Asks for the search to open. */
    fun requestOpen() {
        _requests.tryEmit(Unit)
    }
}
