package com.emberr.presentation.shared.canvas

import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.Velocity
import com.emberr.domain.canvas.withGroupMembers
import kotlin.time.TimeSource

private const val AUTOSCROLL_TICK_MILLIS = 16L

internal data class CanvasClick(val targetKey: String, val uptimeMillis: Long, val position: Offset)

/** Waits for the next press, reporting hover moves and mouse wheel scrolls until it happens. */
internal suspend fun AwaitPointerEventScope.awaitPressWhileTrackingHoverAndWheel(
    onHover: (Offset?) -> Unit,
    onWheel: (PointerEvent) -> Boolean
): PointerEvent {
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        when (event.type) {
            PointerEventType.Press -> return event
            PointerEventType.Scroll -> {
                if (onWheel(event)) event.changes.forEach { it.consume() }
            }
            PointerEventType.Exit -> onHover(null)
            else -> onHover(event.changes.first().position)
        }
    }
}

internal enum class CanvasTouchStart { Tap, Drag, LongPress, Pinch }

internal enum class OnePointerGestureEnd { Lifted, SecondFingerDown }

internal val PointerInputChange.isFromStylus: Boolean
    get() = type == PointerType.Stylus || type == PointerType.Eraser

internal val PointerInputChange.penPressure: Float?
    get() = if (type == PointerType.Stylus) pressure else null

/** Follows one finger or pen until it lifts or a second finger lands, reporting each move and autoscrolling. */
internal suspend fun AwaitPointerEventScope.trackOnePointerUntilLift(
    pointerId: PointerId,
    scrollBoardNear: ((pointer: Offset, elapsedMillis: Long) -> Boolean)? = null,
    onMove: (position: Offset, pressure: Float?) -> Unit
): OnePointerGestureEnd {
    val autoscroll = DragAutoscroll()
    while (true) {
        val event = awaitPointerEventWhileAutoscrolling(autoscroll, scrollBoardNear) { pointer -> onMove(pointer, null) } ?: continue
        event.changes.forEach { it.consume() }
        if (event.changes.count { it.pressed } >= 2) return OnePointerGestureEnd.SecondFingerDown
        val change = event.changes.firstOrNull { it.id == pointerId } ?: return OnePointerGestureEnd.Lifted
        change.historical.forEach { onMove(it.position, change.penPressure) }
        onMove(change.position, change.penPressure)
        if (!change.pressed) return OnePointerGestureEnd.Lifted
        autoscroll.followPointer(change.position, viewConfiguration.touchSlop)
    }
}

/** Watches a new touch and decides whether it is a tap, a drag or the start of a pinch. */
internal suspend fun AwaitPointerEventScope.awaitTouchStart(downId: PointerId, downPosition: Offset): CanvasTouchStart {
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        event.changes.forEach { it.consume() }
        if (event.changes.count { it.pressed } >= 2) return CanvasTouchStart.Pinch
        val change = event.changes.firstOrNull { it.id == downId } ?: return CanvasTouchStart.Tap
        if (!change.pressed) return CanvasTouchStart.Tap
        if ((change.position - downPosition).getDistance() > viewConfiguration.touchSlop) return CanvasTouchStart.Drag
    }
}

internal class BoardPinchEnd(val releaseVelocity: Velocity, val tapFingerCount: Int?)

/** Follows fingers pinching and panning the board until all lift, then returns the fling speed and tap count. */
internal suspend fun AwaitPointerEventScope.trackPinchAndPan(
    firstFingerDown: PointerInputChange?,
    onTransform: (centroid: Offset, pan: Offset, zoom: Float) -> Unit
): BoardPinchEnd {
    val velocityTracker = VelocityTracker()
    var totalPan = Offset.Zero
    val fingerStartPositions = mutableMapOf<PointerId, Offset>()
    firstFingerDown?.let { fingerStartPositions[it.id] = it.position }
    var mostFingersDown = 0
    var anyFingerMoved = false
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        mostFingersDown = maxOf(mostFingersDown, event.changes.count { it.pressed || it.previousPressed })
        event.changes.forEach { change ->
            val startPosition = fingerStartPositions.getOrPut(change.id) { change.previousPosition }
            if ((change.position - startPosition).getDistance() > viewConfiguration.touchSlop) anyFingerMoved = true
        }
        if (event.changes.none { it.pressed }) {
            velocityTracker.addPosition(event.changes.first().uptimeMillis, totalPan)
            val fastestGlide = viewConfiguration.maximumFlingVelocity
            val releaseVelocity = velocityTracker.calculateVelocity(Velocity(fastestGlide, fastestGlide))
            val isFingerTap = firstFingerDown != null && !anyFingerMoved &&
                event.changes.first().uptimeMillis - firstFingerDown.uptimeMillis <= viewConfiguration.longPressTimeoutMillis
            return BoardPinchEnd(releaseVelocity, if (isFingerTap) mostFingersDown else null)
        }
        val centroid = event.calculateCentroid(useCurrent = true)
        val pan = event.calculatePan()
        if (centroid != Offset.Unspecified) onTransform(centroid, pan, event.calculateZoom())
        totalPan += pan
        velocityTracker.addPosition(event.changes.first().uptimeMillis, totalPan)
        event.changes.forEach { it.consume() }
    }
}

