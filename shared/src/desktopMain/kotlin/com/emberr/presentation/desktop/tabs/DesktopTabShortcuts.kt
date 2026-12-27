// The keyboard shortcuts of the desktop tabs, and the bus that carries them from the window to the main screen.
package com.emberr.presentation.desktop.tabs

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** What a tab shortcut asks for. */
internal sealed interface TabShortcut {
    /** Closes the tab on screen. */
    data object Close : TabShortcut

    /** Opens the last closed tab again. */
    data object ReopenClosed : TabShortcut

    /** Goes to the next tab. */
    data object ShowNext : TabShortcut

    /** Goes to the tab before. */
    data object ShowPrevious : TabShortcut

    /** Goes to the last tab. */
    data object ShowLast : TabShortcut

    /** Goes to the tab at this place, counted from 0. */
    data class ShowAt(val index: Int) : TabShortcut
}

internal const val CLOSE_TAB_SHORTCUT_HINT = "Ctrl+W"
internal const val REOPEN_TAB_SHORTCUT_HINT = "Ctrl+Shift+T"

/** The number keys that go to a tab by its place; the first key goes to the first tab. */
private val TabNumberKeys = listOf(Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six, Key.Seven, Key.Eight)

/** Carries pressed tab shortcuts from the window to the main screen; they are dropped while that screen is not shown. */
internal object DesktopTabShortcutBus {
    private val _presses = MutableSharedFlow<TabShortcut>(extraBufferCapacity = 1)
    val presses = _presses.asSharedFlow()

    /** Passes one pressed shortcut on. */
    fun notifyPressed(shortcut: TabShortcut) {
        _presses.tryEmit(shortcut)
    }
}

/** Passes a tab shortcut on and returns true, or returns false when the key press is not one. */
internal fun handleTabShortcut(event: KeyEvent): Boolean {
    val shortcut = tabShortcutFor(event) ?: return false
    DesktopTabShortcutBus.notifyPressed(shortcut)
    return true
}

/** Finds the tab shortcut for Ctrl+W, Ctrl+Shift+T, Ctrl+1 to Ctrl+9, Ctrl+Tab and Ctrl+Shift+Tab; Cmd works too, except with Tab. */
private fun tabShortcutFor(event: KeyEvent): TabShortcut? {
    if (event.type != KeyEventType.KeyDown || event.isAltPressed) return null
    val isCommandPressed = event.isCtrlPressed || event.isMetaPressed
    return when {
        isCommandPressed && !event.isShiftPressed && event.key == Key.W -> TabShortcut.Close
        isCommandPressed && event.isShiftPressed && event.key == Key.T -> TabShortcut.ReopenClosed
        isCommandPressed && !event.isShiftPressed && event.key in TabNumberKeys -> TabShortcut.ShowAt(TabNumberKeys.indexOf(event.key))
        isCommandPressed && !event.isShiftPressed && event.key == Key.Nine -> TabShortcut.ShowLast
        event.isCtrlPressed && event.key == Key.Tab -> if (event.isShiftPressed) TabShortcut.ShowPrevious else TabShortcut.ShowNext
        else -> null
    }
}
