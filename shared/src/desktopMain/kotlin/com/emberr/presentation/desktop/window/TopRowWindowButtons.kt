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

/** What a screen needs to hold the window buttons in its top row; drawButtons stays empty when the system draws them. */
internal class TopRowWindowButtons(
    val leadingWidth: Dp,
    val trailingWidth: Dp,
    val removeTitleBar: () -> Unit,
    val freeSpaceGestures: Modifier = Modifier,
    val drawButtons: @Composable () -> Unit = {}
)

/** The window buttons a screen can take into its top row; null when they can't go there, such as when the title bar hides itself. */
internal val LocalTopRowWindowButtons = compositionLocalOf<TopRowWindowButtons?> { null }

/** Draws the window buttons over the top row and removes the separate title bar; does nothing when the row should have no buttons. */
@Composable
internal fun WindowButtonsOverTopRow() {
    val windowButtons = LocalTopRowWindowButtons.current ?: return
    // Removes the separate title bar once this screen has the buttons.
    LaunchedEffect(Unit) { windowButtons.removeTitleBar() }
    windowButtons.drawButtons()
}

/** Fills the top row behind its content, so the system can move the window from the places the content leaves free. */
@Composable
internal fun TopRowFreeSpace() {
    val windowButtons = LocalTopRowWindowButtons.current ?: return
    Spacer(Modifier.fillMaxWidth().height(WindowTopRowHeight).then(windowButtons.freeSpaceGestures))
}

/** The window buttons drawn by Emberr, on the sides the desktop's settings put them. */
internal fun topRowButtonsDrawnByEmberr(
    buttonLayout: WindowButtonLayout,
    isMaximized: Boolean,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
    removeTitleBar: () -> Unit
): TopRowWindowButtons = TopRowWindowButtons(
    leadingWidth = widthOf(buttonLayout.leadingButtons),
    trailingWidth = widthOf(buttonLayout.trailingButtons),
    removeTitleBar = removeTitleBar,
    drawButtons = {
        ButtonsOnBothSides(
            buttonLayout = buttonLayout,
            isMaximized = isMaximized,
            onMinimize = onMinimize,
            onToggleMaximize = onToggleMaximize,
            onClose = onClose
        )
    }
)

/** How wide these buttons are with the space beside them, or zero when there are none. */
private fun widthOf(buttons: List<WindowButtonKind>): Dp {
    if (buttons.isEmpty()) return 0.dp
    val buttonsWidth = WindowFrameSize.Regular.windowButtonSize * buttons.size
    val gapsWidth = WindowButtonSpacing * (buttons.size - 1)
    return SpaceBesideButtons + buttonsWidth + gapsWidth
}

/** The buttons at the start and end of the top row, level with the tabs. */
@Composable
private fun ButtonsOnBothSides(
    buttonLayout: WindowButtonLayout,
    isMaximized: Boolean,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(WindowTopRowHeight)
            .padding(start = SpaceBesideButtons, end = SpaceBesideButtons, top = SpaceAboveButtons),
        verticalAlignment = Alignment.CenterVertically
    ) {
        WindowButtonGroup(
            buttons = buttonLayout.leadingButtons,
            frameSize = WindowFrameSize.Regular,
            isMaximized = isMaximized,
            onMinimize = onMinimize,
            onToggleMaximize = onToggleMaximize,
            onClose = onClose
        )
        Spacer(Modifier.weight(1f))
        WindowButtonGroup(
            buttons = buttonLayout.trailingButtons,
            frameSize = WindowFrameSize.Regular,
            isMaximized = isMaximized,
            onMinimize = onMinimize,
            onToggleMaximize = onToggleMaximize,
            onClose = onClose
        )
    }
}
