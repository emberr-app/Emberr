package com.emberr.presentation.shared.canvas

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.isBackPressed
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isForwardPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.unit.dp
import com.emberr.data.local.room.entity.CanvasEdgeEntity
import com.emberr.data.local.room.entity.CanvasNodeEntity
import com.emberr.domain.canvas.isGroup
import com.emberr.domain.canvas.isImage
import kotlin.math.pow

private const val WHEEL_PAN_PIXELS_PER_NOTCH = 48f
private const val WHEEL_ZOOM_STEP = 1.1f
private val HANDLE_HIT_RADIUS = 10.dp
private val EDGE_SNAP_RADIUS = 24.dp
private val RESIZE_GRAB_DISTANCE = 6.dp
private val EDGE_HIT_DISTANCE = 6.dp

internal suspend fun PointerInputScope.handleCanvasMouseGestures(board: CanvasBoardState) {
    var lastClick: CanvasClick? = null

    fun registerClick(targetKey: String, uptimeMillis: Long, position: Offset): Boolean {
        val previousClick = lastClick
        val isDoubleClick = previousClick != null &&
            previousClick.targetKey == targetKey &&
            uptimeMillis - previousClick.uptimeMillis <= viewConfiguration.doubleTapTimeoutMillis &&
            (position - previousClick.position).getDistance() <= viewConfiguration.touchSlop * 2
        lastClick = if (isDoubleClick) null else CanvasClick(targetKey, uptimeMillis, position)
        return isDoubleClick
    }

    fun hitTester() = CanvasHitTester(board.canvas, board.viewport, density, board.edgeLabelSizes)

    fun groupTitleScreenRectOf(group: CanvasNodeEntity): Rect = hitTester().groupTitleScreenRectOf(group)

    fun textNodeAt(screenPoint: Offset, margin: Float = 0f): CanvasNodeEntity? =
        hitTester().textNodeAt(screenPoint, margin)

    fun groupAt(screenPoint: Offset, margin: Float = 0f): CanvasNodeEntity? =
        hitTester().groupAt(screenPoint, margin)

    fun nodeAt(screenPoint: Offset, margin: Float = 0f): CanvasNodeEntity? =
        hitTester().nodeAt(screenPoint, margin)

    fun handleAt(screenPoint: Offset): CanvasHandle? = hitTester().handleAt(
        screenPoint,
        candidateNodeIds = listOfNotNull(board.hoveredNodeId, board.selection.singleSelectedNodeId),
        hitRadius = HANDLE_HIT_RADIUS.toPx()
    )

    fun resizeZoneAt(screenPoint: Offset): Pair<CanvasNodeEntity, CanvasResizeEdges>? =
        hitTester().resizeZoneAt(screenPoint, RESIZE_GRAB_DISTANCE.toPx())

    fun edgeAt(screenPoint: Offset): CanvasEdgeEntity? =
        hitTester().edgeAt(screenPoint, EDGE_HIT_DISTANCE.toPx())

    fun snapTargetNear(screenPoint: Offset, anchoredNodeId: String): CanvasHandle? =
        hitTester().snapTargetNear(screenPoint, anchoredNodeId, EDGE_SNAP_RADIUS.toPx())

    fun movedLooseEnd(dragging: CanvasDragPreview.DraggingEdgeEnd, screenPoint: Offset) = dragging.copy(
        looseEndWorld = board.viewport.screenToWorld(screenPoint, density),
        snapTarget = snapTargetNear(screenPoint, dragging.anchoredNodeId)
    )

    suspend fun AwaitPointerEventScope.trackMouseDrag(onMove: (Offset) -> Unit) = trackDragUntilRelease(
        isStillHeld = { event -> event.changes.first().pressed },
        scrollBoardNear = board::scrollBoardNear,
        onMove = onMove
    )

    suspend fun AwaitPointerEventScope.drawShapeWithMouse(pressPosition: Offset, pressUptimeMillis: Long, groupToGrowId: String?) {
        val pressWorld = board.viewport.screenToWorld(pressPosition, density)
        trackMouseDrag { position ->
            if (board.dragPreview != null || (position - pressPosition).getDistance() > viewConfiguration.touchSlop) {
                board.dragPreview = CanvasDragPreview.DrawingShape(pressWorld, board.viewport.screenToWorld(position, density))
            }
        }
        val drawnShape = board.dragPreview as? CanvasDragPreview.DrawingShape
        board.dragPreview = null
        val clickTargetKey = if (groupToGrowId != null) "group-body:$groupToGrowId" else "empty"
        if (drawnShape != null) {
            board.createAndEditNode(board.shapeToDraw.rectDrawnBetween(drawnShape.startWorld, drawnShape.currentWorld), board.shapeToDraw, groupToGrowId)
        } else if (registerClick(clickTargetKey, pressUptimeMillis, pressPosition)) {
            board.createBoxAt(pressWorld, groupToGrowId = groupToGrowId, shape = board.shapeToDraw)
        }
    }

    suspend fun AwaitPointerEventScope.panBoardWithMouse(pressPosition: Offset): Boolean {
        var previousPosition = pressPosition
        var movedPastClickDistance = false
        trackDragUntilRelease(isStillHeld = { it.changes.first().pressed }) { position ->
            if ((position - pressPosition).getDistance() > viewConfiguration.touchSlop) movedPastClickDistance = true
            board.viewport = board.viewport.pannedBy(position - previousPosition)
            previousPosition = position
        }
        return movedPastClickDistance
    }

    awaitEachGesture {
        val pressEvent = awaitPressWhileTrackingHoverAndWheel(
            onHover = { screenPoint ->
                if (board.activeTool.drawsOnBoard) {
                    board.hoveredNodeId = null
                    board.pointerIcon = PointerIcon.Crosshair
                    board.eraserScreenPosition = if (board.activeTool == CanvasTool.ERASER) screenPoint else null
                } else if (board.activeTool == CanvasTool.TEXT) {
                    board.hoveredNodeId = null
                    board.pointerIcon = PointerIcon.Text
                } else if (board.activeTool == CanvasTool.LASSO) {
                    board.hoveredNodeId = null
                    val isHoveringSelectedItems = screenPoint != null && board.isOverSelectedItems(screenPoint)
                    board.pointerIcon = if (isHoveringSelectedItems) PointerIcon.Hand else PointerIcon.Crosshair
                } else {
                    board.hoveredNodeId = screenPoint?.let { nodeAt(it, margin = HANDLE_HIT_RADIUS.toPx())?.nodeId }
                    val resizeEdges = screenPoint
                        ?.takeIf { handleAt(it) == null }
                        ?.let { resizeZoneAt(it)?.second }
                    val emptySpacePointerIcon = if (board.activeTool == CanvasTool.SHAPES) PointerIcon.Default else PointerIcon.Hand
                    board.pointerIcon = resizeEdges?.let { canvasResizePointerIcon(it) } ?: emptySpacePointerIcon
                }
            },
            onWheel = { event ->
                val wheelChange = event.changes.first()
                val wheelPixels = wheelChange.scrollDelta * WHEEL_PAN_PIXELS_PER_NOTCH * density
                val boxUnderPointer = textNodeAt(wheelChange.position)
                val boxScrollState = boxUnderPointer
                    ?.let { board.nodeScrollStates[it.nodeId] }
                    ?.takeIf { it.maxValue > 0 }
                when {
                    event.keyboardModifiers.isCtrlPressed -> {
                        board.animateZoom(WHEEL_ZOOM_STEP.pow(-wheelChange.scrollDelta.y), wheelChange.position)
                        true
                    }
                    boxUnderPointer != null && boxUnderPointer.nodeId == board.editingNodeId -> false
                    boxScrollState != null && wheelPixels.y != 0f -> {
                        boxScrollState.dispatchRawDelta(wheelPixels.y)
                        board.viewport = board.viewport.pannedBy(Offset(-wheelPixels.x, 0f))
                        true
                    }
                    else -> {
                        board.viewport = board.viewport.pannedBy(-wheelPixels)
                        true
                    }
                }
            }
        )
        val pressChange = pressEvent.changes.first()
        val pressPosition = pressChange.position

        if (pressEvent.buttons.isBackPressed || pressEvent.buttons.isForwardPressed) {
            if (horizontalScrollArrivesAsBackAndForwardButtons) {
                pressChange.consume()
                val scrollDirection = if (pressEvent.buttons.isBackPressed) -1f else 1f
                board.viewport = board.viewport.pannedBy(Offset(-scrollDirection * WHEEL_PAN_PIXELS_PER_NOTCH * density, 0f))
            }
            return@awaitEachGesture
        }

        if (pressEvent.buttons.isTertiaryPressed) {
            var previousPosition = pressPosition
            pressChange.consume()
            trackDragUntilRelease(isStillHeld = { it.buttons.isTertiaryPressed }) { position ->
                board.viewport = board.viewport.pannedBy(position - previousPosition)
                previousPosition = position
            }
            return@awaitEachGesture
        }

        if (board.activeTool.drawsOrErases && !pressEvent.buttons.isSecondaryPressed) {
            pressChange.consume()
            board.canvasFocusRequester.requestFocus()
            val strokeTool = board.activeTool.strokeTool
            if (strokeTool != null) {
                board.startLiveStroke(pressPosition, pressChange.penPressure, strokeTool)
                trackOnePointerUntilLift(pressChange.id) { position, pressure -> board.addLiveStrokePoint(position, pressure) }
                board.finishLiveStroke()
            } else {
                board.viewModel.beginUndoStep()
                var previousPosition = pressPosition
                board.eraseStrokesAlong(pressPosition, pressPosition)
                trackOnePointerUntilLift(pressChange.id) { position, _ ->
                    board.eraseStrokesAlong(previousPosition, position)
                    previousPosition = position
                }
            }
            return@awaitEachGesture
        }

        if (board.activeTool == CanvasTool.LINE && !pressEvent.buttons.isSecondaryPressed) {
            pressChange.consume()
            board.canvasFocusRequester.requestFocus()
            board.startLiveLine(pressPosition)
            trackOnePointerUntilLift(pressChange.id) { position, _ -> board.moveLiveLineEnd(position) }
            board.finishLiveLine(viewConfiguration.touchSlop)
            return@awaitEachGesture
        }

        if (board.activeTool == CanvasTool.LASSO && !pressEvent.buttons.isSecondaryPressed) {
            pressChange.consume()
            board.canvasFocusRequester.requestFocus()
            if (board.isOverSelectedItems(pressPosition)) {
                dragSelectedItems(board, pressPosition)
            } else {
                board.startLassoLoop(pressPosition)
                trackOnePointerUntilLift(pressChange.id, scrollBoardNear = board::scrollBoardNear) { position, _ -> board.addLassoLoopPoint(position) }
                board.finishLassoLoop()
            }
            return@awaitEachGesture
        }

        if (board.activeTool == CanvasTool.TEXT && !pressEvent.buttons.isSecondaryPressed) {
            pressChange.consume()
            trackDragUntilRelease(isStillHeld = { it.changes.first().pressed }) {}
            board.startTextAt(pressPosition)
            return@awaitEachGesture
        }

        val editingArea = hitTester().editingAreaOf(board.editingNodeId, RESIZE_GRAB_DISTANCE.toPx())
            ?: hitTester().labelAreaOfEdge(board.editingEdgeId)
        if (editingArea != null && editingArea.contains(pressPosition)) {
            return@awaitEachGesture
        }

        if (pressEvent.buttons.isSecondaryPressed) {
            val clickedTextNode = textNodeAt(pressPosition)
            val clickedEdge = if (clickedTextNode == null) edgeAt(pressPosition) else null
            val clickedGroup = if (clickedTextNode == null && clickedEdge == null) groupAt(pressPosition) else null
            val clickedNodeId = (clickedTextNode ?: clickedGroup)?.nodeId
            val clickedInsideSelectionBox = board.isOverSelectionBox(pressPosition)
            val clickedTarget = when {
                clickedNodeId != null && clickedNodeId in board.selection.selectedNodeIds -> board.selection
                clickedNodeId == null && clickedInsideSelectionBox -> board.selection
                clickedNodeId != null -> CanvasSelection.Items(setOf(clickedNodeId))
                clickedEdge != null -> CanvasSelection.Edge(clickedEdge.edgeId)
                else -> {
                    board.showPasteOptionIfClipboardHasImage(pressPosition)
                    return@awaitEachGesture
                }
            }
            pressChange.consume()
            board.editingNodeId = null
            board.selection = clickedTarget
            board.contextMenuRequest = CanvasContextMenuRequest(clickedTarget, pressPosition)
            return@awaitEachGesture
        }

        pressChange.consume()
        board.editingNodeId = null
        board.canvasFocusRequester.requestFocus()
        val pressWorld = board.viewport.screenToWorld(pressPosition, density)
        val isShiftPressed = pressEvent.keyboardModifiers.isShiftPressed

        val handle = handleAt(pressPosition)
        if (handle != null) {
            val newEdgeEnd = CanvasDragPreview.DraggingEdgeEnd(
                anchoredNodeId = handle.nodeId,
                anchoredSide = handle.side,
                isDraggingArrowHead = true,
                looseEndWorld = pressWorld
            )
            board.dragPreview = newEdgeEnd
            trackMouseDrag { position ->
                board.dragPreview = movedLooseEnd(newEdgeEnd, position)
            }
            val snapTarget = (board.dragPreview as? CanvasDragPreview.DraggingEdgeEnd)?.snapTarget
            board.dragPreview = null
            if (snapTarget != null) {
                board.viewModel.createEdge(handle.nodeId, handle.side, snapTarget.nodeId, snapTarget.side)
            }
            return@awaitEachGesture
        }

        val resizeZone = if (isShiftPressed) null else resizeZoneAt(pressPosition)
        if (resizeZone != null) {
            val (nodeToResize, grabbedEdges) = resizeZone
            board.selection = CanvasSelection.Items(setOf(nodeToResize.nodeId))
            board.viewModel.beginUndoStep()
            val startBounds = nodeToResize.worldRect
            trackMouseDrag { position ->
                val pointerTravel = board.viewport.screenToWorld(position, density) - pressWorld
                val newBounds = startBounds.resizedFor(nodeToResize, grabbedEdges, pointerTravel)
                board.viewModel.setNodeBounds(nodeToResize.nodeId, newBounds)
            }
            return@awaitEachGesture
        }

        val pressedTextNode = textNodeAt(pressPosition)
        val pressedEdge = if (pressedTextNode == null) edgeAt(pressPosition) else null
        val groupUnderPress = if (pressedTextNode == null && pressedEdge == null) groupAt(pressPosition) else null
        val isDrawingShapeInsideGroup = board.activeTool == CanvasTool.SHAPES && groupUnderPress != null &&
            !groupTitleScreenRectOf(groupUnderPress).contains(pressPosition)
        val pressedGroup = groupUnderPress.takeUnless { isDrawingShapeInsideGroup }
        val pressedNode = pressedTextNode ?: pressedGroup
        val pressedSelectionBox = board.isOverSelectionBox(pressPosition)

        if (pressedNode != null && isShiftPressed) {
            board.selection = board.selection.withNodeToggled(pressedNode.nodeId)
            trackDragUntilRelease(isStillHeld = { it.changes.first().pressed }) {}
            return@awaitEachGesture
        }

        if (pressedNode != null) {
            if (pressedNode.nodeId !in board.selection.selectedNodeIds && !pressedSelectionBox) {
                board.selection = CanvasSelection.Items(setOf(pressedNode.nodeId))
            }
            val hasMoved = dragSelectedItems(board, pressPosition)
            if (!hasMoved) {
                board.selection = CanvasSelection.Items(setOf(pressedNode.nodeId))
                val pressedGroupTitle = pressedNode.isGroup && groupTitleScreenRectOf(pressedNode).contains(pressPosition)
                val clickTargetKey = when {
                    !pressedNode.isGroup -> "box:${pressedNode.nodeId}"
                    pressedGroupTitle -> "group-title:${pressedNode.nodeId}"
                    else -> "group-body:${pressedNode.nodeId}"
                }
                if (registerClick(clickTargetKey, pressChange.uptimeMillis, pressPosition)) {
                    if (pressedNode.isGroup && !pressedGroupTitle) {
                        board.createBoxAt(pressWorld, groupToGrowId = pressedNode.nodeId)
                    } else if (!pressedNode.isImage) {
                        board.editingNodeId = pressedNode.nodeId
                    }
                }
            }
            return@awaitEachGesture
        }

        if (pressedSelectionBox && !isShiftPressed) {
            dragSelectedItems(board, pressPosition)
            return@awaitEachGesture
        }

        if (pressedEdge != null) {
            val wasAlreadySelected = board.selection == CanvasSelection.Edge(pressedEdge.edgeId)
            board.selection = CanvasSelection.Edge(pressedEdge.edgeId)
            val pressedCurve = screenCurveFor(pressedEdge, board.canvas.nodes.associateBy { it.nodeId }, board.viewport, density)
            val grabbedArrowHead = (pressedCurve?.closestProgressTo(pressPosition) ?: 1f) >= 0.5f
            var detachedEnd: CanvasDragPreview.DraggingEdgeEnd? = null
            trackMouseDrag { position ->
                if (detachedEnd == null && (position - pressPosition).getDistance() > viewConfiguration.touchSlop) {
                    detachedEnd = CanvasDragPreview.DraggingEdgeEnd(
                        anchoredNodeId = if (grabbedArrowHead) pressedEdge.fromNodeId else pressedEdge.toNodeId,
                        anchoredSide = if (grabbedArrowHead) pressedEdge.fromSide else pressedEdge.toSide,
                        isDraggingArrowHead = grabbedArrowHead,
                        looseEndWorld = pressWorld,
                        detachedEdgeId = pressedEdge.edgeId
                    )
                }
                detachedEnd?.let { dragging -> board.dragPreview = movedLooseEnd(dragging, position) }
            }
            val snapTarget = (board.dragPreview as? CanvasDragPreview.DraggingEdgeEnd)?.snapTarget
            board.dragPreview = null
            if (snapTarget != null) {
                board.viewModel.reconnectEdge(pressedEdge.edgeId, grabbedArrowHead, snapTarget.nodeId, snapTarget.side)
            } else if (detachedEnd == null && wasAlreadySelected) {
                board.editingEdgeId = pressedEdge.edgeId
            }
            return@awaitEachGesture
        }

        if (!isShiftPressed) board.selection = CanvasSelection.None

        if (board.activeTool == CanvasTool.SHAPES) {
            drawShapeWithMouse(pressPosition, pressChange.uptimeMillis, groupToGrowId = groupUnderPress?.nodeId)
            return@awaitEachGesture
        }

        val movedPastClickDistance = panBoardWithMouse(pressPosition)
        if (!movedPastClickDistance && registerClick("empty", pressChange.uptimeMillis, pressPosition)) {
            board.createBoxAt(pressWorld, groupToGrowId = null)
        }
    }
}
