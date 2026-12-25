// Opens text file windows at the size the last one was given.
package com.emberr.presentation.markdownfile.window

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.rememberWindowState
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.domain.textfile.TextFileWindowSize
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import java.awt.GraphicsEnvironment

private const val RESIZE_PAUSE_BEFORE_SAVING_MILLIS = 500L
private val defaultWindowSize = DpSize(900.dp, 800.dp)

/** Remembers a window's state, starting at the last used size and saving each new one. */
@Composable
fun rememberTextFileWindowState(settingsManager: SettingsManager): WindowState {
    val startSize = remember { startSizeFor(settingsManager.getTextFileWindowSize()) }
    val windowState = rememberWindowState(size = startSize)
    // Saves the size once resizing pauses, but not the size of a maximized window.
    LaunchedEffect(windowState) {
        snapshotFlow { windowState.size to windowState.placement }.drop(1).collectLatest { (size, placement) ->
            delay(RESIZE_PAUSE_BEFORE_SAVING_MILLIS)
            if (placement == WindowPlacement.Floating && !windowState.isMinimized) {
                settingsManager.saveTextFileWindowSize(TextFileWindowSize(size.width.value, size.height.value))
            }
        }
    }
    return windowState
}

/** Gives the saved size, made smaller when it no longer fits the screen, or the default one. */
private fun startSizeFor(savedSize: TextFileWindowSize?): DpSize {
    if (savedSize == null) return defaultWindowSize
    val screen = GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds
    return DpSize(
        width = savedSize.width.dp.coerceAtMost(screen.width.dp),
        height = savedSize.height.dp.coerceAtMost(screen.height.dp)
    )
}
