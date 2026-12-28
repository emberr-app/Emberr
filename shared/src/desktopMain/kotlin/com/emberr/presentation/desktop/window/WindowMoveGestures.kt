// The mouse gestures of a title bar: moving the window, maximizing it and opening its menu.
package com.emberr.presentation.desktop.window

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.awtEventOrNull
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.awt.Window
import java.awt.event.MouseEvent

private const val DoubleTapTimeoutMillis = 500L
private val DoubleTapSlop = 16.dp
private val DragThreshold = 4.dp

/** Makes the free space in the top strip of this element drag, maximize and right-click like a title bar; clicks used by its content are left alone. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun Modifier.actsAsTitleBar(window: Window, stripHeight: Dp, onToggleMaximize: () -> Unit): Modifier {
    val currentOnToggleMaximize by rememberUpdatedState(onToggleMaximize)
    var previousTapTimeMillis by remember { mutableStateOf(0L) }
    var previousTapPosition by remember { mutableStateOf(Offset.Zero) }

    return this
        .onPointerEvent(PointerEventType.Press) { event ->
            val press = event.changes.first()
            val isInStrip = press.position.y <= stripHeight.toPx()
            if (!event.buttons.isSecondaryPressed || press.isConsumed || !isInStrip) return@onPointerEvent
            val mouseEvent = event.awtEventOrNull ?: return@onPointerEvent
            NativeWindowActions.showWindowMenu(
                window = window,
                screenX = mouseEvent.xOnScreen,
                screenY = mouseEvent.yOnScreen
            )
        }
        .pointerInput(window, stripHeight) {
            val doubleTapSlopPx = DoubleTapSlop.toPx()
            val dragThresholdPx = DragThreshold.toPx()
            val stripHeightPx = stripHeight.toPx()

            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = true)
                if (down.position.y > stripHeightPx) return@awaitEachGesture
                val downMouseEvent = currentEvent.awtEventOrNull

                val tapTimeMillis = downMouseEvent?.`when` ?: 0L
                val isSecondTap = isDoubleTap(
                    millisBetweenTaps = tapTimeMillis - previousTapTimeMillis,
                    distanceBetweenTaps = (down.position - previousTapPosition).getDistance(),
                    maximumDistance = doubleTapSlopPx
                )
                if (isSecondTap) {
                    previousTapTimeMillis = 0L
                    currentOnToggleMaximize()
                    return@awaitEachGesture
                }

                previousTapTimeMillis = tapTimeMillis
                previousTapPosition = down.position

                val dragMouseEvent = awaitDragStart(down, dragThresholdPx) ?: return@awaitEachGesture
                previousTapTimeMillis = 0L
                NativeWindowActions.beginMove(
                    window = window,
                    screenX = dragMouseEvent.xOnScreen,
                    screenY = dragMouseEvent.yOnScreen
                )
            }
        }
}

/** Whether two taps are close enough in time and place to be one double tap. */
private fun isDoubleTap(millisBetweenTaps: Long, distanceBetweenTaps: Float, maximumDistance: Float): Boolean =
    millisBetweenTaps <= DoubleTapTimeoutMillis && distanceBetweenTaps <= maximumDistance

/** Waits until the pressed mouse moves past the threshold; null when it is let go or the content uses the drag first. */
@OptIn(ExperimentalComposeUiApi::class)
private suspend fun AwaitPointerEventScope.awaitDragStart(down: PointerInputChange, dragThreshold: Float): MouseEvent? {
    while (true) {
        val dragEvent = awaitPointerEvent()
        val dragChange = dragEvent.changes.firstOrNull { change -> change.id == down.id } ?: return null
        if (!dragChange.pressed || dragChange.isConsumed) return null
        val draggedDistance = (dragChange.position - down.position).getDistance()
        if (draggedDistance > dragThreshold) return dragEvent.awtEventOrNull
    }
}
