// Scrolling a database while something is dragged near an edge: the step size, and the vertical scroll of the note.
package com.emberr.presentation.shared.editor.blockViews.database

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollDispatcher
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

private val DragAutoScrollEdgeHeight = 64.dp
private val DragAutoScrollMaxStep = 16.dp
internal val ColumnAutoScrollEdgeWidth = 48.dp
internal val ColumnAutoScrollMaxStep = 14.dp
private const val HiddenContentTolerancePx = 1f

/** Returns how far to scroll this frame: more the deeper the pointer is in an edge zone, negative toward the start. */
internal fun edgeAutoScrollStep(pointerInViewport: Float, viewportWidth: Float, edgeWidth: Float, maxStep: Float): Float {
    if (viewportWidth <= 0f || edgeWidth <= 0f) return 0f
    val distanceIntoLeftEdge = edgeWidth - pointerInViewport
    val distanceIntoRightEdge = pointerInViewport - (viewportWidth - edgeWidth)
    return when {
        distanceIntoLeftEdge > 0f -> -maxStep * (distanceIntoLeftEdge / edgeWidth).coerceAtMost(1f)
        distanceIntoRightEdge > 0f -> maxStep * (distanceIntoRightEdge / edgeWidth).coerceAtMost(1f)
        else -> 0f
    }
}

/** Holds what the vertical auto-scroll needs: the scroll it sends to the note, and where the dragged-over content sits. */
@Stable
internal class VerticalDragAutoScroll {
    val dispatcher = NestedScrollDispatcher()
    val connection = object : NestedScrollConnection {}
    var coordinates: LayoutCoordinates? = null
}

/** Lets [autoScroll] scroll the note around this content and keeps track of where the content sits on screen. */
internal fun Modifier.verticalDragAutoScroll(autoScroll: VerticalDragAutoScroll): Modifier =
    nestedScroll(autoScroll.connection, autoScroll.dispatcher)
        .onGloballyPositioned { autoScroll.coordinates = it }

/** Scrolls the note up or down each frame while [isDragging] and the pointer is near the top or bottom edge. */
@Composable
internal fun rememberVerticalDragAutoScroll(isDragging: Boolean, pointerInRoot: () -> Offset): VerticalDragAutoScroll {
    val autoScroll = remember { VerticalDragAutoScroll() }
    val density = LocalDensity.current
    val latestPointerInRoot by rememberUpdatedState(pointerInRoot)

    // Every frame while dragging, scrolls the note when the pointer is near an edge and more content lies that way.
    LaunchedEffect(isDragging) {
        if (!isDragging) return@LaunchedEffect
        val edgeHeightPx = with(density) { DragAutoScrollEdgeHeight.toPx() }
        val maxStepPx = with(density) { DragAutoScrollMaxStep.toPx() }
        while (true) {
            withFrameNanos { }
            val coordinates = autoScroll.coordinates
            if (coordinates == null || !coordinates.isAttached) continue
            val visibleBounds = coordinates.boundsInRoot()
            val contentTop = coordinates.positionInRoot().y
            val contentBottom = contentTop + coordinates.size.height
            val step = edgeAutoScrollStep(latestPointerInRoot().y - visibleBounds.top, visibleBounds.height, edgeHeightPx, maxStepPx)
            val contentContinuesThatWay = (step < 0f && contentTop < visibleBounds.top - HiddenContentTolerancePx) ||
                (step > 0f && contentBottom > visibleBounds.bottom + HiddenContentTolerancePx)
            if (contentContinuesThatWay) {
                autoScroll.dispatcher.dispatchPostScroll(Offset.Zero, Offset(0f, -step), NestedScrollSource.UserInput)
            }
        }
    }

    return autoScroll
}
