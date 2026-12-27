// Lets the phone's bottom bar draw the tool pill of the canvas on screen, so the bar can split into the pill and the tabs button.
package com.emberr.presentation.shared.canvas

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dev.chrisbanes.haze.HazeState

typealias CanvasToolPill = @Composable (look: CanvasToolPillLook) -> Unit

/** How the tool pill is drawn: the blur behind it, the place and size of the pill, and the look of the tools inside it. */
class CanvasToolPillLook(
    val hazeState: HazeState,
    val pillModifier: Modifier = Modifier,
    val toolsModifier: Modifier = Modifier
)

/** Holds the tool pill of the canvas on screen, or null while no canvas is open. */
@Stable
class CanvasToolPillHost {
    var toolPill: CanvasToolPill? by mutableStateOf(null)
        private set

    /** Hands over the tool pill of the canvas that opened. */
    fun show(openedToolPill: CanvasToolPill) {
        toolPill = openedToolPill
    }

    /** Removes the tool pill of a closed canvas, unless another canvas has already handed over its own. */
    fun remove(closedToolPill: CanvasToolPill) {
        if (toolPill === closedToolPill) toolPill = null
    }
}
