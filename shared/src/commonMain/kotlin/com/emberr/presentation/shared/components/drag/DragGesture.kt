// The drag gesture shared by Board cards, Timeline bars and other dragged items, with an optional action for a phone long press that ends without moving, and scrolling sideways while something is dragged near an edge.
package com.emberr.presentation.shared.components.drag

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.IntSize
import com.emberr.domain.util.system.isDesktopPlatform

private const val EdgeScrollStepPixels = 14f

/** Holds where a dragged item sits on screen, so pointer positions inside it can be turned into screen positions. */
internal class GestureCoordinates {
    var coordinates: LayoutCoordinates? = null
}

/** Drags an item with the mouse on desktop, or after a long press on phones, reporting pointer positions on screen; on phones, with [onLongPressWithoutDrag], lifting the finger after a long press without moving calls it instead, even when dragging is off. */
internal fun Modifier.dragGesture(
    key: Any,
    isEnabled: Boolean,
    gestureCoordinates: GestureCoordinates,
    onStart: (pointerInRoot: Offset, pointerInItem: Offset, itemSize: IntSize) -> Unit,
    onMove: (pointerInRoot: Offset) -> Unit,
    onDrop: () -> Unit,
    onCancel: () -> Unit,
    onLongPressWithoutDrag: (() -> Unit)? = null
): Modifier = pointerInput(key, isEnabled, onLongPressWithoutDrag != null) {
    val handlesLongPressWithoutDrag = !isDesktopPlatform && onLongPressWithoutDrag != null
    if (!isEnabled && !handlesLongPressWithoutDrag) return@pointerInput
    val startDrag = { pointerInItem: Offset ->
        val coordinates = gestureCoordinates.coordinates
        if (coordinates != null) onStart(coordinates.localToRoot(pointerInItem), pointerInItem, coordinates.size)
    }
    val followPointer = { change: PointerInputChange, _: Offset ->
        change.consume()
        val coordinates = gestureCoordinates.coordinates
        if (coordinates != null) onMove(coordinates.localToRoot(change.position))
    }
    when {
        isDesktopPlatform -> detectDragGestures(onDragStart = startDrag, onDragEnd = onDrop, onDragCancel = onCancel, onDrag = followPointer)
        onLongPressWithoutDrag != null -> awaitEachGesture {
            val longPress = awaitConsumedLongPress() ?: return@awaitEachGesture
            val dragStart = awaitDragStartOrLift(longPress, isEnabled, onLongPressWithoutDrag) ?: return@awaitEachGesture
            startDrag(longPress.position)
            followPointer(dragStart, Offset.Zero)
            val wasLifted = drag(dragStart.id) { change -> followPointer(change, Offset.Zero) }
            if (wasLifted) onDrop() else onCancel()
        }
        else -> detectDragGesturesAfterLongPress(onDragStart = startDrag, onDragEnd = onDrop, onDragCancel = onCancel, onDrag = followPointer)
    }
}

/** On phones, calls [onLongPressWithoutDrag] when a long press ends without the finger moving, for items that can't be dragged. */
internal fun Modifier.longPressWithoutDrag(key: Any, onLongPressWithoutDrag: () -> Unit): Modifier = pointerInput(key) {
    if (isDesktopPlatform) return@pointerInput
    awaitEachGesture {
        val longPress = awaitConsumedLongPress() ?: return@awaitEachGesture
        awaitDragStartOrLift(longPress, canDrag = false, onLongPressWithoutDrag = onLongPressWithoutDrag)
    }
}

/** Waits for a finger to go down and stay still for a long press, marks that press as handled and returns it; returns null when the finger lifts or moves first. */
private suspend fun AwaitPointerEventScope.awaitConsumedLongPress(): PointerInputChange? {
    val down = awaitFirstDown(requireUnconsumed = false)
    val longPress = awaitLongPressOrCancellation(down.id) ?: return null
    longPress.consume()
    return longPress
}

/** After [longPress], calls [onLongPressWithoutDrag] when the finger lifts without moving, or returns the move that starts a drag when [canDrag]; returns null when there is nothing to drag. */
private suspend fun AwaitPointerEventScope.awaitDragStartOrLift(
    longPress: PointerInputChange,
    canDrag: Boolean,
    onLongPressWithoutDrag: () -> Unit
): PointerInputChange? {
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == longPress.id } ?: return null
        if (change.changedToUpIgnoreConsumed()) {
            change.consume()
            onLongPressWithoutDrag()
            return null
        }
        val hasMoved = (change.position - longPress.position).getDistance() > viewConfiguration.touchSlop
        if (hasMoved) return if (canDrag) change else null
        change.consume()
    }
}

/** Scrolls one small step toward the edge the pointer is within [edgeZonePx] of, in a view [viewportWidthPx] wide. */
internal suspend fun ScrollableState.scrollWhenPointerNearEdges(pointerX: Float, viewportWidthPx: Int, edgeZonePx: Float) {
    when {
        pointerX < edgeZonePx -> scrollBy(-EdgeScrollStepPixels)
        pointerX > viewportWidthPx - edgeZonePx -> scrollBy(EdgeScrollStepPixels)
    }
}
