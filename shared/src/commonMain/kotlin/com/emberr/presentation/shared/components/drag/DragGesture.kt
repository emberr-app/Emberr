// The drag gesture shared by Board cards, Timeline bars and other dragged items, and scrolling sideways while something is dragged near an edge.
package com.emberr.presentation.shared.components.drag

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.IntSize
import com.emberr.domain.util.system.isDesktopPlatform

private const val EdgeScrollStepPixels = 14f

/** Holds where a dragged item sits on screen, so pointer positions inside it can be turned into screen positions. */
internal class GestureCoordinates {
    var coordinates: LayoutCoordinates? = null
}

/** Drags an item with the mouse on desktop, or after a long press on phones, reporting pointer positions on screen. */
internal fun Modifier.dragGesture(
    key: Any,
    isEnabled: Boolean,
    gestureCoordinates: GestureCoordinates,
    onStart: (pointerInRoot: Offset, pointerInItem: Offset, itemSize: IntSize) -> Unit,
    onMove: (pointerInRoot: Offset) -> Unit,
    onDrop: () -> Unit,
    onCancel: () -> Unit
): Modifier = pointerInput(key, isEnabled) {
    if (!isEnabled) return@pointerInput
    val startDrag = { pointerInItem: Offset ->
        val coordinates = gestureCoordinates.coordinates
        if (coordinates != null) onStart(coordinates.localToRoot(pointerInItem), pointerInItem, coordinates.size)
    }
    val followPointer = { change: PointerInputChange, _: Offset ->
        change.consume()
        val coordinates = gestureCoordinates.coordinates
        if (coordinates != null) onMove(coordinates.localToRoot(change.position))
    }
    if (isDesktopPlatform) {
        detectDragGestures(onDragStart = startDrag, onDragEnd = onDrop, onDragCancel = onCancel, onDrag = followPointer)
    } else {
        detectDragGesturesAfterLongPress(onDragStart = startDrag, onDragEnd = onDrop, onDragCancel = onCancel, onDrag = followPointer)
    }
}

/** Scrolls one small step toward the edge the pointer is within [edgeZonePx] of, in a view [viewportWidthPx] wide. */
internal suspend fun ScrollableState.scrollWhenPointerNearEdges(pointerX: Float, viewportWidthPx: Int, edgeZonePx: Float) {
    when {
        pointerX < edgeZonePx -> scrollBy(-EdgeScrollStepPixels)
        pointerX > viewportWidthPx - edgeZonePx -> scrollBy(EdgeScrollStepPixels)
    }
}
