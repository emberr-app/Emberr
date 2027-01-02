// Holds the short message that the desktop windows show at the bottom.
package com.emberr.presentation.desktop

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** One message; the time keeps two messages with the same text apart. */
data class DesktopToast(val message: String, val shownAtNanos: Long, val staysLonger: Boolean = false)

/** Passes messages from anywhere in the app to the open windows. */
object DesktopToastBus {
    private val _currentToast = MutableStateFlow<DesktopToast?>(null)
    val currentToast: StateFlow<DesktopToast?> = _currentToast.asStateFlow()

    /** Replaces the message on screen with this one. */
    fun show(message: String, staysLonger: Boolean = false) {
        _currentToast.value = DesktopToast(message, System.nanoTime(), staysLonger)
    }

    /** Removes this message so that no window shows it again, unless a newer one has taken its place. */
    fun forget(toast: DesktopToast) {
        _currentToast.compareAndSet(toast, null)
    }
}
