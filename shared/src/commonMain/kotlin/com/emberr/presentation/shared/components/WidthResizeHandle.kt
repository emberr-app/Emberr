package com.emberr.presentation.shared.components

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.editor.components.DesktopCursor
import com.emberr.presentation.shared.editor.components.desktopPointerCursor
import kotlin.math.roundToInt

val WidthResizeHandleWidth = 8.dp

@Composable
fun WidthResizeHandle(
    width: Int,
    widthRange: IntRange,
    onWidthDragged: (Int) -> Unit,
    onWidthChosen: (Int) -> Unit,
    modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource? = null
) {
    val density = LocalDensity.current
    val latestWidth by rememberUpdatedState(width)
    val latestWidthRange by rememberUpdatedState(widthRange)
    val drag = remember { WidthBeingDragged() }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(WidthResizeHandleWidth)
            .desktopPointerCursor(DesktopCursor.RESIZE_HORIZONTAL)
            .draggable(
                orientation = Orientation.Horizontal,
                interactionSource = interactionSource,
                state = rememberDraggableState { delta ->
                    val widthBefore = drag.widthInDp ?: latestWidth.toFloat()
                    val smallestWidth = latestWidthRange.first.toFloat()
                    val largestWidth = latestWidthRange.last.toFloat()
                    val newWidth = (widthBefore + with(density) { delta.toDp().value }).coerceIn(smallestWidth, largestWidth)
                    drag.widthInDp = newWidth
                    if (newWidth.roundToInt() != widthBefore.roundToInt()) onWidthDragged(newWidth.roundToInt())
                },
                onDragStopped = {
                    val chosenWidth = drag.widthInDp?.roundToInt() ?: latestWidth
                    drag.widthInDp = null
                    onWidthChosen(chosenWidth)
                }
            )
    )
}

private class WidthBeingDragged {
    var widthInDp: Float? = null
}
