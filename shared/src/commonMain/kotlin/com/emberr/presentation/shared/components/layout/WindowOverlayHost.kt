// Lets content from deep inside a screen be drawn above the whole desktop window.
package com.emberr.presentation.shared.components.layout

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/** Holds the overlays that screens add, drawn above the window content in the order they were added. */
@Stable
class WindowOverlayHost {
    internal val overlays = mutableStateListOf<WindowOverlay>()

    /** Draws every overlay, the newest on top. */
    @Composable
    fun DrawOverlays() {
        overlays.forEach { overlay ->
            key(overlay) { overlay.content() }
        }
    }
}

/** One overlay's content, kept in step with the screen that shows it. */
internal class WindowOverlay(content: @Composable () -> Unit) {
    var content by mutableStateOf(content)
}

/** The window's overlay host; null where content is drawn in place, such as on phones. */
val LocalWindowOverlayHost = staticCompositionLocalOf<WindowOverlayHost?> { null }

/** Draws the content above the whole window when a host is provided, or in place when there is none. */
@Composable
fun AboveWindow(content: @Composable () -> Unit) {
    val host = LocalWindowOverlayHost.current
    if (host == null) {
        content()
        return
    }
    val overlay = remember(host) { WindowOverlay(content) }
    // Hands the latest content to the overlay drawn at the window root.
    SideEffect { overlay.content = content }
    // Adds the overlay to the window while this call is on screen, and removes it after.
    DisposableEffect(host, overlay) {
        host.overlays.add(overlay)
        onDispose { host.overlays.remove(overlay) }
    }
}
