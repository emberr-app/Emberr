package com.emberr.presentation.shared.canvas

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.DecayAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.emberr.data.local.room.entity.CanvasNodeShape
import com.emberr.data.local.room.entity.CanvasSide
import com.emberr.data.local.room.entity.CanvasStrokeEntity
import com.emberr.data.local.room.entity.CanvasStrokeTool
import com.emberr.domain.canvas.CanvasContent
import com.emberr.domain.canvas.CanvasStrokePoint
import com.emberr.domain.canvas.CanvasStrokeStyle
import com.emberr.domain.canvas.isGroup
import com.emberr.domain.util.media.ImageClipboard
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.system.triggerHapticFeedback
import kotlin.math.pow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private const val LASSO_POINT_SPACING_PIXELS = 4f
private val AUTOSCROLL_EDGE_ZONE = 48.dp
private const val AUTOSCROLL_TOP_SPEED_DP_PER_SECOND = 900f

internal sealed interface CanvasSelection {
    data object None : CanvasSelection
    data class Items(val nodeIds: Set<String>, val strokeIds: Set<String> = emptySet()) : CanvasSelection
    data class Edge(val edgeId: String) : CanvasSelection
}

/** Returns a selection of the given boxes and strokes, or no selection when both sets are empty. */
internal fun selectionOfItems(nodeIds: Set<String>, strokeIds: Set<String>): CanvasSelection =
    if (nodeIds.isEmpty() && strokeIds.isEmpty()) CanvasSelection.None else CanvasSelection.Items(nodeIds, strokeIds)

internal val CanvasSelection.selectedNodeIds: Set<String>
    get() = (this as? CanvasSelection.Items)?.nodeIds.orEmpty()

internal val CanvasSelection.selectedStrokeIds: Set<String>
    get() = (this as? CanvasSelection.Items)?.strokeIds.orEmpty()

internal val CanvasSelection.selectedItemCount: Int
    get() = selectedNodeIds.size + selectedStrokeIds.size

internal val CanvasSelection.showsSelectionBox: Boolean
    get() = selectedItemCount >= 2 || selectedStrokeIds.isNotEmpty()

internal val CanvasSelection.singleSelectedNodeId: String?
    get() = selectedNodeIds.singleOrNull()?.takeIf { selectedStrokeIds.isEmpty() }

/** Returns this selection with the given box added if it was not selected, or removed if it was. */
internal fun CanvasSelection.withNodeToggled(nodeId: String): CanvasSelection {
    val toggledNodeIds = if (nodeId in selectedNodeIds) selectedNodeIds - nodeId else selectedNodeIds + nodeId
    return selectionOfItems(toggledNodeIds, selectedStrokeIds)
}

/** Returns a selection that holds only the given drawn line. */
internal fun lineOnlySelection(strokeId: String): CanvasSelection = CanvasSelection.Items(emptySet(), setOf(strokeId))

/** Returns this selection with the given stroke added if it was not selected, or removed if it was. */
internal fun CanvasSelection.withStrokeToggled(strokeId: String): CanvasSelection {
    val toggledStrokeIds = if (strokeId in selectedStrokeIds) selectedStrokeIds - strokeId else selectedStrokeIds + strokeId
    return selectionOfItems(selectedNodeIds, toggledStrokeIds)
}

internal data class CanvasContextMenuRequest(val target: CanvasSelection, val anchorOnScreen: Offset)

internal sealed interface CanvasDragPreview {
    data class DraggingEdgeEnd(
        val anchoredNodeId: String,
        val anchoredSide: CanvasSide,
        val isDraggingArrowHead: Boolean,
        val looseEndWorld: Offset,
        val snapTarget: CanvasHandle? = null,
        val detachedEdgeId: String? = null
    ) : CanvasDragPreview

    data class DrawingShape(val startWorld: Offset, val currentWorld: Offset) : CanvasDragPreview
}