/** Follows a drag until it is released, reporting each move and returning the final position. */
internal suspend fun AwaitPointerEventScope.trackDragUntilRelease(
    isStillHeld: (PointerEvent) -> Boolean,
    scrollBoardNear: ((pointer: Offset, elapsedMillis: Long) -> Boolean)? = null,
    onMove: (Offset) -> Unit
): Offset {
    val autoscroll = DragAutoscroll()
    while (true) {
        val event = awaitPointerEventWhileAutoscrolling(autoscroll, scrollBoardNear, onMove) ?: continue
        val change = event.changes.first()
        change.consume()
        if (!isStillHeld(event)) return change.position
        autoscroll.followPointer(change.position, viewConfiguration.touchSlop)
        onMove(change.position)
    }
}

private class DragAutoscroll {
    private var dragStart: Offset? = null
    private var previousTick = TimeSource.Monotonic.markNow()
    var latestPosition: Offset? = null
        private set
    var hasTraveledPastSlop = false
        private set

    /** Remembers the latest pointer position and notes once it has moved past the touch slop. */
    fun followPointer(position: Offset, touchSlop: Float) {
        val start = dragStart ?: position.also { dragStart = it }
        if ((position - start).getDistance() > touchSlop) hasTraveledPastSlop = true
        latestPosition = position
    }

    /** Returns how many milliseconds passed since the last call and restarts the timer. */
    fun millisSincePreviousTick(): Long {
        val elapsedMillis = previousTick.elapsedNow().inWholeMilliseconds
        previousTick = TimeSource.Monotonic.markNow()
        return elapsedMillis
    }
}

/** Waits for the next pointer event, scrolling the board in small ticks when the pointer rests near its edge. */
private suspend fun AwaitPointerEventScope.awaitPointerEventWhileAutoscrolling(
    autoscroll: DragAutoscroll,
    scrollBoardNear: ((pointer: Offset, elapsedMillis: Long) -> Boolean)?,
    onBoardScrolled: (pointer: Offset) -> Unit
): PointerEvent? {
    val autoscrollPointer = autoscroll.latestPosition?.takeIf { scrollBoardNear != null && autoscroll.hasTraveledPastSlop }
    val event = if (autoscrollPointer != null) {
        withTimeoutOrNull(AUTOSCROLL_TICK_MILLIS) { awaitPointerEvent(PointerEventPass.Initial) }
    } else {
        awaitPointerEvent(PointerEventPass.Initial)
    }
    val elapsedMillis = autoscroll.millisSincePreviousTick()
    if (autoscrollPointer != null && scrollBoardNear?.invoke(autoscrollPointer, elapsedMillis) == true) {
        onBoardScrolled(autoscrollPointer)
    }
    return event
}

/** Moves the selected boxes and strokes with the pointer until release and returns true if they moved. */
internal suspend fun AwaitPointerEventScope.dragSelectedItems(board: CanvasBoardState, downPosition: Offset): Boolean {
    val selectedStrokeIds = board.selection.selectedStrokeIds
    val movingNodeIds = board.canvas.withGroupMembers(board.selection.selectedNodeIds)
    val nodeStartPositions = board.canvas.nodes.filter { it.nodeId in movingNodeIds }.associate { it.nodeId to Offset(it.x, it.y) }
    val strokeStartPositions = board.canvas.strokes.filter { it.strokeId in selectedStrokeIds }.associate { it.strokeId to Offset(it.x, it.y) }
    val downWorld = board.viewport.screenToWorld(downPosition, board.pixelDensity)
    var hasMoved = false
    board.viewModel.beginUndoStep()
    trackDragUntilRelease(isStillHeld = { event -> event.changes.any { it.pressed } }, scrollBoardNear = board::scrollBoardNear) { position ->
        if ((position - downPosition).getDistance() > viewConfiguration.touchSlop) hasMoved = true
        if (hasMoved) {
            val travel = board.viewport.screenToWorld(position, board.pixelDensity) - downWorld
            board.viewModel.moveNodes(nodeStartPositions, travel)
            board.viewModel.moveStrokes(strokeStartPositions, travel)
        }
    }
    return hasMoved
}
