// Follows a tab while the mouse drags it, and slides it into its place after it is let go.
package com.emberr.presentation.desktop.tabs

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset

/** How long a tab takes to slide to its new place. */
internal const val TAB_SLIDE_MILLIS = 150

/** Knows which tab is dragged and where it is, in pixels from the start of the first tab. */
@Stable
internal class DesktopTabDragState {
    val scrollState = ScrollState(initial = 0)

    /** The dragged tab, also while it slides into its place after the drag. */
    var draggedTab by mutableStateOf<DesktopTab?>(null)
        private set

    /** The tab of the running or last drag, for the chip that still fades out after it. */
    var lastDraggedTab by mutableStateOf<DesktopTab?>(null)
        private set
    var cursorInWindow by mutableStateOf(Offset.Zero)
        private set
    private var isSettling by mutableStateOf(false)
    private var grabbedAt by mutableFloatStateOf(0f)
    private val settlingLeft = Animatable(0f)

    private var rowLeftInWindow by mutableFloatStateOf(0f)
    private var rowWidth by mutableFloatStateOf(0f)

    /** True while the mouse holds the tab. */
    val isDragging: Boolean get() = draggedTab != null && !isSettling

    /** The left edge of the dragged tab, which can be outside the row. */
    val draggedLeft: Float get() = if (isSettling) settlingLeft.value else cursorInRow - grabbedAt

    private val cursorInRow: Float get() = cursorInWindow.x - rowLeftInWindow + scrollState.value

    /** Remembers where the visible part of the row is. */
    fun updateRowBounds(leftInWindow: Float, width: Float) {
        rowLeftInWindow = leftInWindow
        rowWidth = width
    }

    /** Starts dragging a tab from the place it has in the row. */
    fun start(tab: DesktopTab, cursorInWindow: Offset, left: Float) {
        this.cursorInWindow = cursorInWindow
        draggedTab = tab
        lastDraggedTab = tab
        isSettling = false
        grabbedAt = cursorInRow - left
    }

    /** Follows the mouse. */
    fun moveTo(cursorInWindow: Offset) {
        this.cursorInWindow = cursorInWindow
    }

    /** Slides the dragged tab from where it is to its place in the row. */
    suspend fun settle(from: Float, to: Float) {
        settlingLeft.snapTo(from)
        isSettling = true
        settlingLeft.animateTo(to, tween(TAB_SLIDE_MILLIS))
        if (isSettling) draggedTab?.let(::stop)
    }

    /** Ends the drag at once when this is the dragged tab. */
    fun stop(tab: DesktopTab) {
        if (draggedTab != tab) return
        draggedTab = null
        isSettling = false
    }

    /** Returns -1 or 1 while the mouse is near the left or right end of the row, and 0 elsewhere. */
    fun scrollDirectionNearEnds(edgeWidth: Float): Int {
        val cursorInVisibleRow = cursorInWindow.x - rowLeftInWindow
        return when {
            cursorInVisibleRow < edgeWidth -> -1
            cursorInVisibleRow > rowWidth - edgeWidth -> 1
            else -> 0
        }
    }
}
