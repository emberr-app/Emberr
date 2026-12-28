// Puts the window buttons in a screen's own top row, so the window needs no separate title bar.
package com.emberr.presentation.desktop.window

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The height of a top row that holds the window buttons, and of the strip that moves the window. */
internal val WindowTopRowHeight = 44.dp

/** Lines the buttons up with the tabs, which leave this much free above them. */
private val SpaceAboveButtons = 8.dp
private val SpaceBesideButtons = 8.dp

/** What a screen needs to show the window buttons itself. */
internal class TopRowWindowButtons(
    val buttonLayout: WindowButtonLayout,
    val isMaximized: Boolean,
    val onMinimize: () -> Unit,
    val onToggleMaximize: () -> Unit,
    val onClose: () -> Unit,
    val removeTitleBar: () -> Unit
) {
    /** The space the buttons take at the start of the row, or zero when there are none. */
    val leadingWidth: Dp = widthOf(buttonLayout.leadingButtons)

    /** The space the buttons take at the end of the row, or zero when there are none. */
    val trailingWidth: Dp = widthOf(buttonLayout.trailingButtons)

    /** How wide these buttons are with the space beside them. */
    private fun widthOf(buttons: List<WindowButtonKind>): Dp {
        if (buttons.isEmpty()) return 0.dp
        val buttonsWidth = WindowFrameSize.Regular.windowButtonSize * buttons.size
        val gapsWidth = WindowButtonSpacing * (buttons.size - 1)
        return SpaceBesideButtons + buttonsWidth + gapsWidth
    }
}

/** The window buttons for the screen's top row; null when the system draws the title bar or it hides itself. */
internal val LocalTopRowWindowButtons = compositionLocalOf<TopRowWindowButtons?> { null }

/** Draws the window buttons over the top row and removes the separate title bar; draws nothing when the row should have no buttons. */
@Composable
internal fun WindowButtonsOverTopRow() {
    val windowButtons = LocalTopRowWindowButtons.current ?: return
    // Removes the separate title bar once this screen shows the buttons.
    LaunchedEffect(Unit) { windowButtons.removeTitleBar() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(WindowTopRowHeight)
            .padding(start = SpaceBesideButtons, end = SpaceBesideButtons, top = SpaceAboveButtons),
        verticalAlignment = Alignment.CenterVertically
    ) {
        WindowButtonGroup(
            buttons = windowButtons.buttonLayout.leadingButtons,
            frameSize = WindowFrameSize.Regular,
            isMaximized = windowButtons.isMaximized,
            onMinimize = windowButtons.onMinimize,
            onToggleMaximize = windowButtons.onToggleMaximize,
            onClose = windowButtons.onClose
        )
        Spacer(Modifier.weight(1f))
        WindowButtonGroup(
            buttons = windowButtons.buttonLayout.trailingButtons,
            frameSize = WindowFrameSize.Regular,
            isMaximized = windowButtons.isMaximized,
            onMinimize = windowButtons.onMinimize,
            onToggleMaximize = windowButtons.onToggleMaximize,
            onClose = windowButtons.onClose
        )
    }
}
