// The page width that all text files share, which is the note width until it is changed in a text file.
package com.emberr.presentation.markdownfile.window

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.emberr.data.local.prefs.SettingsManager

/** The width that a window shows, which is ahead of the saved one while the slider is dragged. */
@Stable
class TextFileWidth(savedWidth: Float, private val settingsManager: SettingsManager) {
    var shownWidth by mutableFloatStateOf(savedWidth)
        private set

    /** Shows a width without saving it. */
    fun show(width: Float) {
        shownWidth = width
    }

    /** Saves the shown width for all text files. */
    fun save() = settingsManager.saveTextFileWidth(shownWidth)
}

/** Remembers the width and follows changes made in other windows. */
@Composable
fun rememberTextFileWidth(settingsManager: SettingsManager): TextFileWidth {
    val noteWidth by settingsManager.desktopNoteWidthFlow.collectAsState(initial = settingsManager.getDesktopNoteWidth())
    val ownWidth by settingsManager.textFileWidthFlow.collectAsState(initial = settingsManager.getTextFileWidth())
    val savedWidth = ownWidth ?: noteWidth
    val textFileWidth = remember(settingsManager) { TextFileWidth(savedWidth, settingsManager) }
    // Shows the saved width each time it changes, also when another window changed it.
    LaunchedEffect(textFileWidth, savedWidth) { textFileWidth.show(savedWidth) }
    return textFileWidth
}