@Stable
internal class CanvasBoardState(
    val viewModel: CanvasViewModel,
    private val canvasState: State<CanvasContent>,
    private val densityState: State<Float>,
    val scope: CoroutineScope,
    private val boardGlideDecay: DecayAnimationSpec<Offset>
) {
    val canvas: CanvasContent
        get() = canvasState.value
    val pixelDensity: Float
        get() = densityState.value
    var viewport by mutableStateOf(CanvasViewport())
    val edgeLabelSizes = HashMap<String, Size>()
    var selection by mutableStateOf<CanvasSelection>(CanvasSelection.None)
    var editingNodeId by mutableStateOf<String?>(null)
    var editingEdgeId by mutableStateOf<String?>(null)
    var hoveredNodeId by mutableStateOf<String?>(null)
    var dragPreview by mutableStateOf<CanvasDragPreview?>(null)
    var contextMenuRequest by mutableStateOf<CanvasContextMenuRequest?>(null)
    var pastePillAnchor by mutableStateOf<Offset?>(null)
    var isSelectingMultiple by mutableStateOf(false)
    var activeTool by mutableStateOf<CanvasTool?>(null)
    val liveStrokePoints = mutableStateListOf<CanvasStrokePoint>()
    var liveStrokeTool by mutableStateOf(CanvasStrokeTool.PEN)
    var penStyle by mutableStateOf(viewModel.savedStrokeStyle(CanvasStrokeTool.PEN))
    var highlighterStyle by mutableStateOf(viewModel.savedStrokeStyle(CanvasStrokeTool.HIGHLIGHTER))
    var eraserRadius by mutableStateOf(viewModel.savedEraserRadius())
    var textToolStyle by mutableStateOf(viewModel.savedTextStyle())
    var lineStyle by mutableStateOf(viewModel.savedLineStyle())
    var lineStrokeStyle by mutableStateOf(viewModel.savedStrokeStyle(CanvasStrokeTool.LINE))
    var hasSeenStylus by mutableStateOf(false)
    var liveLine by mutableStateOf<Pair<Offset, Offset>?>(null)
    val lassoLoopPoints = mutableStateListOf<Offset>()
    var isToolPanelOpen by mutableStateOf(false)
    var shapeToDraw by mutableStateOf(CanvasNodeShape.RECTANGLE)
    var isFinishedStrokeWaitingToAppear by mutableStateOf(false)
    var eraserScreenPosition by mutableStateOf<Offset?>(null)
    val strokeCache = CanvasStrokeCache()
    var pointerIcon by mutableStateOf(PointerIcon.Default)
    var boardSize by mutableStateOf(IntSize.Zero)
    private val zoomAnimation = Animatable(1f)
    private val panAnimation = Animatable(Offset.Zero, Offset.VectorConverter)
    private val viewportAnimationProgress = Animatable(0f)
    val boardGlideAnimation = Animatable(Offset.Zero, Offset.VectorConverter)
    val canvasFocusRequester = FocusRequester()
    val nodeScrollStates = mutableMapOf<String, ScrollState>()

    /** Returns the current pen, highlighter or line style for the given stroke tool. */
    fun styleFor(tool: CanvasStrokeTool): CanvasStrokeStyle = when (tool) {
        CanvasStrokeTool.PEN -> penStyle
        CanvasStrokeTool.HIGHLIGHTER -> highlighterStyle
        CanvasStrokeTool.LINE -> lineStrokeStyle
    }

    /** Returns the eraser size converted from dp to screen pixels. */
    fun eraserRadiusInPixels(): Float = eraserRadius * pixelDensity

    /** Adds a point to the stroke being drawn, skipping it when it is too close to the previous point. */
    fun addLiveStrokePoint(screenPosition: Offset, pressure: Float?) {
        val worldPosition = viewport.screenToWorld(screenPosition, pixelDensity)
        val point = CanvasStrokePoint(worldPosition.x, worldPosition.y, pressure)
        val minimumSpacing = MINIMUM_STROKE_POINT_SPACING_PIXELS / viewport.pixelsPerUnit(pixelDensity)
        if (point.isFarEnoughFrom(liveStrokePoints.lastOrNull(), minimumSpacing)) liveStrokePoints.add(point)
    }

    /** Starts a new pen or highlighter stroke at the given screen position with the chosen tool. */
    fun startLiveStroke(screenPosition: Offset, pressure: Float?, tool: CanvasStrokeTool) {
        liveStrokePoints.clear()
        liveStrokeTool = tool
        isFinishedStrokeWaitingToAppear = false
        addLiveStrokePoint(screenPosition, pressure)
    }

    /** Saves the stroke being drawn to the canvas with the current tool style. */
    fun finishLiveStroke() {
        val style = styleFor(liveStrokeTool)
        viewModel.addStroke(
            tool = liveStrokeTool,
            worldPoints = liveStrokePoints.toList(),
            width = style.width,
            color = style.colorName,
            opacity = style.opacity,
            usesPressure = style.usesPressure
        )
        isFinishedStrokeWaitingToAppear = true
    }

    /** Puts the current tool away, closes its panel and goes back to the hand pointer. */
    fun dropActiveTool() {
        activeTool = null
        isToolPanelOpen = false
        eraserScreenPosition = null
        pointerIcon = PointerIcon.Hand
        lassoLoopPoints.clear()
    }

    /** Creates a new free text at the screen position with the text tool style and starts editing it. */
    fun createTextAt(screenPosition: Offset) {
        val pressedWorld = viewport.screenToWorld(screenPosition, pixelDensity)
        val startingHeight = freeTextStartingHeight(textToolStyle.fontSize)
        val textNodeId = viewModel.createFreeText(pressedWorld - Offset(CANVAS_FREE_TEXT_PADDING, startingHeight / 2), startingHeight, textToolStyle)
        selection = CanvasSelection.Items(setOf(textNodeId))
        editingNodeId = textNodeId
    }

    /** Starts drawing a straight line, with both ends at the given screen position, and clears the selection. */
    fun startLiveLine(screenPosition: Offset) {
        selection = CanvasSelection.None
        liveStrokePoints.clear()
        isFinishedStrokeWaitingToAppear = false
        val worldPosition = viewport.screenToWorld(screenPosition, pixelDensity)
        liveLine = worldPosition to worldPosition
    }

    /** Moves the loose end of the line being drawn to the given screen position. */
    fun moveLiveLineEnd(screenPosition: Offset) {
        val lineStart = liveLine?.first ?: return
        liveLine = lineStart to viewport.screenToWorld(screenPosition, pixelDensity)
    }

    /** Saves the line being drawn, or throws it away if it is shorter than the minimum length on screen. */
    fun finishLiveLine(minimumScreenLength: Float) {
        val (lineStart, lineEnd) = liveLine ?: return
        val screenLength = (lineEnd - lineStart).getDistance() * viewport.pixelsPerUnit(pixelDensity)
        if (screenLength < minimumScreenLength) {
            liveLine = null
            return
        }
        viewModel.addLine(lineStart, lineEnd, lineStyle, lineStrokeStyle)
        isFinishedStrokeWaitingToAppear = true
    }

    /** Returns the topmost straight line drawn within the hit distance of the screen point, or null if there is none. */
    fun lineAt(screenPoint: Offset, hitDistance: Float): CanvasStrokeEntity? {
        val worldPoint = viewport.screenToWorld(screenPoint, pixelDensity)
        val worldHitDistance = hitDistance / viewport.pixelsPerUnit(pixelDensity)
        return canvas.strokes.lastOrNull { stroke ->
            stroke.tool == CanvasStrokeTool.LINE && strokeCache.isTouchedByCircle(stroke, worldPoint, worldHitDistance)
        }
    }

    /** Erases every stroke the eraser touches as it moves between two screen positions. */
    fun eraseStrokesAlong(fromScreen: Offset, toScreen: Offset) {
        eraserScreenPosition = toScreen
        val eraserWorldRadius = eraserRadiusInPixels() / viewport.pixelsPerUnit(pixelDensity)
        val eraserPositions = eraserPositionsBetween(
            from = viewport.screenToWorld(fromScreen, pixelDensity),
            to = viewport.screenToWorld(toScreen, pixelDensity),
            spacing = eraserWorldRadius / 2
        )
        val touchedStrokeIds = canvas.strokes
            .filter { stroke -> eraserPositions.any { strokeCache.isTouchedByCircle(stroke, it, eraserWorldRadius) } }
            .mapTo(HashSet()) { it.strokeId }
        if (touchedStrokeIds.isNotEmpty()) viewModel.eraseStrokes(touchedStrokeIds)
    }

    /** Adds a point to the lasso loop, skipping it when it is too close to the previous point. */
    fun addLassoLoopPoint(screenPosition: Offset) {
        val worldPosition = viewport.screenToWorld(screenPosition, pixelDensity)
        val minimumSpacing = LASSO_POINT_SPACING_PIXELS / viewport.pixelsPerUnit(pixelDensity)
        val previousPoint = lassoLoopPoints.lastOrNull()
        if (previousPoint == null || (worldPosition - previousPoint).getDistance() >= minimumSpacing) lassoLoopPoints.add(worldPosition)
    }

    /** Starts a new lasso loop at the given screen position. */
    fun startLassoLoop(screenPosition: Offset) {
        lassoLoopPoints.clear()
        addLassoLoopPoint(screenPosition)
    }

    /** Selects the boxes and strokes that are mostly inside the lasso loop, then clears the loop. */
    fun finishLassoLoop() {
        val pickedItems = itemsMostlyInsideLoop(canvas, lassoLoopPoints.toList(), strokeCache)
        lassoLoopPoints.clear()
        editingNodeId = null
        selection = selectionOfItems(pickedItems.nodeIds, pickedItems.strokeIds)
        isSelectingMultiple = !isDesktopPlatform && !pickedItems.isEmpty
    }

    /** Returns the padded screen rectangle around all selected items, or null when nothing is selected. */
    fun selectedItemsBoundsOnScreen(): Rect? {
        val worldBounds = boundsOfItems(canvas, selection.selectedNodeIds, selection.selectedStrokeIds, strokeCache) ?: return null
        return viewport.worldRectToScreen(worldBounds, pixelDensity).inflate(SELECTION_BOX_PADDING.value * pixelDensity)
    }

    /** Returns the selection box rectangle on screen, but only when the selection box is shown. */
    fun visibleSelectionBoxOnScreen(): Rect? = if (selection.showsSelectionBox) selectedItemsBoundsOnScreen() else null

    /** Returns true when the screen point is inside the area around the selected items. */
    fun isOverSelectedItems(point: Offset): Boolean = selectedItemsBoundsOnScreen()?.contains(point) == true

    /** Returns true when the screen point is inside the visible selection box. */
    fun isOverSelectionBox(point: Offset): Boolean = visibleSelectionBoxOnScreen()?.contains(point) == true

    /** Scrolls the board when the pointer is near its edge and returns true if it scrolled. */
    fun scrollBoardNear(pointer: Offset, elapsedMillis: Long): Boolean {
        val push = autoscrollPushNear(pointer, boardSize.toSize(), AUTOSCROLL_EDGE_ZONE.value * pixelDensity)
        if (push == Offset.Zero || elapsedMillis <= 0L) return false
        val scrollDistance = AUTOSCROLL_TOP_SPEED_DP_PER_SECOND * pixelDensity * elapsedMillis / 1000f
        viewport = viewport.pannedBy(-push * scrollDistance)
        return true
    }

    /** Smoothly zooms the board by the given factor, keeping the anchor point still on screen. */
    fun animateZoom(zoomFactor: Float, anchorOnScreen: Offset) {
        val startingZoom = if (zoomAnimation.isRunning) zoomAnimation.targetValue else viewport.zoom
        val targetZoom = (startingZoom * zoomFactor).coerceIn(CANVAS_MIN_ZOOM, CANVAS_MAX_ZOOM)
        scope.launch {
            boardGlideAnimation.stop()
            if (!zoomAnimation.isRunning) zoomAnimation.snapTo(viewport.zoom)
            zoomAnimation.animateTo(targetZoom, spring(stiffness = Spring.StiffnessMediumLow)) {
                viewport = viewport.zoomedAround(anchorOnScreen, value / viewport.zoom, pixelDensity)
            }
        }
    }

    /** Smoothly zooms the board by the given factor around the middle of the board. */
    fun zoomAroundBoardCenter(zoomFactor: Float) =
        animateZoom(zoomFactor, Offset(boardSize.width / 2f, boardSize.height / 2f))

    /** Smoothly slides the board to the given pan offset. */
    fun animatePanTo(targetPanOffset: Offset) {
        scope.launch {
            panAnimation.snapTo(viewport.panOffset)
            panAnimation.animateTo(targetPanOffset, spring(stiffness = Spring.StiffnessMediumLow)) {
                viewport = viewport.copy(panOffset = value)
            }
        }
    }

    /** Lets the board keep sliding and slowly stop after a fling, starting at the given speed. */
    fun glideBoard(velocity: Velocity) {
        scope.launch {
            boardGlideAnimation.snapTo(viewport.panOffset)
            boardGlideAnimation.animateDecay(Offset(velocity.x, velocity.y), boardGlideDecay) {
                viewport = viewport.copy(panOffset = value)
            }
        }
    }

    /** Smoothly moves and zooms the board from the current view to the target view. */
    fun animateViewportTo(target: CanvasViewport) {
        val boardCenter = Offset(boardSize.width / 2f, boardSize.height / 2f)
        val startingCenter = viewport.screenToWorld(boardCenter, pixelDensity)
        val targetCenter = target.screenToWorld(boardCenter, pixelDensity)
        val startingZoom = viewport.zoom
        scope.launch {
            boardGlideAnimation.stop()
            viewportAnimationProgress.snapTo(0f)
            viewportAnimationProgress.animateTo(1f, spring(stiffness = Spring.StiffnessMediumLow)) {
                viewport = canvasViewportCenteredOn(
                    worldCenter = lerp(startingCenter, targetCenter, value),
                    zoom = startingZoom * (target.zoom / startingZoom).pow(value),
                    screenCenter = boardCenter,
                    density = pixelDensity
                )
            }
        }
    }

    /** Moves the view to fit the largest cluster of boxes, preferring boxes that are not groups. */
    fun showBusiestArea() {
        val textBoxes = canvas.nodes.filter { !it.isGroup }
        val boxesToConsider = textBoxes.ifEmpty { canvas.nodes }
        val fittedViewport = canvasViewportFittingLargestChain(
            contentRects = boxesToConsider.map { it.worldRect },
            boardSize = boardSize.toSize(),
            density = pixelDensity
        ) ?: return
        animateViewportTo(fittedViewport)
    }

    /** Creates a new box in the given world rectangle, selects it and starts editing its text. */
    fun createAndEditNode(worldRect: Rect, shape: CanvasNodeShape, groupToGrowId: String? = null) {
        val newNodeId = viewModel.createNode(worldRect = worldRect, groupToGrowId = groupToGrowId, shape = shape)
        selection = CanvasSelection.Items(setOf(newNodeId))
        editingNodeId = newNodeId
    }

    /** Creates a default-sized box of the given shape centered on a world point and starts editing it. */
    fun createBoxAt(worldCenter: Offset, groupToGrowId: String?, shape: CanvasNodeShape = CanvasNodeShape.RECTANGLE) {
        val shapeSize = shape.defaultWorldSize
        createAndEditNode(rectCenteredOn(worldCenter, shapeSize.width, shapeSize.height), shape, groupToGrowId)
    }

    /** Shows a paste menu (desktop) or paste pill (phone) when the clipboard holds an image. */
    fun showPasteOptionIfClipboardHasImage(anchorOnScreen: Offset) {
        scope.launch {
            if (!ImageClipboard.hasImage()) return@launch
            if (isDesktopPlatform) {
                contextMenuRequest = CanvasContextMenuRequest(CanvasSelection.None, anchorOnScreen)
            } else {
                triggerHapticFeedback()
                pastePillAnchor = anchorOnScreen
            }
        }
    }
}

/** Creates the board state for a note once and keeps it across recompositions. */
@Composable
internal fun rememberCanvasBoardState(noteId: String, viewModel: CanvasViewModel): CanvasBoardState {
    val canvasState = viewModel.canvas.collectAsState()
    val densityState = rememberUpdatedState(LocalDensity.current.density)
    val scope = rememberCoroutineScope()
    val boardGlideDecay = rememberSplineBasedDecay<Offset>()
    return remember(noteId, viewModel) {
        CanvasBoardState(viewModel, canvasState, densityState, scope, boardGlideDecay)
    }
}
