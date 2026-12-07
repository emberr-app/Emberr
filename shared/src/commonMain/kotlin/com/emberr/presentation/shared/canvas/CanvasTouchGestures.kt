package com.emberr.presentation.shared.canvas

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.unit.dp
import com.emberr.domain.canvas.isFreeText
import com.emberr.domain.canvas.isGroup
import com.emberr.domain.canvas.isImage
import com.emberr.domain.util.system.triggerHapticFeedback
import kotlinx.coroutines.launch

private val TOUCH_HANDLE_HIT_RADIUS = 22.dp
private val TOUCH_RESIZE_GRAB_DISTANCE = 14.dp
private val TOUCH_EDGE_HIT_DISTANCE = 14.dp
private val TOUCH_EDGE_SNAP_RADIUS = 32.dp
private const val UNDO_TAP_FINGER_COUNT = 2
private const val REDO_TAP_FINGER_COUNT = 3

/** Handles every phone finger and stylus gesture on the board: drawing, selecting, dragging, pinching and tapping. */
internal suspend fun PointerInputScope.handleCanvasTouchGestures(board: CanvasBoardState) {
    var lastTap: CanvasClick? = null

    /** Records a phone tap and returns true when it completes a double tap on the same target. */
    fun registerTap(targetKey: String, uptimeMillis: Long, position: Offset): Boolean {
        val previousTap = lastTap
        val isDoubleTap = previousTap != null &&
            previousTap.targetKey == targetKey &&
            uptimeMillis - previousTap.uptimeMillis <= viewConfiguration.doubleTapTimeoutMillis &&
            (position - previousTap.position).getDistance() <= viewConfiguration.touchSlop * 2
        lastTap = if (isDoubleTap) null else CanvasClick(targetKey, uptimeMillis, position)
        return isDoubleTap
    }

    /** Creates a hit tester for the current board content and view, used to find what a finger touched. */
    fun hitTester() = CanvasHitTester(board.canvas, board.viewport, density, board.edgeLabelSizes)

    /** Returns the dragged arrow end moved to the finger, snapping to a nearby box side if there is one. */
    fun movedLooseEnd(dragging: CanvasDragPreview.DraggingEdgeEnd, screenPoint: Offset) = dragging.copy(
        looseEndWorld = board.viewport.screenToWorld(screenPoint, density),
        snapTarget = hitTester().snapTargetNear(screenPoint, dragging.anchoredNodeId, TOUCH_EDGE_SNAP_RADIUS.toPx())
    )

    /** Follows a phone finger drag until every finger lifts, autoscrolling the board near its edges. */
    suspend fun AwaitPointerEventScope.trackTouchDrag(onMove: (Offset) -> Unit) = trackDragUntilRelease(
        isStillHeld = { event -> event.changes.any { it.pressed } },
        scrollBoardNear = board::scrollBoardNear,
        onMove = onMove
    )

    /** Pans and zooms the board with fingers, then undoes on a two-finger tap, redoes on three, or glides. */
    suspend fun AwaitPointerEventScope.panAndPinchBoardThenGlide(firstFingerDown: PointerInputChange? = null) {
        val pinchEnd = trackPinchAndPan(firstFingerDown) { centroid, pan, zoom ->
            board.viewport = board.viewport.pannedBy(pan).zoomedAround(centroid, zoom, density)
        }
        val isEditingText = board.editingNodeId != null || board.editingEdgeId != null
        when {
            !isEditingText && pinchEnd.tapFingerCount == UNDO_TAP_FINGER_COUNT -> board.viewModel.undo()
            !isEditingText && pinchEnd.tapFingerCount == REDO_TAP_FINGER_COUNT -> board.viewModel.redo()
            else -> board.glideBoard(pinchEnd.releaseVelocity)
        }
    }

    /** Draws a lasso loop with one finger and selects what it circles, or switches to panning if a second finger lands. */
    suspend fun AwaitPointerEventScope.drawLassoLoopOrPan(down: PointerInputChange) {
        board.startLassoLoop(down.position)
        val loopEnd = if (currentEvent.changes.count { it.pressed } >= 2) {
            OnePointerGestureEnd.SecondFingerDown
        } else {
            trackOnePointerUntilLift(down.id, scrollBoardNear = board::scrollBoardNear) { position, _ -> board.addLassoLoopPoint(position) }
        }
        if (loopEnd == OnePointerGestureEnd.Lifted) {
            board.finishLassoLoop()
        } else {
            board.lassoLoopPoints.clear()
            panAndPinchBoardThenGlide(firstFingerDown = down)
        }
    }

    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val touchStoppedAGlide = board.boardGlideAnimation.isRunning
        if (touchStoppedAGlide) board.scope.launch { board.boardGlideAnimation.stop() }
        board.pastePillAnchor = null
        board.isToolPanelOpen = false
        if (down.isFromStylus) board.hasSeenStylus = true
        if (board.activeTool == CanvasTool.LASSO) {
            down.consume()
            val pressedInsideSelectedItems = board.isOverSelectedItems(down.position)
            when {
                pressedInsideSelectedItems -> dragSelectedItems(board, down.position)
                board.hasSeenStylus && !down.isFromStylus -> panAndPinchBoardThenGlide(firstFingerDown = down)
                else -> drawLassoLoopOrPan(down)
            }
            return@awaitEachGesture
        }
        if (board.activeTool.drawsOnBoard && board.hasSeenStylus && !down.isFromStylus) {
            down.consume()
            panAndPinchBoardThenGlide(firstFingerDown = down)
            return@awaitEachGesture
        }
        if (board.activeTool == CanvasTool.LINE) {
            down.consume()
            val pressedLine = board.lineAt(down.position, TOUCH_EDGE_HIT_DISTANCE.toPx())
            if (pressedLine != null) {
                board.selection = lineOnlySelection(pressedLine.strokeId)
                board.isSelectingMultiple = false
                dragSelectedItems(board, down.position)
                return@awaitEachGesture
            }
            board.startLiveLine(down.position)
            val gestureEnd = if (currentEvent.changes.count { it.pressed } >= 2) {
                OnePointerGestureEnd.SecondFingerDown
            } else {
                trackOnePointerUntilLift(down.id) { position, _ -> board.moveLiveLineEnd(position) }
            }
            if (gestureEnd == OnePointerGestureEnd.Lifted) {
                board.finishLiveLine(viewConfiguration.touchSlop)
            } else {
                board.liveLine = null
                panAndPinchBoardThenGlide(firstFingerDown = down)
            }
            return@awaitEachGesture
        }
        if (board.activeTool.drawsOrErases) {
            down.consume()
            val strokeTool = board.activeTool.strokeTool
            var previousPosition = down.position
            if (strokeTool != null) {
                board.startLiveStroke(down.position, down.penPressure, strokeTool)
            } else {
                board.viewModel.beginUndoStep()
                board.eraseStrokesAlong(down.position, down.position)
            }
            val gestureEnd = if (currentEvent.changes.count { it.pressed } >= 2) {
                OnePointerGestureEnd.SecondFingerDown
            } else {
                trackOnePointerUntilLift(down.id) { position, pressure ->
                    if (strokeTool != null) {
                        board.addLiveStrokePoint(position, pressure)
                    } else {
                        board.eraseStrokesAlong(previousPosition, position)
                        previousPosition = position
                    }
                }
            }
            board.eraserScreenPosition = null
            if (strokeTool != null && gestureEnd == OnePointerGestureEnd.Lifted) board.finishLiveStroke() else board.liveStrokePoints.clear()
            if (gestureEnd == OnePointerGestureEnd.SecondFingerDown) panAndPinchBoardThenGlide(firstFingerDown = down)
            return@awaitEachGesture
        }
        val downPosition = down.position
        val tester = hitTester()
        val editingArea = tester.editingAreaOf(board.editingNodeId, TOUCH_RESIZE_GRAB_DISTANCE.toPx())
            ?: tester.labelAreaOfEdge(board.editingEdgeId)
        if (editingArea != null && editingArea.contains(downPosition)) return@awaitEachGesture

        down.consume()
        val downWorld = board.viewport.screenToWorld(downPosition, density)
        val singleSelectedIds = if (board.isSelectingMultiple) emptyList() else listOfNotNull(board.selection.singleSelectedNodeId)
        val handle = tester.handleAt(downPosition, singleSelectedIds, TOUCH_HANDLE_HIT_RADIUS.toPx())
        val resizeZone = if (handle == null && singleSelectedIds.isNotEmpty()) {
            tester.resizeZoneAt(downPosition, TOUCH_RESIZE_GRAB_DISTANCE.toPx(), onlyNodeIds = singleSelectedIds.toSet())
        } else {
            null
        }
        val pressedLine = board.lineAt(downPosition, TOUCH_EDGE_HIT_DISTANCE.toPx())
        val pressedTextNode = if (pressedLine == null) tester.textNodeAt(downPosition) else null
        val pressedEdge = if (pressedLine == null && pressedTextNode == null) tester.edgeAt(downPosition, TOUCH_EDGE_HIT_DISTANCE.toPx()) else null
        val pressedGroup = if (pressedLine == null && pressedTextNode == null && pressedEdge == null) tester.groupAt(downPosition) else null
        val pressedNode = pressedTextNode ?: pressedGroup
        val pressedSelectionBox = board.isOverSelectionBox(downPosition)

        val touchStart = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            awaitTouchStart(down.id, downPosition)
        } ?: CanvasTouchStart.LongPress

        when (touchStart) {
            CanvasTouchStart.Pinch -> panAndPinchBoardThenGlide(firstFingerDown = down.takeUnless { touchStoppedAGlide })

            CanvasTouchStart.Tap -> {
                if (touchStoppedAGlide) return@awaitEachGesture
                if (board.activeTool == CanvasTool.TEXT && tester.textNodeAt(downPosition)?.isFreeText != true) {
                    board.createTextAt(downPosition)
                    return@awaitEachGesture
                }
                if (board.isSelectingMultiple) {
                    if (pressedLine != null) {
                        board.selection = board.selection.withStrokeToggled(pressedLine.strokeId)
                        if (board.selection == CanvasSelection.None) board.isSelectingMultiple = false
                    } else if (pressedNode != null) {
                        board.selection = board.selection.withNodeToggled(pressedNode.nodeId)
                        if (board.selection == CanvasSelection.None) board.isSelectingMultiple = false
                    } else if (!pressedSelectionBox) {
                        board.selection = CanvasSelection.None
                        board.isSelectingMultiple = false
                    }
                    return@awaitEachGesture
                }
                board.editingNodeId = null
                board.canvasFocusRequester.requestFocus()
                when {
                    pressedLine != null -> board.selection = lineOnlySelection(pressedLine.strokeId)
                    pressedNode != null -> {
                        val wasTheOnlySelectedItem = board.selection == CanvasSelection.Items(setOf(pressedNode.nodeId))
                        board.selection = CanvasSelection.Items(setOf(pressedNode.nodeId))
                        val pressedGroupTitle = pressedNode.isGroup && tester.groupTitleScreenRectOf(pressedNode).contains(downPosition)
                        val tapTargetKey = when {
                            !pressedNode.isGroup -> "box:${pressedNode.nodeId}"
                            pressedGroupTitle -> "group-title:${pressedNode.nodeId}"
                            else -> "group-body:${pressedNode.nodeId}"
                        }
                        if (pressedNode.isFreeText && wasTheOnlySelectedItem) {
                            board.editingNodeId = pressedNode.nodeId
                        } else if (registerTap(tapTargetKey, down.uptimeMillis, downPosition)) {
                            if (pressedNode.isGroup && !pressedGroupTitle) {
                                board.createBoxAt(downWorld, groupToGrowId = pressedNode.nodeId)
                            } else if (!pressedNode.isImage) {
                                board.editingNodeId = pressedNode.nodeId
                            }
                        }
                    }
                    pressedEdge != null -> {
                        if (board.selection == CanvasSelection.Edge(pressedEdge.edgeId)) {
                            board.editingEdgeId = pressedEdge.edgeId
                        } else {
                            board.selection = CanvasSelection.Edge(pressedEdge.edgeId)
                        }
                    }
                    else -> {
                        board.selection = CanvasSelection.None
                        if (registerTap("empty", down.uptimeMillis, downPosition)) {
                            board.createBoxAt(downWorld, groupToGrowId = null)
                        }
                    }
                }
            }

            CanvasTouchStart.LongPress -> {
                when {
                    pressedLine != null || pressedNode != null -> {
                        triggerHapticFeedback()
                        board.editingNodeId = null
                        val alreadySelectedNodeIds = if (board.isSelectingMultiple) board.selection.selectedNodeIds else emptySet()
                        val alreadySelectedStrokeIds = if (board.isSelectingMultiple) board.selection.selectedStrokeIds else emptySet()
                        board.selection = CanvasSelection.Items(
                            nodeIds = alreadySelectedNodeIds + listOfNotNull(pressedNode?.nodeId),
                            strokeIds = alreadySelectedStrokeIds + listOfNotNull(pressedLine?.strokeId)
                        )
                        board.isSelectingMultiple = true
                        dragSelectedItems(board, downPosition)
                    }
                    pressedEdge != null -> {
                        triggerHapticFeedback()
                        board.editingNodeId = null
                        board.selection = CanvasSelection.Edge(pressedEdge.edgeId)
                        board.isSelectingMultiple = true
                    }
                    else -> board.showPasteOptionIfClipboardHasImage(downPosition)
                }
            }

            CanvasTouchStart.Drag -> {
                board.editingNodeId = null
                board.canvasFocusRequester.requestFocus()
                when {
                    handle != null -> {
                        val newEdgeEnd = CanvasDragPreview.DraggingEdgeEnd(
                            anchoredNodeId = handle.nodeId,
                            anchoredSide = handle.side,
                            isDraggingArrowHead = true,
                            looseEndWorld = downWorld
                        )
                        board.dragPreview = newEdgeEnd
                        trackTouchDrag { position ->
                            board.dragPreview = movedLooseEnd(newEdgeEnd, position)
                        }
                        val snapTarget = (board.dragPreview as? CanvasDragPreview.DraggingEdgeEnd)?.snapTarget
                        board.dragPreview = null
                        if (snapTarget != null) {
                            board.viewModel.createEdge(handle.nodeId, handle.side, snapTarget.nodeId, snapTarget.side)
                        }
                    }
                    resizeZone != null -> {
                        val (nodeToResize, grabbedEdges) = resizeZone
                        board.viewModel.beginUndoStep()
                        val startBounds = nodeToResize.worldRect
                        trackTouchDrag { position ->
                            val pointerTravel = board.viewport.screenToWorld(position, density) - downWorld
                            val newBounds = startBounds.resizedFor(nodeToResize, grabbedEdges, pointerTravel)
                            board.viewModel.setNodeBounds(nodeToResize.nodeId, newBounds)
                        }
                    }
                    pressedSelectionBox -> dragSelectedItems(board, downPosition)
                    pressedLine != null -> {
                        if (pressedLine.strokeId !in board.selection.selectedStrokeIds) {
                            board.selection = lineOnlySelection(pressedLine.strokeId)
                            board.isSelectingMultiple = false
                        }
                        dragSelectedItems(board, downPosition)
                    }
                    pressedNode != null -> {
                        if (pressedNode.nodeId !in board.selection.selectedNodeIds) {
                            board.selection = CanvasSelection.Items(setOf(pressedNode.nodeId))
                            board.isSelectingMultiple = false
                        }
                        dragSelectedItems(board, downPosition)
                    }
                    pressedEdge != null -> {
                        board.selection = CanvasSelection.Edge(pressedEdge.edgeId)
                        board.isSelectingMultiple = false
                        val pressedCurve = screenCurveFor(pressedEdge, board.canvas.nodes.associateBy { it.nodeId }, board.viewport, density)
                        val grabbedArrowHead = (pressedCurve?.closestProgressTo(downPosition) ?: 1f) >= 0.5f
                        val detachedEnd = CanvasDragPreview.DraggingEdgeEnd(
                            anchoredNodeId = if (grabbedArrowHead) pressedEdge.fromNodeId else pressedEdge.toNodeId,
                            anchoredSide = if (grabbedArrowHead) pressedEdge.fromSide else pressedEdge.toSide,
                            isDraggingArrowHead = grabbedArrowHead,
                            looseEndWorld = downWorld,
                            detachedEdgeId = pressedEdge.edgeId
                        )
                        board.dragPreview = detachedEnd
                        trackTouchDrag { position ->
                            board.dragPreview = movedLooseEnd(detachedEnd, position)
                        }
                        val snapTarget = (board.dragPreview as? CanvasDragPreview.DraggingEdgeEnd)?.snapTarget
                        board.dragPreview = null
                        if (snapTarget != null) {
                            board.viewModel.reconnectEdge(pressedEdge.edgeId, grabbedArrowHead, snapTarget.nodeId, snapTarget.side)
                        }
                    }
                    else -> panAndPinchBoardThenGlide()
                }
            }
        }
    }
}
