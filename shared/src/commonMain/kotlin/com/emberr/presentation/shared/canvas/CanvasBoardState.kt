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
import com.emberr.data.local.room.entity.CanvasStrokeTool
import com.emberr.domain.canvas.CanvasContent
import com.emberr.domain.canvas.CanvasStrokePoint
import com.emberr.domain.canvas.CanvasStrokeStyle
import com.emberr.domain.canvas.isFreeText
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

internal fun CanvasSelection.withNodeToggled(nodeId: String): CanvasSelection {
    val toggledNodeIds = if (nodeId in selectedNodeIds) selectedNodeIds - nodeId else selectedNodeIds + nodeId
    return selectionOfItems(toggledNodeIds, selectedStrokeIds)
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

    fun styleFor(tool: CanvasStrokeTool): CanvasStrokeStyle = when (tool) {
        CanvasStrokeTool.PEN -> penStyle
        CanvasStrokeTool.HIGHLIGHTER -> highlighterStyle
        CanvasStrokeTool.LINE -> lineStrokeStyle
    }

    fun eraserRadiusInPixels(): Float = eraserRadius * pixelDensity

    fun addLiveStrokePoint(screenPosition: Offset, pressure: Float?) {
        val worldPosition = viewport.screenToWorld(screenPosition, pixelDensity)
        val point = CanvasStrokePoint(worldPosition.x, worldPosition.y, pressure)
        val minimumSpacing = MINIMUM_STROKE_POINT_SPACING_PIXELS / viewport.pixelsPerUnit(pixelDensity)
        if (point.isFarEnoughFrom(liveStrokePoints.lastOrNull(), minimumSpacing)) liveStrokePoints.add(point)
    }

    fun startLiveStroke(screenPosition: Offset, pressure: Float?, tool: CanvasStrokeTool) {
        liveStrokePoints.clear()
        liveStrokeTool = tool
        isFinishedStrokeWaitingToAppear = false
        addLiveStrokePoint(screenPosition, pressure)
    }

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

    fun dropActiveTool() {
        activeTool = null
        isToolPanelOpen = false
        eraserScreenPosition = null
        pointerIcon = PointerIcon.Hand
        lassoLoopPoints.clear()
    }

    fun startTextAt(screenPosition: Offset) {
        val pressedFreeText = CanvasHitTester(canvas, viewport, pixelDensity).textNodeAt(screenPosition)?.takeIf { it.isFreeText }
        val textNodeId = pressedFreeText?.nodeId ?: run {
            val pressedWorld = viewport.screenToWorld(screenPosition, pixelDensity)
            val startingHeight = freeTextStartingHeight(textToolStyle.fontSize)
            viewModel.createFreeText(pressedWorld - Offset(CANVAS_FREE_TEXT_PADDING, startingHeight / 2), startingHeight, textToolStyle)
        }
        selection = CanvasSelection.Items(setOf(textNodeId))
        editingNodeId = textNodeId
    }

    fun startLiveLine(screenPosition: Offset) {
        liveStrokePoints.clear()
        isFinishedStrokeWaitingToAppear = false
        val worldPosition = viewport.screenToWorld(screenPosition, pixelDensity)
        liveLine = worldPosition to worldPosition
    }

    fun moveLiveLineEnd(screenPosition: Offset) {
        val lineStart = liveLine?.first ?: return
        liveLine = lineStart to viewport.screenToWorld(screenPosition, pixelDensity)
    }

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

    fun eraseStrokesAlong(fromScreen: Offset, toScreen: Offset) {
        eraserScreenPosition = toScreen
        val eraserWorldRadius = eraserRadiusInPixels() / viewport.pixelsPerUnit(pixelDensity)
        val eraserPositions = eraserPositionsBetween(
            from = viewport.screenToWorld(fromScreen, pixelDensity),
            to = viewport.screenToWorld(toScreen, pixelDensity),
            spacing = eraserWorldRadius / 2
        )
        val touchedStrokeIds = canvas.strokes
            .filter { stroke -> eraserPositions.any { strokeCache.isTouchedByEraser(stroke, it, eraserWorldRadius) } }
            .mapTo(HashSet()) { it.strokeId }
        if (touchedStrokeIds.isNotEmpty()) viewModel.eraseStrokes(touchedStrokeIds)
    }

    fun addLassoLoopPoint(screenPosition: Offset) {
        val worldPosition = viewport.screenToWorld(screenPosition, pixelDensity)
        val minimumSpacing = LASSO_POINT_SPACING_PIXELS / viewport.pixelsPerUnit(pixelDensity)
        val previousPoint = lassoLoopPoints.lastOrNull()
        if (previousPoint == null || (worldPosition - previousPoint).getDistance() >= minimumSpacing) lassoLoopPoints.add(worldPosition)
    }

    fun startLassoLoop(screenPosition: Offset) {
        lassoLoopPoints.clear()
        addLassoLoopPoint(screenPosition)
    }

    fun finishLassoLoop() {
        val pickedItems = itemsMostlyInsideLoop(canvas, lassoLoopPoints.toList(), strokeCache)
        lassoLoopPoints.clear()
        editingNodeId = null
        selection = selectionOfItems(pickedItems.nodeIds, pickedItems.strokeIds)
        isSelectingMultiple = !isDesktopPlatform && !pickedItems.isEmpty
    }

    fun selectedItemsBoundsOnScreen(): Rect? {
        val worldBounds = boundsOfItems(canvas, selection.selectedNodeIds, selection.selectedStrokeIds, strokeCache) ?: return null
        return viewport.worldRectToScreen(worldBounds, pixelDensity).inflate(SELECTION_BOX_PADDING.value * pixelDensity)
    }

    fun visibleSelectionBoxOnScreen(): Rect? = if (selection.showsSelectionBox) selectedItemsBoundsOnScreen() else null

    fun isOverSelectedItems(point: Offset): Boolean = selectedItemsBoundsOnScreen()?.contains(point) == true

    fun isOverSelectionBox(point: Offset): Boolean = visibleSelectionBoxOnScreen()?.contains(point) == true

    fun scrollBoardNear(pointer: Offset, elapsedMillis: Long): Boolean {
        val push = autoscrollPushNear(pointer, boardSize.toSize(), AUTOSCROLL_EDGE_ZONE.value * pixelDensity)
        if (push == Offset.Zero || elapsedMillis <= 0L) return false
        val scrollDistance = AUTOSCROLL_TOP_SPEED_DP_PER_SECOND * pixelDensity * elapsedMillis / 1000f
        viewport = viewport.pannedBy(-push * scrollDistance)
        return true
    }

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

    fun zoomAroundBoardCenter(zoomFactor: Float) =
        animateZoom(zoomFactor, Offset(boardSize.width / 2f, boardSize.height / 2f))

    fun animatePanTo(targetPanOffset: Offset) {
        scope.launch {
            panAnimation.snapTo(viewport.panOffset)
            panAnimation.animateTo(targetPanOffset, spring(stiffness = Spring.StiffnessMediumLow)) {
                viewport = viewport.copy(panOffset = value)
            }
        }
    }

    fun glideBoard(velocity: Velocity) {
        scope.launch {
            boardGlideAnimation.snapTo(viewport.panOffset)
            boardGlideAnimation.animateDecay(Offset(velocity.x, velocity.y), boardGlideDecay) {
                viewport = viewport.copy(panOffset = value)
            }
        }
    }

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

    fun createAndEditNode(worldRect: Rect, shape: CanvasNodeShape, groupToGrowId: String? = null) {
        val newNodeId = viewModel.createNode(worldRect = worldRect, groupToGrowId = groupToGrowId, shape = shape)
        selection = CanvasSelection.Items(setOf(newNodeId))
        editingNodeId = newNodeId
    }

    fun createBoxAt(worldCenter: Offset, groupToGrowId: String?, shape: CanvasNodeShape = CanvasNodeShape.RECTANGLE) {
        val shapeSize = shape.defaultWorldSize
        createAndEditNode(rectCenteredOn(worldCenter, shapeSize.width, shapeSize.height), shape, groupToGrowId)
    }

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
