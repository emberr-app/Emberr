package com.emberr.presentation.shared.canvas

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isBackPressed
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isForwardPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import com.emberr.data.local.room.entity.CanvasEdgeEntity
import com.emberr.data.local.room.entity.CanvasNodeEntity
import com.emberr.data.local.room.entity.CanvasNodeShape
import com.emberr.data.local.room.entity.CanvasSide
import com.emberr.data.local.room.entity.CanvasStrokeTool
import com.emberr.domain.canvas.CanvasStrokePoint
import com.emberr.domain.canvas.CanvasStrokeStyle
import com.emberr.domain.canvas.CanvasViewPosition
import com.emberr.domain.canvas.isFreeText
import com.emberr.domain.canvas.textStyle
import com.emberr.domain.canvas.isGroup
import com.emberr.domain.canvas.isImage
import com.emberr.domain.util.media.ImageClipboard
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.system.triggerHapticFeedback
import com.emberr.domain.canvas.withGroupMembers
import com.emberr.presentation.shared.StickyNoteWindowBus
import com.emberr.presentation.shared.components.DesktopSidebarToggleButton
import com.emberr.presentation.shared.components.DesktopSidebarToggleGap
import com.emberr.presentation.shared.components.KmpBackHandler
import com.emberr.presentation.shared.components.LocalDesktopSidebarToggle
import com.emberr.presentation.shared.components.MobileMenuScrimFadeMillis
import com.emberr.presentation.shared.components.mobileMenuScrimAlpha
import com.emberr.presentation.shared.components.shownCanvasGroupTitle
import com.emberr.ui.theme.LocalAppIsDark
import com.emberr.ui.theme.highlightBackgroundFor
import com.emberr.ui.theme.LocalHoldsPaperGrainStill
import com.emberr.ui.theme.LocalPaperGrainMover
import com.emberr.ui.theme.NotePaperTextureBox
import com.emberr.ui.theme.PaperTextureArea
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.canvas_add_label
import emberr.shared.generated.resources.canvas_create_group
import emberr.shared.generated.resources.canvas_duplicate
import emberr.shared.generated.resources.canvas_edit_label
import emberr.shared.generated.resources.canvas_paste_image
import emberr.shared.generated.resources.canvas_ungroup
import emberr.shared.generated.resources.common_delete
import emberr.shared.generated.resources.copy
import emberr.shared.generated.resources.group
import emberr.shared.generated.resources.image
import emberr.shared.generated.resources.square
import emberr.shared.generated.resources.text_type
import emberr.shared.generated.resources.trash
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.time.TimeSource

private const val GRID_SPACING_UNITS = 20f
private const val WHEEL_PAN_PIXELS_PER_NOTCH = 48f
private const val WHEEL_ZOOM_STEP = 1.1f
private const val EDGE_MIN_CONTROL_UNITS = 30f
private const val EDGE_MAX_CONTROL_UNITS = 150f
private val HANDLE_RADIUS = 5.dp
private val HANDLE_HIT_RADIUS = 10.dp
private val EDGE_SNAP_RADIUS = 24.dp
private const val SNAPPED_HANDLE_SCALE = 1.5f
private val RESIZE_GRAB_DISTANCE = 6.dp
private val TOUCH_HANDLE_RADIUS = 7.dp
private val TOUCH_HANDLE_HIT_RADIUS = 22.dp
private val TOUCH_RESIZE_GRAB_DISTANCE = 14.dp
private val TOUCH_EDGE_HIT_DISTANCE = 14.dp
private val TOUCH_EDGE_SNAP_RADIUS = 32.dp
private val FREE_TEXT_MIN_TEXT_WIDTH = 8.dp
private val TOOL_PANEL_BOTTOM_CLEARANCE = 76.dp
private val TOOL_PANEL_MIN_HEIGHT = 120.dp
private const val FREE_TEXT_SIZE_CHANGE_TO_SAVE = 0.5f
private val KEYBOARD_CLEARANCE = 24.dp
private const val ZOOM_BUTTON_STEP = 1.25f
private const val VIEW_POSITION_SAVE_DELAY_MILLIS = 500L
private const val TOOL_SETTINGS_SAVE_DELAY_MILLIS = 300L
private const val CONTROLS_RETURN_DELAY_MILLIS = 600L
private const val CONTROLS_FADE_OUT_MILLIS = 150
private const val CONTROLS_FADE_IN_MILLIS = 250
private val MOBILE_TOOL_PANEL_TOP_CLEARANCE = 66.dp
private val MOBILE_TOOL_PANEL_BOTTOM_CLEARANCE = 76.dp
private val MOBILE_TITLE_PILL_END_SPACE = 116.dp
private val EDGE_HIT_DISTANCE = 6.dp
private val EDGE_LABEL_CORNER_RADIUS = 4.dp
private val EDGE_LABEL_HORIZONTAL_PADDING = 6.dp
private val EDGE_LABEL_VERTICAL_PADDING = 2.dp
private val EDGE_LABEL_MIN_EDITING_WIDTH = 40.dp
private const val EDGE_LABEL_TEXT_ALPHA = 0.8f
internal val EDGE_STROKE_WIDTH = 1.5.dp
internal val SELECTED_EDGE_STROKE_WIDTH = 2.5.dp
internal val ARROW_SIZE = 9.dp
private val CARD_CORNER_RADIUS = 6.dp
private val GROUP_CORNER_RADIUS = 10.dp
internal const val DOT_ALPHA = 0.18f
private const val COLORED_GROUP_FILL_ALPHA = 0.35f
private const val GROUP_TITLE_ALPHA = 0.75f
private const val GROUP_BORDER_ALPHA = 0.35f
private const val SHAPE_LINE_ALPHA = 0.45f
private const val LASSO_POINT_SPACING_PIXELS = 4f
private val SELECTION_LINE_WIDTH = 1.5.dp
private val SELECTION_DASH_LENGTH = 6.dp
private val SELECTION_DASH_GAP = 4.dp
internal val SELECTION_BOX_PADDING = 6.dp
private val SELECTION_BOX_CORNER_RADIUS = 6.dp
private val AUTOSCROLL_EDGE_ZONE = 48.dp
private const val AUTOSCROLL_TOP_SPEED_DP_PER_SECOND = 900f
private const val AUTOSCROLL_TICK_MILLIS = 16L
private const val UNDO_TAP_FINGER_COUNT = 2
private const val REDO_TAP_FINGER_COUNT = 3

private sealed interface CanvasSelection {
    data object None : CanvasSelection
    data class Items(val nodeIds: Set<String>, val strokeIds: Set<String> = emptySet()) : CanvasSelection
    data class Edge(val edgeId: String) : CanvasSelection
}

private fun selectionOfItems(nodeIds: Set<String>, strokeIds: Set<String>): CanvasSelection =
    if (nodeIds.isEmpty() && strokeIds.isEmpty()) CanvasSelection.None else CanvasSelection.Items(nodeIds, strokeIds)

private val CanvasSelection.selectedNodeIds: Set<String>
    get() = (this as? CanvasSelection.Items)?.nodeIds.orEmpty()

private val CanvasSelection.selectedStrokeIds: Set<String>
    get() = (this as? CanvasSelection.Items)?.strokeIds.orEmpty()

private val CanvasSelection.selectedItemCount: Int
    get() = selectedNodeIds.size + selectedStrokeIds.size

private val CanvasSelection.showsSelectionBox: Boolean
    get() = selectedItemCount >= 2 || selectedStrokeIds.isNotEmpty()

private val CanvasSelection.singleSelectedNodeId: String?
    get() = selectedNodeIds.singleOrNull()?.takeIf { selectedStrokeIds.isEmpty() }

private fun CanvasSelection.withNodeToggled(nodeId: String): CanvasSelection {
    val toggledNodeIds = if (nodeId in selectedNodeIds) selectedNodeIds - nodeId else selectedNodeIds + nodeId
    return selectionOfItems(toggledNodeIds, selectedStrokeIds)
}

private data class CanvasContextMenuRequest(val target: CanvasSelection, val anchorOnScreen: Offset)

private data class CanvasClick(val targetKey: String, val uptimeMillis: Long, val position: Offset)

private sealed interface CanvasDragPreview {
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

@Composable
fun CanvasScreen(
    noteId: String,
    modifier: Modifier = Modifier,
    isStickyNote: Boolean = false,
    isEmbedded: Boolean = false,
    isActive: Boolean = true,
    isFullScreen: Boolean = false,
    onToggleFullScreen: (() -> Unit)? = null,
    showBackButton: Boolean = true,
    onNavigateBack: () -> Unit = {},
    viewModel: CanvasViewModel = koinViewModel(key = "canvas:$noteId")
) {
    LaunchedEffect(noteId) { viewModel.loadCanvas(noteId) }

    val canvas by viewModel.canvas.collectAsState()
    val isAddingImage by viewModel.isAddingImage.collectAsState()
    val isFavorite by viewModel.isFavorite.collectAsState()
    var viewport by remember(noteId) { mutableStateOf(CanvasViewport()) }
    val edgeLabelSizes = remember(noteId) { HashMap<String, Size>() }
    var selection by remember(noteId) { mutableStateOf<CanvasSelection>(CanvasSelection.None) }
    var editingNodeId by remember(noteId) { mutableStateOf<String?>(null) }
    var editingEdgeId by remember(noteId) { mutableStateOf<String?>(null) }
    var hoveredNodeId by remember(noteId) { mutableStateOf<String?>(null) }
    var dragPreview by remember(noteId) { mutableStateOf<CanvasDragPreview?>(null) }
    var contextMenuRequest by remember(noteId) { mutableStateOf<CanvasContextMenuRequest?>(null) }
    var pastePillAnchor by remember(noteId) { mutableStateOf<Offset?>(null) }
    var isSelectingMultiple by remember(noteId) { mutableStateOf(false) }
    var isDotGridVisible by remember(noteId) { mutableStateOf(viewModel.isDotGridVisible(noteId)) }
    var activeTool by remember(noteId) { mutableStateOf<CanvasTool?>(null) }
    val liveStrokePoints = remember(noteId) { mutableStateListOf<CanvasStrokePoint>() }
    var liveStrokeTool by remember(noteId) { mutableStateOf(CanvasStrokeTool.PEN) }
    var penStyle by remember { mutableStateOf(viewModel.savedStrokeStyle(CanvasStrokeTool.PEN)) }
    var highlighterStyle by remember { mutableStateOf(viewModel.savedStrokeStyle(CanvasStrokeTool.HIGHLIGHTER)) }
    var eraserRadius by remember { mutableStateOf(viewModel.savedEraserRadius()) }
    var textToolStyle by remember { mutableStateOf(viewModel.savedTextStyle()) }
    var lineStyle by remember { mutableStateOf(viewModel.savedLineStyle()) }
    var lineStrokeStyle by remember { mutableStateOf(viewModel.savedStrokeStyle(CanvasStrokeTool.LINE)) }
    var hasSeenStylus by remember { mutableStateOf(false) }
    var liveLine by remember(noteId) { mutableStateOf<Pair<Offset, Offset>?>(null) }
    val lassoLoopPoints = remember(noteId) { mutableStateListOf<Offset>() }
    var isToolPanelOpen by remember(noteId) { mutableStateOf(false) }
    var isToolListOpen by remember(noteId) { mutableStateOf(false) }
    var toolPillWidthPx by remember(noteId) { mutableIntStateOf(0) }
    var toolListWidthPx by remember(noteId) { mutableIntStateOf(0) }
    var shapeToDraw by remember(noteId) { mutableStateOf(CanvasNodeShape.RECTANGLE) }
    var areControlsHidden by remember(noteId) { mutableStateOf(false) }
    var isFinishedStrokeWaitingToAppear by remember(noteId) { mutableStateOf(false) }
    var eraserScreenPosition by remember(noteId) { mutableStateOf<Offset?>(null) }
    val strokeCache = remember(noteId) { CanvasStrokeCache() }
    var pointerIcon by remember(noteId) { mutableStateOf(PointerIcon.Default) }
    var boardSize by remember(noteId) { mutableStateOf(IntSize.Zero) }
    var hasRestoredViewPosition by remember(noteId) { mutableStateOf(false) }
    val zoomAnimation = remember(noteId) { Animatable(1f) }
    val panAnimation = remember(noteId) { Animatable(Offset.Zero, Offset.VectorConverter) }
    val viewportAnimationProgress = remember(noteId) { Animatable(0f) }
    val boardGlideAnimation = remember(noteId) { Animatable(Offset.Zero, Offset.VectorConverter) }
    val boardGlideDecay = rememberSplineBasedDecay<Offset>()
    val zoomScope = rememberCoroutineScope()
    val pasteScope = rememberCoroutineScope()
    val canvasFocusRequester = remember { FocusRequester() }
    val hazeState = remember { HazeState() }
    val nodeScrollStates = remember(noteId) { mutableMapOf<String, ScrollState>() }
    var previousEditingNodeId by remember(noteId) { mutableStateOf<String?>(null) }
    LaunchedEffect(editingNodeId) {
        val finishedNodeId = previousEditingNodeId
        previousEditingNodeId = editingNodeId
        if (finishedNodeId != null && finishedNodeId != editingNodeId) viewModel.finishTextEditing(finishedNodeId)
    }
    var previousEditingEdgeId by remember(noteId) { mutableStateOf<String?>(null) }
    LaunchedEffect(editingEdgeId) {
        val finishedEdgeId = previousEditingEdgeId
        previousEditingEdgeId = editingEdgeId
        if (finishedEdgeId != null && finishedEdgeId != editingEdgeId) viewModel.finishEdgeLabelEditing(finishedEdgeId)
    }
    LaunchedEffect(selection) {
        val labelEdgeId = editingEdgeId ?: return@LaunchedEffect
        if (selection != CanvasSelection.Edge(labelEdgeId)) editingEdgeId = null
    }
    LaunchedEffect(canvas.edges) {
        val edgeIds = canvas.edges.mapTo(HashSet()) { it.edgeId }
        edgeLabelSizes.keys.retainAll(edgeIds)
    }
    LaunchedEffect(isActive, isFullScreen) {
        if (!isEmbedded) return@LaunchedEffect
        if (isActive) {
            canvasFocusRequester.requestFocus()
        } else {
            editingNodeId = null
            selection = CanvasSelection.None
            isSelectingMultiple = false
            hoveredNodeId = null
            pointerIcon = PointerIcon.Hand
            activeTool = null
            eraserScreenPosition = null
            isToolPanelOpen = false
            isToolListOpen = false
            areControlsHidden = false
            pastePillAnchor = null
        }
    }

    val pixelDensity = LocalDensity.current.density

    fun currentViewPosition(): CanvasViewPosition {
        val worldCenter = viewport.screenToWorld(Offset(boardSize.width / 2f, boardSize.height / 2f), pixelDensity)
        return CanvasViewPosition(centerX = worldCenter.x, centerY = worldCenter.y, zoom = viewport.zoom)
    }

    LaunchedEffect(noteId, boardSize) {
        if (hasRestoredViewPosition || boardSize == IntSize.Zero) return@LaunchedEffect
        viewModel.savedViewPosition(noteId)?.let { saved ->
            viewport = canvasViewportCenteredOn(
                worldCenter = Offset(saved.centerX, saved.centerY),
                zoom = saved.zoom,
                screenCenter = Offset(boardSize.width / 2f, boardSize.height / 2f),
                density = pixelDensity
            )
        }
        hasRestoredViewPosition = true
    }

    LaunchedEffect(noteId, hasRestoredViewPosition) {
        if (!hasRestoredViewPosition) return@LaunchedEffect
        snapshotFlow { currentViewPosition() }.collectLatest { position ->
            delay(VIEW_POSITION_SAVE_DELAY_MILLIS)
            viewModel.saveViewPosition(noteId, position)
        }
    }

    DisposableEffect(noteId) {
        onDispose {
            if (hasRestoredViewPosition) viewModel.saveViewPosition(noteId, currentViewPosition())
        }
    }
    val backgroundColor = MaterialTheme.colorScheme.background
    val dotColor = MaterialTheme.colorScheme.onSurface.copy(alpha = DOT_ALPHA)
    val edgeColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
    val accentColor = MaterialTheme.colorScheme.primary
    val handleFillColor = MaterialTheme.colorScheme.surface
    val handleBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
    val strokeInkColor = MaterialTheme.colorScheme.onSurface
    val isDarkTheme = LocalAppIsDark.current

    LaunchedEffect(penStyle, highlighterStyle, eraserRadius, textToolStyle, lineStyle, lineStrokeStyle) {
        delay(TOOL_SETTINGS_SAVE_DELAY_MILLIS)
        viewModel.saveStrokeStyle(CanvasStrokeTool.PEN, penStyle)
        viewModel.saveStrokeStyle(CanvasStrokeTool.HIGHLIGHTER, highlighterStyle)
        viewModel.saveEraserRadius(eraserRadius)
        viewModel.saveTextStyle(textToolStyle)
        viewModel.saveLineStyle(lineStyle)
        viewModel.saveStrokeStyle(CanvasStrokeTool.LINE, lineStrokeStyle)
    }

    fun styleFor(tool: CanvasStrokeTool): CanvasStrokeStyle = when (tool) {
        CanvasStrokeTool.PEN -> penStyle
        CanvasStrokeTool.HIGHLIGHTER -> highlighterStyle
        CanvasStrokeTool.LINE -> lineStrokeStyle
    }

    fun eraserRadiusInPixels(): Float = eraserRadius * pixelDensity

    fun penInkColorFor(colorName: String?, opacity: Float): Color =
        (CanvasInkColor.named(colorName)?.color ?: strokeInkColor).copy(alpha = opacity)

    LaunchedEffect(canvas.strokes) {
        if (isFinishedStrokeWaitingToAppear) {
            liveStrokePoints.clear()
            liveLine = null
            isFinishedStrokeWaitingToAppear = false
        }
    }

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

    suspend fun AwaitPointerEventScope.dragSelectedItems(downPosition: Offset): Boolean {
        val selectedStrokeIds = selection.selectedStrokeIds
        val movingNodeIds = canvas.withGroupMembers(selection.selectedNodeIds)
        val nodeStartPositions = canvas.nodes.filter { it.nodeId in movingNodeIds }.associate { it.nodeId to Offset(it.x, it.y) }
        val strokeStartPositions = canvas.strokes.filter { it.strokeId in selectedStrokeIds }.associate { it.strokeId to Offset(it.x, it.y) }
        val downWorld = viewport.screenToWorld(downPosition, pixelDensity)
        var hasMoved = false
        viewModel.beginUndoStep()
        trackDragUntilRelease(isStillHeld = { event -> event.changes.any { it.pressed } }, scrollBoardNear = ::scrollBoardNear) { position ->
            if ((position - downPosition).getDistance() > viewConfiguration.touchSlop) hasMoved = true
            if (hasMoved) {
                val travel = viewport.screenToWorld(position, pixelDensity) - downWorld
                viewModel.moveNodes(nodeStartPositions, travel)
                viewModel.moveStrokes(strokeStartPositions, travel)
            }
        }
        return hasMoved
    }

    fun animateZoom(zoomFactor: Float, anchorOnScreen: Offset) {
        val startingZoom = if (zoomAnimation.isRunning) zoomAnimation.targetValue else viewport.zoom
        val targetZoom = (startingZoom * zoomFactor).coerceIn(CANVAS_MIN_ZOOM, CANVAS_MAX_ZOOM)
        zoomScope.launch {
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
        zoomScope.launch {
            panAnimation.snapTo(viewport.panOffset)
            panAnimation.animateTo(targetPanOffset, spring(stiffness = Spring.StiffnessMediumLow)) {
                viewport = viewport.copy(panOffset = value)
            }
        }
    }

    fun glideBoard(velocity: Velocity) {
        zoomScope.launch {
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
        zoomScope.launch {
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

    fun leaveEditingAndSelection() {
        editingNodeId = null
        selection = CanvasSelection.None
        isSelectingMultiple = false
        canvasFocusRequester.requestFocus()
    }

    val keyboardHeightPx = WindowInsets.ime.getBottom(LocalDensity.current)
    val isKeyboardOpen = keyboardHeightPx > 0
    val textBeingEdited = editingNodeId?.let { nodeId -> "box:$nodeId" } ?: editingEdgeId?.let { edgeId -> "label:$edgeId" }
    var textEditedWithKeyboard by remember(noteId) { mutableStateOf<String?>(null) }
    LaunchedEffect(isKeyboardOpen, textBeingEdited) {
        when {
            isDesktopPlatform -> Unit
            textBeingEdited == null -> textEditedWithKeyboard = null
            isKeyboardOpen -> textEditedWithKeyboard = textBeingEdited
            textBeingEdited == textEditedWithKeyboard -> leaveEditingAndSelection()
        }
    }
    val keyboardClearancePx = with(LocalDensity.current) { KEYBOARD_CLEARANCE.toPx() }
    fun editingEdgeLabelWorldRect(): Rect? {
        val edge = canvas.edges.firstOrNull { it.edgeId == editingEdgeId } ?: return null
        val worldCurve = worldCurveFor(edge, canvas.nodes.associateBy { it.nodeId }) ?: return null
        return edgeLabelWorldRect(worldCurve, edgeLabelSizes[edge.edgeId] ?: Size.Zero)
    }

    LaunchedEffect(editingNodeId, editingEdgeId, keyboardHeightPx, boardSize) {
        if (isDesktopPlatform || (isEmbedded && !isFullScreen) || keyboardHeightPx == 0) return@LaunchedEffect
        val editingWorldRect = canvas.nodes.firstOrNull { it.nodeId == editingNodeId }?.worldRect
            ?: editingEdgeLabelWorldRect()
            ?: return@LaunchedEffect
        val editingRect = viewport.worldRectToScreen(editingWorldRect, pixelDensity)
        val visibleBottom = boardSize.height - keyboardHeightPx - keyboardClearancePx
        val hiddenBelowKeyboard = editingRect.bottom - visibleBottom
        if (hiddenBelowKeyboard <= 0f) return@LaunchedEffect
        val roomAboveBox = (editingRect.top - keyboardClearancePx).coerceAtLeast(0f)
        animatePanTo(viewport.panOffset - Offset(0f, minOf(hiddenBelowKeyboard, roomAboveBox)))
    }

    fun closeToolCards() {
        isToolListOpen = false
        isToolPanelOpen = false
    }

    KmpBackHandler(enabled = !isDesktopPlatform && activeTool != null) {
        dropActiveTool()
    }

    KmpBackHandler(enabled = !isDesktopPlatform && (editingNodeId != null || selection != CanvasSelection.None)) {
        leaveEditingAndSelection()
    }

    KmpBackHandler(enabled = !isDesktopPlatform && (isToolListOpen || isToolPanelOpen)) {
        closeToolCards()
    }

    val drawingControlsAlpha = remember(noteId) { Animatable(1f) }
    LaunchedEffect(noteId) {
        snapshotFlow {
            val isDrawingStrokeOrLine = !isFinishedStrokeWaitingToAppear && (liveStrokePoints.isNotEmpty() || liveLine != null)
            !isDesktopPlatform && (isDrawingStrokeOrLine || lassoLoopPoints.isNotEmpty() || eraserScreenPosition != null)
        }.collectLatest { isPenOnBoard ->
            if (isPenOnBoard) {
                drawingControlsAlpha.animateTo(0f, tween(CONTROLS_FADE_OUT_MILLIS))
            } else {
                delay(CONTROLS_RETURN_DELAY_MILLIS)
                drawingControlsAlpha.animateTo(1f, tween(CONTROLS_FADE_IN_MILLIS))
            }
        }
    }

    fun deleteItems(target: CanvasSelection) {
        when (target) {
            is CanvasSelection.Items -> viewModel.deleteNodesAndStrokes(target.nodeIds, target.strokeIds)
            is CanvasSelection.Edge -> viewModel.deleteEdge(target.edgeId)
            CanvasSelection.None -> Unit
        }
        editingNodeId = null
        selection = CanvasSelection.None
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

    fun placeShapeAtBoardCenter(shape: CanvasNodeShape) {
        dropActiveTool()
        val boardCenter = Offset(boardSize.width / 2f, boardSize.height / 2f)
        createBoxAt(viewport.screenToWorld(boardCenter, pixelDensity), groupToGrowId = null, shape = shape)
    }

    fun boardCenterInWorld(): Offset = viewport.screenToWorld(Offset(boardSize.width / 2f, boardSize.height / 2f), pixelDensity)

    val pickImages = rememberCanvasImagesPicker { pickedFiles -> viewModel.addImagesFromFiles(pickedFiles, boardCenterInWorld()) }

    fun showPasteOptionIfClipboardHasImage(anchorOnScreen: Offset) {
        pasteScope.launch {
            if (!ImageClipboard.hasImage()) return@launch
            if (isDesktopPlatform) {
                contextMenuRequest = CanvasContextMenuRequest(CanvasSelection.None, anchorOnScreen)
            } else {
                triggerHapticFeedback()
                pastePillAnchor = anchorOnScreen
            }
        }
    }

    fun contextMenuOptionsFor(target: CanvasSelection): List<CanvasMenuOption> {
        val deleteOption = CanvasMenuOption(Res.string.common_delete, Res.drawable.trash, isDestructive = true) { deleteItems(target) }
        if (target is CanvasSelection.Edge) {
            val hasLabel = canvas.edges.any { it.edgeId == target.edgeId && !it.label.isNullOrBlank() }
            val labelOption = CanvasMenuOption(if (hasLabel) Res.string.canvas_edit_label else Res.string.canvas_add_label, Res.drawable.text_type) {
                selection = target
                editingEdgeId = target.edgeId
            }
            return listOf(labelOption, deleteOption)
        }
        if (target !is CanvasSelection.Items) return listOf(deleteOption)
        val clickedGroup = target.singleSelectedNodeId?.let { nodeId ->
            canvas.nodes.firstOrNull { it.nodeId == nodeId && it.isGroup }
        }
        val groupingOption = when {
            clickedGroup != null -> CanvasMenuOption(Res.string.canvas_ungroup, Res.drawable.square) {
                viewModel.ungroup(clickedGroup.nodeId)
                selection = CanvasSelection.None
            }
            target.nodeIds.isNotEmpty() -> CanvasMenuOption(Res.string.canvas_create_group, Res.drawable.group) {
                val newGroupId = viewModel.createGroup(target.nodeIds)
                selection = newGroupId?.let { CanvasSelection.Items(setOf(it)) } ?: CanvasSelection.None
            }
            else -> null
        }
        val duplicateOption = CanvasMenuOption(Res.string.canvas_duplicate, Res.drawable.copy) {
            val copies = viewModel.duplicateItems(target.nodeIds, target.strokeIds)
            editingNodeId = null
            selection = copies?.let { selectionOfItems(it.nodeIds, it.strokeIds) } ?: CanvasSelection.None
        }
        return listOfNotNull(groupingOption, duplicateOption, deleteOption)
    }

    NotePaperTextureBox(
        area = PaperTextureArea.CANVAS,
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
    ) {
        val paperGrainMover = LocalPaperGrainMover.current
        LaunchedEffect(noteId, paperGrainMover) {
            var previousPanOffset = viewport.panOffset
            snapshotFlow { viewport.panOffset }.collect { panOffset ->
                paperGrainMover.moveGrainBy(panOffset - previousPanOffset)
                previousPanOffset = panOffset
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState)
                .background(backgroundColor)
                .onSizeChanged { boardSize = it }
                .pointerHoverIcon(pointerIcon)
                .focusRequester(canvasFocusRequester)
                .focusable()
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val isEditingGroupTitle = canvas.nodes.any { it.nodeId == editingNodeId && it.isGroup }
                    val isEditingText = editingNodeId != null || editingEdgeId != null
                    val isCommandPressed = event.isCtrlPressed || event.isMetaPressed
                    when {
                        event.key == Key.Escape && activeTool != null -> {
                            dropActiveTool()
                            true
                        }
                        !isEditingText && isCommandPressed && event.key == Key.Z && !event.isShiftPressed -> {
                            viewModel.undo()
                            true
                        }
                        !isEditingText && isCommandPressed &&
                            (event.key == Key.Y || (event.key == Key.Z && event.isShiftPressed)) -> {
                            viewModel.redo()
                            true
                        }
                        (event.key == Key.Escape || event.key == Key.Enter) && editingEdgeId != null -> {
                            editingEdgeId = null
                            canvasFocusRequester.requestFocus()
                            true
                        }
                        event.key == Key.Escape && editingNodeId != null -> {
                            editingNodeId = null
                            canvasFocusRequester.requestFocus()
                            true
                        }
                        event.key == Key.Enter && isEditingGroupTitle -> {
                            editingNodeId = null
                            canvasFocusRequester.requestFocus()
                            true
                        }
                        !isEditingText && isCommandPressed && event.key == Key.V -> {
                            viewModel.pasteImageFromClipboard(boardCenterInWorld())
                            true
                        }
                        !isEditingText && (event.key == Key.Delete || event.key == Key.Backspace) -> {
                            deleteItems(selection)
                            true
                        }
                        else -> false
                    }
                }
                .pointerInput(noteId) {
                    if (isDesktopPlatform) return@pointerInput
                    var lastTap: CanvasClick? = null

                    fun registerTap(targetKey: String, uptimeMillis: Long, position: Offset): Boolean {
                        val previousTap = lastTap
                        val isDoubleTap = previousTap != null &&
                            previousTap.targetKey == targetKey &&
                            uptimeMillis - previousTap.uptimeMillis <= viewConfiguration.doubleTapTimeoutMillis &&
                            (position - previousTap.position).getDistance() <= viewConfiguration.touchSlop * 2
                        lastTap = if (isDoubleTap) null else CanvasClick(targetKey, uptimeMillis, position)
                        return isDoubleTap
                    }

                    fun hitTester() = CanvasHitTester(canvas, viewport, density, edgeLabelSizes)

                    fun movedLooseEnd(dragging: CanvasDragPreview.DraggingEdgeEnd, screenPoint: Offset) = dragging.copy(
                        looseEndWorld = viewport.screenToWorld(screenPoint, density),
                        snapTarget = hitTester().snapTargetNear(screenPoint, dragging.anchoredNodeId, TOUCH_EDGE_SNAP_RADIUS.toPx())
                    )

                    suspend fun AwaitPointerEventScope.trackTouchDrag(onMove: (Offset) -> Unit) = trackDragUntilRelease(
                        isStillHeld = { event -> event.changes.any { it.pressed } },
                        scrollBoardNear = ::scrollBoardNear,
                        onMove = onMove
                    )

                    suspend fun AwaitPointerEventScope.panAndPinchBoardThenGlide(firstFingerDown: PointerInputChange? = null) {
                        val pinchEnd = trackPinchAndPan(firstFingerDown) { centroid, pan, zoom ->
                            viewport = viewport.pannedBy(pan).zoomedAround(centroid, zoom, density)
                        }
                        val isEditingText = editingNodeId != null || editingEdgeId != null
                        when {
                            !isEditingText && pinchEnd.tapFingerCount == UNDO_TAP_FINGER_COUNT -> viewModel.undo()
                            !isEditingText && pinchEnd.tapFingerCount == REDO_TAP_FINGER_COUNT -> viewModel.redo()
                            else -> glideBoard(pinchEnd.releaseVelocity)
                        }
                    }

                    suspend fun AwaitPointerEventScope.drawLassoLoopOrPan(down: PointerInputChange) {
                        startLassoLoop(down.position)
                        val loopEnd = if (currentEvent.changes.count { it.pressed } >= 2) {
                            OnePointerGestureEnd.SecondFingerDown
                        } else {
                            trackOnePointerUntilLift(down.id, scrollBoardNear = ::scrollBoardNear) { position, _ -> addLassoLoopPoint(position) }
                        }
                        if (loopEnd == OnePointerGestureEnd.Lifted) {
                            finishLassoLoop()
                        } else {
                            lassoLoopPoints.clear()
                            panAndPinchBoardThenGlide(firstFingerDown = down)
                        }
                    }

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        val touchStoppedAGlide = boardGlideAnimation.isRunning
                        if (touchStoppedAGlide) zoomScope.launch { boardGlideAnimation.stop() }
                        pastePillAnchor = null
                        isToolPanelOpen = false
                        if (activeTool == CanvasTool.SHAPES) dropActiveTool()
                        if (down.isFromStylus) hasSeenStylus = true
                        if (activeTool == CanvasTool.LASSO) {
                            down.consume()
                            val pressedInsideSelectedItems = isOverSelectedItems(down.position)
                            when {
                                pressedInsideSelectedItems -> dragSelectedItems(down.position)
                                hasSeenStylus && !down.isFromStylus -> panAndPinchBoardThenGlide(firstFingerDown = down)
                                else -> drawLassoLoopOrPan(down)
                            }
                            return@awaitEachGesture
                        }
                        if (activeTool.drawsOnBoard && hasSeenStylus && !down.isFromStylus) {
                            down.consume()
                            panAndPinchBoardThenGlide(firstFingerDown = down)
                            return@awaitEachGesture
                        }
                        if (activeTool == CanvasTool.LINE) {
                            down.consume()
                            startLiveLine(down.position)
                            val gestureEnd = if (currentEvent.changes.count { it.pressed } >= 2) {
                                OnePointerGestureEnd.SecondFingerDown
                            } else {
                                trackOnePointerUntilLift(down.id) { position, _ -> moveLiveLineEnd(position) }
                            }
                            if (gestureEnd == OnePointerGestureEnd.Lifted) {
                                finishLiveLine(viewConfiguration.touchSlop)
                            } else {
                                liveLine = null
                                panAndPinchBoardThenGlide(firstFingerDown = down)
                            }
                            return@awaitEachGesture
                        }
                        if (activeTool.drawsOrErases) {
                            down.consume()
                            val strokeTool = activeTool.strokeTool
                            var previousPosition = down.position
                            if (strokeTool != null) {
                                startLiveStroke(down.position, down.penPressure, strokeTool)
                            } else {
                                viewModel.beginUndoStep()
                                eraseStrokesAlong(down.position, down.position)
                            }
                            val gestureEnd = if (currentEvent.changes.count { it.pressed } >= 2) {
                                OnePointerGestureEnd.SecondFingerDown
                            } else {
                                trackOnePointerUntilLift(down.id) { position, pressure ->
                                    if (strokeTool != null) {
                                        addLiveStrokePoint(position, pressure)
                                    } else {
                                        eraseStrokesAlong(previousPosition, position)
                                        previousPosition = position
                                    }
                                }
                            }
                            eraserScreenPosition = null
                            if (strokeTool != null && gestureEnd == OnePointerGestureEnd.Lifted) finishLiveStroke() else liveStrokePoints.clear()
                            if (gestureEnd == OnePointerGestureEnd.SecondFingerDown) panAndPinchBoardThenGlide(firstFingerDown = down)
                            return@awaitEachGesture
                        }
                        val downPosition = down.position
                        val tester = hitTester()
                        val editingArea = tester.editingAreaOf(editingNodeId, TOUCH_RESIZE_GRAB_DISTANCE.toPx())
                            ?: tester.labelAreaOfEdge(editingEdgeId)
                        if (editingArea != null && editingArea.contains(downPosition)) return@awaitEachGesture

                        down.consume()
                        val downWorld = viewport.screenToWorld(downPosition, density)
                        val singleSelectedIds = if (isSelectingMultiple) emptyList() else listOfNotNull(selection.singleSelectedNodeId)
                        val handle = tester.handleAt(downPosition, singleSelectedIds, TOUCH_HANDLE_HIT_RADIUS.toPx())
                        val resizeZone = if (handle == null && singleSelectedIds.isNotEmpty()) {
                            tester.resizeZoneAt(downPosition, TOUCH_RESIZE_GRAB_DISTANCE.toPx(), onlyNodeIds = singleSelectedIds.toSet())
                        } else {
                            null
                        }
                        val pressedTextNode = tester.textNodeAt(downPosition)
                        val pressedEdge = if (pressedTextNode == null) tester.edgeAt(downPosition, TOUCH_EDGE_HIT_DISTANCE.toPx()) else null
                        val pressedGroup = if (pressedTextNode == null && pressedEdge == null) tester.groupAt(downPosition) else null
                        val pressedNode = pressedTextNode ?: pressedGroup
                        val pressedSelectionBox = isOverSelectionBox(downPosition)

                        val touchStart = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                            awaitTouchStart(down.id, downPosition)
                        } ?: CanvasTouchStart.LongPress

                        when (touchStart) {
                            CanvasTouchStart.Pinch -> panAndPinchBoardThenGlide(firstFingerDown = down.takeUnless { touchStoppedAGlide })

                            CanvasTouchStart.Tap -> {
                                if (touchStoppedAGlide) return@awaitEachGesture
                                if (activeTool == CanvasTool.TEXT) {
                                    startTextAt(downPosition)
                                    return@awaitEachGesture
                                }
                                if (isSelectingMultiple) {
                                    if (pressedNode != null) {
                                        selection = selection.withNodeToggled(pressedNode.nodeId)
                                        if (selection == CanvasSelection.None) isSelectingMultiple = false
                                    } else if (!pressedSelectionBox) {
                                        selection = CanvasSelection.None
                                        isSelectingMultiple = false
                                    }
                                    return@awaitEachGesture
                                }
                                editingNodeId = null
                                canvasFocusRequester.requestFocus()
                                when {
                                    pressedNode != null -> {
                                        selection = CanvasSelection.Items(setOf(pressedNode.nodeId))
                                        val pressedGroupTitle = pressedNode.isGroup && tester.groupTitleScreenRectOf(pressedNode).contains(downPosition)
                                        val tapTargetKey = when {
                                            !pressedNode.isGroup -> "box:${pressedNode.nodeId}"
                                            pressedGroupTitle -> "group-title:${pressedNode.nodeId}"
                                            else -> "group-body:${pressedNode.nodeId}"
                                        }
                                        if (registerTap(tapTargetKey, down.uptimeMillis, downPosition)) {
                                            if (pressedNode.isGroup && !pressedGroupTitle) {
                                                createBoxAt(downWorld, groupToGrowId = pressedNode.nodeId)
                                            } else if (!pressedNode.isImage) {
                                                editingNodeId = pressedNode.nodeId
                                            }
                                        }
                                    }
                                    pressedEdge != null -> {
                                        if (selection == CanvasSelection.Edge(pressedEdge.edgeId)) {
                                            editingEdgeId = pressedEdge.edgeId
                                        } else {
                                            selection = CanvasSelection.Edge(pressedEdge.edgeId)
                                        }
                                    }
                                    else -> {
                                        selection = CanvasSelection.None
                                        if (registerTap("empty", down.uptimeMillis, downPosition)) {
                                            createBoxAt(downWorld, groupToGrowId = null)
                                        }
                                    }
                                }
                            }

                            CanvasTouchStart.LongPress -> {
                                when {
                                    pressedNode != null -> {
                                        triggerHapticFeedback()
                                        editingNodeId = null
                                        val alreadySelectedNodeIds = if (isSelectingMultiple) selection.selectedNodeIds else emptySet()
                                        val alreadySelectedStrokeIds = if (isSelectingMultiple) selection.selectedStrokeIds else emptySet()
                                        selection = CanvasSelection.Items(alreadySelectedNodeIds + pressedNode.nodeId, alreadySelectedStrokeIds)
                                        isSelectingMultiple = true
                                        dragSelectedItems(downPosition)
                                    }
                                    pressedEdge != null -> {
                                        triggerHapticFeedback()
                                        editingNodeId = null
                                        selection = CanvasSelection.Edge(pressedEdge.edgeId)
                                        isSelectingMultiple = true
                                    }
                                    else -> showPasteOptionIfClipboardHasImage(downPosition)
                                }
                            }

                            CanvasTouchStart.Drag -> {
                                editingNodeId = null
                                canvasFocusRequester.requestFocus()
                                when {
                                    handle != null -> {
                                        val newEdgeEnd = CanvasDragPreview.DraggingEdgeEnd(
                                            anchoredNodeId = handle.nodeId,
                                            anchoredSide = handle.side,
                                            isDraggingArrowHead = true,
                                            looseEndWorld = downWorld
                                        )
                                        dragPreview = newEdgeEnd
                                        trackTouchDrag { position ->
                                            dragPreview = movedLooseEnd(newEdgeEnd, position)
                                        }
                                        val snapTarget = (dragPreview as? CanvasDragPreview.DraggingEdgeEnd)?.snapTarget
                                        dragPreview = null
                                        if (snapTarget != null) {
                                            viewModel.createEdge(handle.nodeId, handle.side, snapTarget.nodeId, snapTarget.side)
                                        }
                                    }
                                    resizeZone != null -> {
                                        val (nodeToResize, grabbedEdges) = resizeZone
                                        viewModel.beginUndoStep()
                                        val startBounds = nodeToResize.worldRect
                                        trackTouchDrag { position ->
                                            val pointerTravel = viewport.screenToWorld(position, density) - downWorld
                                            val newBounds = startBounds.resizedFor(nodeToResize, grabbedEdges, pointerTravel)
                                            viewModel.setNodeBounds(nodeToResize.nodeId, newBounds)
                                        }
                                    }
                                    pressedSelectionBox -> dragSelectedItems(downPosition)
                                    pressedNode != null -> {
                                        if (pressedNode.nodeId !in selection.selectedNodeIds) {
                                            selection = CanvasSelection.Items(setOf(pressedNode.nodeId))
                                            isSelectingMultiple = false
                                        }
                                        dragSelectedItems(downPosition)
                                    }
                                    pressedEdge != null -> {
                                        selection = CanvasSelection.Edge(pressedEdge.edgeId)
                                        isSelectingMultiple = false
                                        val pressedCurve = screenCurveFor(pressedEdge, canvas.nodes.associateBy { it.nodeId }, viewport, density)
                                        val grabbedArrowHead = (pressedCurve?.closestProgressTo(downPosition) ?: 1f) >= 0.5f
                                        val detachedEnd = CanvasDragPreview.DraggingEdgeEnd(
                                            anchoredNodeId = if (grabbedArrowHead) pressedEdge.fromNodeId else pressedEdge.toNodeId,
                                            anchoredSide = if (grabbedArrowHead) pressedEdge.fromSide else pressedEdge.toSide,
                                            isDraggingArrowHead = grabbedArrowHead,
                                            looseEndWorld = downWorld,
                                            detachedEdgeId = pressedEdge.edgeId
                                        )
                                        dragPreview = detachedEnd
                                        trackTouchDrag { position ->
                                            dragPreview = movedLooseEnd(detachedEnd, position)
                                        }
                                        val snapTarget = (dragPreview as? CanvasDragPreview.DraggingEdgeEnd)?.snapTarget
                                        dragPreview = null
                                        if (snapTarget != null) {
                                            viewModel.reconnectEdge(pressedEdge.edgeId, grabbedArrowHead, snapTarget.nodeId, snapTarget.side)
                                        }
                                    }
                                    else -> panAndPinchBoardThenGlide()
                                }
                            }
                        }
                    }
                }
                .pointerInput(noteId) {
                    if (!isDesktopPlatform) return@pointerInput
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

                    fun hitTester() = CanvasHitTester(canvas, viewport, density, edgeLabelSizes)

                    fun groupTitleScreenRectOf(group: CanvasNodeEntity): Rect = hitTester().groupTitleScreenRectOf(group)

                    fun textNodeAt(screenPoint: Offset, margin: Float = 0f): CanvasNodeEntity? =
                        hitTester().textNodeAt(screenPoint, margin)

                    fun groupAt(screenPoint: Offset, margin: Float = 0f): CanvasNodeEntity? =
                        hitTester().groupAt(screenPoint, margin)

                    fun nodeAt(screenPoint: Offset, margin: Float = 0f): CanvasNodeEntity? =
                        hitTester().nodeAt(screenPoint, margin)

                    fun handleAt(screenPoint: Offset): CanvasHandle? = hitTester().handleAt(
                        screenPoint,
                        candidateNodeIds = listOfNotNull(hoveredNodeId, selection.singleSelectedNodeId),
                        hitRadius = HANDLE_HIT_RADIUS.toPx()
                    )

                    fun resizeZoneAt(screenPoint: Offset): Pair<CanvasNodeEntity, CanvasResizeEdges>? =
                        hitTester().resizeZoneAt(screenPoint, RESIZE_GRAB_DISTANCE.toPx())

                    fun edgeAt(screenPoint: Offset): CanvasEdgeEntity? =
                        hitTester().edgeAt(screenPoint, EDGE_HIT_DISTANCE.toPx())

                    fun snapTargetNear(screenPoint: Offset, anchoredNodeId: String): CanvasHandle? =
                        hitTester().snapTargetNear(screenPoint, anchoredNodeId, EDGE_SNAP_RADIUS.toPx())

                    fun movedLooseEnd(dragging: CanvasDragPreview.DraggingEdgeEnd, screenPoint: Offset) = dragging.copy(
                        looseEndWorld = viewport.screenToWorld(screenPoint, density),
                        snapTarget = snapTargetNear(screenPoint, dragging.anchoredNodeId)
                    )

                    suspend fun AwaitPointerEventScope.trackMouseDrag(onMove: (Offset) -> Unit) = trackDragUntilRelease(
                        isStillHeld = { event -> event.changes.first().pressed },
                        scrollBoardNear = ::scrollBoardNear,
                        onMove = onMove
                    )

                    suspend fun AwaitPointerEventScope.drawShapeWithMouse(pressPosition: Offset, groupToGrowId: String?) {
                        val pressWorld = viewport.screenToWorld(pressPosition, density)
                        trackMouseDrag { position ->
                            if (dragPreview != null || (position - pressPosition).getDistance() > viewConfiguration.touchSlop) {
                                dragPreview = CanvasDragPreview.DrawingShape(pressWorld, viewport.screenToWorld(position, density))
                            }
                        }
                        val drawnShape = dragPreview as? CanvasDragPreview.DrawingShape
                        dragPreview = null
                        if (drawnShape != null) {
                            createAndEditNode(shapeToDraw.rectDrawnBetween(drawnShape.startWorld, drawnShape.currentWorld), shapeToDraw, groupToGrowId)
                        } else {
                            createBoxAt(pressWorld, groupToGrowId = groupToGrowId, shape = shapeToDraw)
                        }
                    }

                    suspend fun AwaitPointerEventScope.panBoardWithMouse(pressPosition: Offset): Boolean {
                        var previousPosition = pressPosition
                        var movedPastClickDistance = false
                        trackDragUntilRelease(isStillHeld = { it.changes.first().pressed }) { position ->
                            if ((position - pressPosition).getDistance() > viewConfiguration.touchSlop) movedPastClickDistance = true
                            viewport = viewport.pannedBy(position - previousPosition)
                            previousPosition = position
                        }
                        return movedPastClickDistance
                    }

                    awaitEachGesture {
                        val pressEvent = awaitPressWhileTrackingHoverAndWheel(
                            onHover = { screenPoint ->
                                if (activeTool.drawsOnBoard) {
                                    hoveredNodeId = null
                                    pointerIcon = PointerIcon.Crosshair
                                    eraserScreenPosition = if (activeTool == CanvasTool.ERASER) screenPoint else null
                                } else if (activeTool == CanvasTool.TEXT) {
                                    hoveredNodeId = null
                                    pointerIcon = PointerIcon.Text
                                } else if (activeTool == CanvasTool.LASSO) {
                                    hoveredNodeId = null
                                    val isHoveringSelectedItems = screenPoint != null && isOverSelectedItems(screenPoint)
                                    pointerIcon = if (isHoveringSelectedItems) PointerIcon.Hand else PointerIcon.Crosshair
                                } else {
                                    hoveredNodeId = screenPoint?.let { nodeAt(it, margin = HANDLE_HIT_RADIUS.toPx())?.nodeId }
                                    val resizeEdges = screenPoint
                                        ?.takeIf { handleAt(it) == null }
                                        ?.let { resizeZoneAt(it)?.second }
                                    val emptySpacePointerIcon = if (activeTool == CanvasTool.SHAPES) PointerIcon.Default else PointerIcon.Hand
                                    pointerIcon = resizeEdges?.let { canvasResizePointerIcon(it) } ?: emptySpacePointerIcon
                                }
                            },
                            onWheel = { event ->
                                val wheelChange = event.changes.first()
                                val wheelPixels = wheelChange.scrollDelta * WHEEL_PAN_PIXELS_PER_NOTCH * density
                                val boxUnderPointer = textNodeAt(wheelChange.position)
                                val boxScrollState = boxUnderPointer
                                    ?.let { nodeScrollStates[it.nodeId] }
                                    ?.takeIf { it.maxValue > 0 }
                                when {
                                    event.keyboardModifiers.isCtrlPressed -> {
                                        animateZoom(WHEEL_ZOOM_STEP.pow(-wheelChange.scrollDelta.y), wheelChange.position)
                                        true
                                    }
                                    boxUnderPointer != null && boxUnderPointer.nodeId == editingNodeId -> false
                                    boxScrollState != null && wheelPixels.y != 0f -> {
                                        boxScrollState.dispatchRawDelta(wheelPixels.y)
                                        viewport = viewport.pannedBy(Offset(-wheelPixels.x, 0f))
                                        true
                                    }
                                    else -> {
                                        viewport = viewport.pannedBy(-wheelPixels)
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
                                viewport = viewport.pannedBy(Offset(-scrollDirection * WHEEL_PAN_PIXELS_PER_NOTCH * density, 0f))
                            }
                            return@awaitEachGesture
                        }

                        if (pressEvent.buttons.isTertiaryPressed) {
                            var previousPosition = pressPosition
                            pressChange.consume()
                            trackDragUntilRelease(isStillHeld = { it.buttons.isTertiaryPressed }) { position ->
                                viewport = viewport.pannedBy(position - previousPosition)
                                previousPosition = position
                            }
                            return@awaitEachGesture
                        }

                        if (activeTool.drawsOrErases && !pressEvent.buttons.isSecondaryPressed) {
                            pressChange.consume()
                            canvasFocusRequester.requestFocus()
                            val strokeTool = activeTool.strokeTool
                            if (strokeTool != null) {
                                startLiveStroke(pressPosition, pressChange.penPressure, strokeTool)
                                trackOnePointerUntilLift(pressChange.id) { position, pressure -> addLiveStrokePoint(position, pressure) }
                                finishLiveStroke()
                            } else {
                                viewModel.beginUndoStep()
                                var previousPosition = pressPosition
                                eraseStrokesAlong(pressPosition, pressPosition)
                                trackOnePointerUntilLift(pressChange.id) { position, _ ->
                                    eraseStrokesAlong(previousPosition, position)
                                    previousPosition = position
                                }
                            }
                            return@awaitEachGesture
                        }

                        if (activeTool == CanvasTool.LINE && !pressEvent.buttons.isSecondaryPressed) {
                            pressChange.consume()
                            canvasFocusRequester.requestFocus()
                            startLiveLine(pressPosition)
                            trackOnePointerUntilLift(pressChange.id) { position, _ -> moveLiveLineEnd(position) }
                            finishLiveLine(viewConfiguration.touchSlop)
                            return@awaitEachGesture
                        }

                        if (activeTool == CanvasTool.LASSO && !pressEvent.buttons.isSecondaryPressed) {
                            pressChange.consume()
                            canvasFocusRequester.requestFocus()
                            if (isOverSelectedItems(pressPosition)) {
                                dragSelectedItems(pressPosition)
                            } else {
                                startLassoLoop(pressPosition)
                                trackOnePointerUntilLift(pressChange.id, scrollBoardNear = ::scrollBoardNear) { position, _ -> addLassoLoopPoint(position) }
                                finishLassoLoop()
                            }
                            return@awaitEachGesture
                        }

                        if (activeTool == CanvasTool.TEXT && !pressEvent.buttons.isSecondaryPressed) {
                            pressChange.consume()
                            trackDragUntilRelease(isStillHeld = { it.changes.first().pressed }) {}
                            startTextAt(pressPosition)
                            return@awaitEachGesture
                        }

                        val editingArea = hitTester().editingAreaOf(editingNodeId, RESIZE_GRAB_DISTANCE.toPx())
                            ?: hitTester().labelAreaOfEdge(editingEdgeId)
                        if (editingArea != null && editingArea.contains(pressPosition)) {
                            return@awaitEachGesture
                        }

                        if (pressEvent.buttons.isSecondaryPressed) {
                            val clickedTextNode = textNodeAt(pressPosition)
                            val clickedEdge = if (clickedTextNode == null) edgeAt(pressPosition) else null
                            val clickedGroup = if (clickedTextNode == null && clickedEdge == null) groupAt(pressPosition) else null
                            val clickedNodeId = (clickedTextNode ?: clickedGroup)?.nodeId
                            val clickedInsideSelectionBox = isOverSelectionBox(pressPosition)
                            val clickedTarget = when {
                                clickedNodeId != null && clickedNodeId in selection.selectedNodeIds -> selection
                                clickedNodeId == null && clickedInsideSelectionBox -> selection
                                clickedNodeId != null -> CanvasSelection.Items(setOf(clickedNodeId))
                                clickedEdge != null -> CanvasSelection.Edge(clickedEdge.edgeId)
                                else -> {
                                    showPasteOptionIfClipboardHasImage(pressPosition)
                                    return@awaitEachGesture
                                }
                            }
                            pressChange.consume()
                            editingNodeId = null
                            selection = clickedTarget
                            contextMenuRequest = CanvasContextMenuRequest(clickedTarget, pressPosition)
                            return@awaitEachGesture
                        }

                        pressChange.consume()
                        editingNodeId = null
                        canvasFocusRequester.requestFocus()
                        val pressWorld = viewport.screenToWorld(pressPosition, density)
                        val isShiftPressed = pressEvent.keyboardModifiers.isShiftPressed

                        val handle = handleAt(pressPosition)
                        if (handle != null) {
                            val newEdgeEnd = CanvasDragPreview.DraggingEdgeEnd(
                                anchoredNodeId = handle.nodeId,
                                anchoredSide = handle.side,
                                isDraggingArrowHead = true,
                                looseEndWorld = pressWorld
                            )
                            dragPreview = newEdgeEnd
                            trackMouseDrag { position ->
                                dragPreview = movedLooseEnd(newEdgeEnd, position)
                            }
                            val snapTarget = (dragPreview as? CanvasDragPreview.DraggingEdgeEnd)?.snapTarget
                            dragPreview = null
                            if (snapTarget != null) {
                                viewModel.createEdge(handle.nodeId, handle.side, snapTarget.nodeId, snapTarget.side)
                            }
                            return@awaitEachGesture
                        }

                        val resizeZone = if (isShiftPressed) null else resizeZoneAt(pressPosition)
                        if (resizeZone != null) {
                            val (nodeToResize, grabbedEdges) = resizeZone
                            selection = CanvasSelection.Items(setOf(nodeToResize.nodeId))
                            viewModel.beginUndoStep()
                            val startBounds = nodeToResize.worldRect
                            trackMouseDrag { position ->
                                val pointerTravel = viewport.screenToWorld(position, density) - pressWorld
                                val newBounds = startBounds.resizedFor(nodeToResize, grabbedEdges, pointerTravel)
                                viewModel.setNodeBounds(nodeToResize.nodeId, newBounds)
                            }
                            return@awaitEachGesture
                        }

                        val pressedTextNode = textNodeAt(pressPosition)
                        val pressedEdge = if (pressedTextNode == null) edgeAt(pressPosition) else null
                        val groupUnderPress = if (pressedTextNode == null && pressedEdge == null) groupAt(pressPosition) else null
                        val isDrawingShapeInsideGroup = activeTool == CanvasTool.SHAPES && groupUnderPress != null &&
                            !groupTitleScreenRectOf(groupUnderPress).contains(pressPosition)
                        val pressedGroup = groupUnderPress.takeUnless { isDrawingShapeInsideGroup }
                        val pressedNode = pressedTextNode ?: pressedGroup
                        val pressedSelectionBox = isOverSelectionBox(pressPosition)

                        if (pressedNode != null && isShiftPressed) {
                            selection = selection.withNodeToggled(pressedNode.nodeId)
                            trackDragUntilRelease(isStillHeld = { it.changes.first().pressed }) {}
                            return@awaitEachGesture
                        }

                        if (pressedNode != null) {
                            if (pressedNode.nodeId !in selection.selectedNodeIds && !pressedSelectionBox) {
                                selection = CanvasSelection.Items(setOf(pressedNode.nodeId))
                            }
                            val hasMoved = dragSelectedItems(pressPosition)
                            if (!hasMoved) {
                                selection = CanvasSelection.Items(setOf(pressedNode.nodeId))
                                val pressedGroupTitle = pressedNode.isGroup && groupTitleScreenRectOf(pressedNode).contains(pressPosition)
                                val clickTargetKey = when {
                                    !pressedNode.isGroup -> "box:${pressedNode.nodeId}"
                                    pressedGroupTitle -> "group-title:${pressedNode.nodeId}"
                                    else -> "group-body:${pressedNode.nodeId}"
                                }
                                if (registerClick(clickTargetKey, pressChange.uptimeMillis, pressPosition)) {
                                    if (pressedNode.isGroup && !pressedGroupTitle) {
                                        createBoxAt(pressWorld, groupToGrowId = pressedNode.nodeId)
                                    } else if (!pressedNode.isImage) {
                                        editingNodeId = pressedNode.nodeId
                                    }
                                }
                            }
                            return@awaitEachGesture
                        }

                        if (pressedSelectionBox && !isShiftPressed) {
                            dragSelectedItems(pressPosition)
                            return@awaitEachGesture
                        }

                        if (pressedEdge != null) {
                            val wasAlreadySelected = selection == CanvasSelection.Edge(pressedEdge.edgeId)
                            selection = CanvasSelection.Edge(pressedEdge.edgeId)
                            val pressedCurve = screenCurveFor(pressedEdge, canvas.nodes.associateBy { it.nodeId }, viewport, density)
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
                                detachedEnd?.let { dragging -> dragPreview = movedLooseEnd(dragging, position) }
                            }
                            val snapTarget = (dragPreview as? CanvasDragPreview.DraggingEdgeEnd)?.snapTarget
                            dragPreview = null
                            if (snapTarget != null) {
                                viewModel.reconnectEdge(pressedEdge.edgeId, grabbedArrowHead, snapTarget.nodeId, snapTarget.side)
                            } else if (detachedEnd == null && wasAlreadySelected) {
                                editingEdgeId = pressedEdge.edgeId
                            }
                            return@awaitEachGesture
                        }

                        if (!isShiftPressed) selection = CanvasSelection.None

                        if (activeTool == CanvasTool.SHAPES) {
                            drawShapeWithMouse(pressPosition, groupToGrowId = groupUnderPress?.nodeId)
                            return@awaitEachGesture
                        }

                        val movedPastClickDistance = panBoardWithMouse(pressPosition)
                        if (!movedPastClickDistance && registerClick("empty", pressChange.uptimeMillis, pressPosition)) {
                            createBoxAt(pressWorld, groupToGrowId = null)
                        }
                    }
                }
        ) {
            Canvas(Modifier.fillMaxSize()) {
                if (isDotGridVisible) drawDotGrid(viewport, pixelDensity, dotColor)
            }

            canvas.nodes.filter { it.isGroup }.sortedByDescending { it.width * it.height }.forEach { group ->
                key(group.nodeId) {
                    CanvasGroupCard(
                        group = group,
                        viewport = viewport,
                        isSelected = group.nodeId in selection.selectedNodeIds,
                        isEditingTitle = editingNodeId == group.nodeId,
                        cursorColor = accentColor,
                        onTitleChange = { title -> viewModel.updateNodeText(group.nodeId, title) }
                    )
                }
            }

            Canvas(Modifier.fillMaxSize()) {
                val nodesById = canvas.nodes.associateBy { it.nodeId }
                val draggingEdgeEnd = dragPreview as? CanvasDragPreview.DraggingEdgeEnd
                val arrowSize = ARROW_SIZE.toPx() * viewport.zoom.coerceAtMost(1f)
                canvas.edges.forEach { edge ->
                    if (edge.edgeId == draggingEdgeEnd?.detachedEdgeId) return@forEach
                    val curve = screenCurveFor(edge, nodesById, viewport, pixelDensity) ?: return@forEach
                    val isSelected = selection == CanvasSelection.Edge(edge.edgeId)
                    drawCanvasEdge(
                        curve = curve,
                        color = CanvasInkColor.named(edge.color)?.color ?: if (isSelected) accentColor else edgeColor,
                        strokeWidth = (if (isSelected) SELECTED_EDGE_STROKE_WIDTH else EDGE_STROKE_WIDTH).toPx(),
                        arrowSize = arrowSize,
                        linePattern = edge.linePattern
                    )
                }
                draggingEdgeEnd?.let { preview ->
                    val anchoredNode = nodesById[preview.anchoredNodeId] ?: return@let
                    val anchoredPoint = anchoredNode.anchorOn(preview.anchoredSide)
                    val snapTarget = preview.snapTarget
                    val snappedNode = snapTarget?.let { nodesById[it.nodeId] }
                    val loosePoint = if (snapTarget != null && snappedNode != null) snappedNode.anchorOn(snapTarget.side) else preview.looseEndWorld
                    val looseSide = if (snappedNode != null) snapTarget.side else null
                    val controlDistance = edgeControlDistance(anchoredPoint, loosePoint, EDGE_MIN_CONTROL_UNITS, EDGE_MAX_CONTROL_UNITS)
                    val worldCurve = if (preview.isDraggingArrowHead) {
                        edgeCurve(anchoredPoint, preview.anchoredSide, loosePoint, looseSide, controlDistance)
                    } else {
                        edgeCurve(loosePoint, looseSide, anchoredPoint, preview.anchoredSide, controlDistance)
                    }
                    drawCanvasEdge(worldCurve.toScreen(viewport, pixelDensity), CanvasSelectionColor, SELECTED_EDGE_STROKE_WIDTH.toPx(), arrowSize)
                }
            }

            val nodesById = canvas.nodes.associateBy { it.nodeId }
            val detachedEdgeId = (dragPreview as? CanvasDragPreview.DraggingEdgeEnd)?.detachedEdgeId
            canvas.edges.forEach { edge ->
                val isEditingLabel = edge.edgeId == editingEdgeId
                val label = edge.label.orEmpty()
                if (label.isBlank() && !isEditingLabel) return@forEach
                if (edge.edgeId == detachedEdgeId) return@forEach
                val worldCurve = worldCurveFor(edge, nodesById) ?: return@forEach
                key(edge.edgeId) {
                    CanvasEdgeLabel(
                        text = label,
                        worldCenter = worldCurve.pointAt(0.5f),
                        viewport = viewport,
                        isSelected = selection == CanvasSelection.Edge(edge.edgeId),
                        isEditing = isEditingLabel,
                        cursorColor = accentColor,
                        onTextChange = { text -> viewModel.updateEdgeLabel(edge.edgeId, text) },
                        onDone = {
                            editingEdgeId = null
                            canvasFocusRequester.requestFocus()
                        },
                        onSizeMeasured = { worldSize -> edgeLabelSizes[edge.edgeId] = worldSize }
                    )
                }
            }

            canvas.nodes.filter { !it.isGroup }.forEach { node ->
                key(node.nodeId) {
                    if (node.isFreeText) {
                        CanvasFreeTextCard(
                            node = node,
                            viewport = viewport,
                            isSelected = node.nodeId in selection.selectedNodeIds,
                            isEditing = editingNodeId == node.nodeId,
                            cursorColor = accentColor,
                            onTextChange = { text -> viewModel.updateNodeText(node.nodeId, text) },
                            onSizeMeasured = { width, height -> viewModel.setFreeTextSize(node.nodeId, width, height) }
                        )
                    } else if (node.isImage) {
                        CanvasImageCard(
                            node = node,
                            viewport = viewport,
                            isSelected = node.nodeId in selection.selectedNodeIds
                        )
                    } else {
                        CanvasNodeCard(
                            node = node,
                            viewport = viewport,
                            isSelected = node.nodeId in selection.selectedNodeIds,
                            isEditing = editingNodeId == node.nodeId,
                            scrollState = nodeScrollStates.getOrPut(node.nodeId) { ScrollState(initial = 0) },
                            cursorColor = accentColor,
                            onTextChange = { text -> viewModel.updateNodeText(node.nodeId, text) },
                            onTextHeightMeasured = { textHeight -> viewModel.growNodeToFitText(node.nodeId, textHeight) }
                        )
                    }
                }
            }

            Canvas(Modifier.fillMaxSize()) {
                strokeCache.forgetStrokesNotIn(canvas.strokes)
                val pixelsPerUnit = viewport.pixelsPerUnit(pixelDensity)
                val visibleBoardArea = Rect(
                    topLeft = viewport.screenToWorld(Offset.Zero, pixelDensity),
                    bottomRight = viewport.screenToWorld(Offset(size.width, size.height), pixelDensity)
                )
                val (highlighterStrokes, penStrokes) = canvas.strokes
                    .filter { stroke -> strokeCache.boundsOnBoard(stroke).overlaps(visibleBoardArea) }
                    .partition { it.tool == CanvasStrokeTool.HIGHLIGHTER }

                val highlighterAlpha = if (isDarkTheme) HIGHLIGHTER_ALPHA_IN_DARK_THEME else HIGHLIGHTER_ALPHA_IN_LIGHT_THEME

                fun highlighterColorFor(colorName: String?, opacity: Float) =
                    highlightBackgroundFor(colorName, isDarkTheme).copy(alpha = highlighterAlpha * opacity)

                fun DrawScope.drawLiveStrokeIfUsing(tool: CanvasStrokeTool, color: Color) {
                    if (liveStrokeTool != tool || liveStrokePoints.isEmpty()) return
                    val style = styleFor(tool)
                    val outline = canvasStrokeOutline(liveStrokePoints, style.width, style.usesPressure, isComplete = false)
                    drawPath(outline.toSmoothPath(), color)
                }

                withTransform({
                    translate(viewport.panOffset.x, viewport.panOffset.y)
                    scale(pixelsPerUnit, pixelsPerUnit, pivot = Offset.Zero)
                }) {
                    highlighterStrokes.forEach { stroke ->
                        translate(stroke.x, stroke.y) { drawPath(strokeCache.pathFor(stroke), highlighterColorFor(stroke.color, stroke.opacity)) }
                    }
                    drawLiveStrokeIfUsing(CanvasStrokeTool.HIGHLIGHTER, highlighterColorFor(highlighterStyle.colorName, highlighterStyle.opacity))
                    penStrokes.forEach { stroke ->
                        val inkColor = penInkColorFor(stroke.color, stroke.opacity)
                        if (stroke.tool == CanvasStrokeTool.LINE) {
                            strokeCache.lineEndsOf(stroke)?.let { (lineStart, lineEnd) ->
                                drawCanvasLine(lineStart, lineEnd, stroke.width, inkColor, stroke.linePattern, stroke.hasArrowHead)
                            }
                        } else {
                            translate(stroke.x, stroke.y) { drawPath(strokeCache.pathFor(stroke), inkColor) }
                        }
                    }
                    liveLine?.let { (lineStart, lineEnd) ->
                        drawCanvasLine(
                            start = lineStart,
                            end = lineEnd,
                            width = lineStrokeStyle.width,
                            color = penInkColorFor(lineStrokeStyle.colorName, lineStrokeStyle.opacity),
                            pattern = lineStyle.pattern,
                            hasArrowHead = lineStyle.hasArrowHead
                        )
                    }
                    drawLiveStrokeIfUsing(CanvasStrokeTool.PEN, penInkColorFor(penStyle.colorName, penStyle.opacity))
                }
                eraserScreenPosition?.let { center ->
                    drawCircle(color = handleBorderColor, radius = eraserRadiusInPixels(), center = center, style = Stroke(width = 1.dp.toPx()))
                }
            }

            Canvas(Modifier.fillMaxSize()) {
                (dragPreview as? CanvasDragPreview.DrawingShape)?.let { preview ->
                    val screenRect = viewport.worldRectToScreen(shapeToDraw.rectDrawnBetween(preview.startWorld, preview.currentWorld), pixelDensity)
                    drawRect(
                        color = accentColor,
                        topLeft = screenRect.topLeft,
                        size = screenRect.size,
                        style = Stroke(width = EDGE_STROKE_WIDTH.toPx())
                    )
                }
                if (lassoLoopPoints.size >= 2) {
                    val loopPath = Path()
                    lassoLoopPoints.forEachIndexed { index, worldPoint ->
                        val screenPoint = viewport.worldToScreen(worldPoint, pixelDensity)
                        if (index == 0) loopPath.moveTo(screenPoint.x, screenPoint.y) else loopPath.lineTo(screenPoint.x, screenPoint.y)
                    }
                    drawPath(loopPath, CanvasSelectionColor, style = dashedSelectionLine())
                }
                visibleSelectionBoxOnScreen()?.let { selectionBox -> drawSelectionBox(selectionBox) }
                val draggingEdgeEnd = dragPreview as? CanvasDragPreview.DraggingEdgeEnd
                val handleRadius = (if (isDesktopPlatform) HANDLE_RADIUS else TOUCH_HANDLE_RADIUS).toPx()
                val handleNodeIds = listOfNotNull(hoveredNodeId, selection.singleSelectedNodeId.takeUnless { isSelectingMultiple })
                val nodesShowingHandles = if (draggingEdgeEnd != null) {
                    canvas.nodes.filter { it.nodeId != draggingEdgeEnd.anchoredNodeId }
                } else {
                    canvas.nodes.filter { it.nodeId in handleNodeIds && it.nodeId != editingNodeId }
                }
                nodesShowingHandles.forEach { node ->
                    CanvasSide.entries.forEach { side ->
                        val center = viewport.worldToScreen(node.anchorOn(side), pixelDensity)
                        drawCircle(color = handleFillColor, radius = handleRadius, center = center)
                        drawCircle(color = handleBorderColor, radius = handleRadius, center = center, style = Stroke(width = 1.dp.toPx()))
                    }
                }
                draggingEdgeEnd?.snapTarget?.let { snapTarget ->
                    val snappedNode = canvas.nodes.firstOrNull { it.nodeId == snapTarget.nodeId } ?: return@let
                    val center = viewport.worldToScreen(snappedNode.anchorOn(snapTarget.side), pixelDensity)
                    drawCircle(color = CanvasSelectionColor, radius = handleRadius * SNAPPED_HANDLE_SCALE, center = center)
                }
            }
        }

        val selectedNode = selection.singleSelectedNodeId?.let { nodeId -> canvas.nodes.firstOrNull { it.nodeId == nodeId } }
        val isTypingInFreeText = selectedNode != null && selectedNode.isFreeText && editingNodeId == selectedNode.nodeId
        if (selectedNode != null && dragPreview == null && !isSelectingMultiple && !isTypingInFreeText) {
            val pillAnchorWorldRect = if (selectedNode.isGroup) selectedNode.groupTitleWorldRect else selectedNode.worldRect
            val pillAnchorRect = viewport.worldRectToScreen(pillAnchorWorldRect, pixelDensity)
            CanvasSelectionPill(
                boxTopCenterOnScreen = Offset(pillAnchorRect.center.x, pillAnchorRect.top),
                currentColorName = selectedNode.color,
                onDelete = { deleteItems(CanvasSelection.Items(setOf(selectedNode.nodeId))) },
                onColorSelected = { colorName -> viewModel.setNodeColor(selectedNode.nodeId, colorName) },
                showsColorOption = !selectedNode.isFreeText && !selectedNode.isImage
            )
        }

        val selectedEdge = (selection as? CanvasSelection.Edge)?.let { edgeSelection -> canvas.edges.firstOrNull { it.edgeId == edgeSelection.edgeId } }
        val selectedEdgeCurve = selectedEdge?.let { edge -> worldCurveFor(edge, canvas.nodes.associateBy { it.nodeId }) }
        if (selectedEdge != null && selectedEdgeCurve != null && dragPreview == null && !isSelectingMultiple) {
            val showsLabel = !selectedEdge.label.isNullOrBlank() || editingEdgeId == selectedEdge.edgeId
            val labelSize = edgeLabelSizes[selectedEdge.edgeId]?.takeIf { showsLabel }
            val pillAnchorWorld = if (labelSize != null) {
                edgeLabelWorldRect(selectedEdgeCurve, labelSize).topCenter
            } else {
                selectedEdgeCurve.pointAt(0.5f)
            }
            CanvasEdgeSelectionPill(
                anchorOnScreen = viewport.worldToScreen(pillAnchorWorld, pixelDensity),
                currentColorName = selectedEdge.color,
                currentLinePattern = selectedEdge.linePattern,
                onDelete = { deleteItems(CanvasSelection.Edge(selectedEdge.edgeId)) },
                onColorSelected = { colorName -> viewModel.setEdgeColor(selectedEdge.edgeId, colorName) },
                onLinePatternSelected = { linePattern -> viewModel.setEdgeLinePattern(selectedEdge.edgeId, linePattern) }
            )
        }

        contextMenuRequest?.let { request ->
            CanvasContextMenu(
                anchorOnScreen = request.anchorOnScreen,
                options = if (request.target == CanvasSelection.None) {
                    val pasteWorldCenter = viewport.screenToWorld(request.anchorOnScreen, pixelDensity)
                    listOf(CanvasMenuOption(Res.string.canvas_paste_image, Res.drawable.image) { viewModel.pasteImageFromClipboard(pasteWorldCenter) })
                } else {
                    contextMenuOptionsFor(request.target)
                },
                onDismiss = { contextMenuRequest = null }
            )
        }

        if (isAddingImage) CanvasAddingImageOverlay()

        pastePillAnchor?.let { anchor ->
            CanvasPastePill(
                anchorOnScreen = anchor,
                onPaste = {
                    pastePillAnchor = null
                    viewModel.pasteImageFromClipboard(viewport.screenToWorld(anchor, pixelDensity))
                }
            )
        }

        CompositionLocalProvider(LocalHoldsPaperGrainStill provides true) {
            val areControlsVisible = !isEmbedded || isActive
            val drawsUnderSystemBars = !isEmbedded || isFullScreen
            val isSelectionBarVisible = !isDesktopPlatform && isSelectingMultiple && selection != CanvasSelection.None

            fun undoCanvasStep() {
                editingNodeId = null
                viewModel.undo()
            }

            fun redoCanvasStep() {
                editingNodeId = null
                viewModel.redo()
            }

            fun toggleDotGrid() {
                isDotGridVisible = !isDotGridVisible
                viewModel.saveDotGridVisible(noteId, isDotGridVisible)
            }

            val areShownControlsVisible = areControlsVisible && !areControlsHidden
            val drawingFadeModifier = Modifier.graphicsLayer { alpha = drawingControlsAlpha.value }

            AnimatedVisibility(
                visible = areShownControlsVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .then(
                        when {
                            isDesktopPlatform -> Modifier.padding(top = 20.dp, end = 22.dp)
                            drawsUnderSystemBars -> Modifier.statusBarsPadding().padding(top = 10.dp, end = 16.dp)
                            else -> Modifier.padding(top = 10.dp, end = 16.dp)
                        }
                    )
                    .then(drawingFadeModifier)
            ) {
                if (isDesktopPlatform) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CanvasOptionsButton(
                            hazeState = hazeState,
                            showStickyNoteOption = !isStickyNote,
                            showFavoriteOption = !isEmbedded,
                            showMoveToTrashOption = !isEmbedded,
                            isFavorite = isFavorite,
                            loadCurrentTitle = { viewModel.currentTitle() },
                            onRename = { newTitle -> viewModel.renameCanvas(newTitle) },
                            onToggleFavorite = { viewModel.toggleFavorite() },
                            onOpenAsStickyNote = { StickyNoteWindowBus.open(noteId) },
                            onMoveToTrash = { viewModel.moveCanvasToTrash(onMoved = onNavigateBack) }
                        )
                        if (onToggleFullScreen != null) {
                            CanvasFullScreenButton(hazeState = hazeState, isFullScreen = isFullScreen, onToggle = onToggleFullScreen)
                        }
                        CanvasZoomButtons(
                            hazeState = hazeState,
                            onZoomIn = { zoomAroundBoardCenter(ZOOM_BUTTON_STEP) },
                            onShowBusiestArea = { showBusiestArea() },
                            onZoomOut = { zoomAroundBoardCenter(1f / ZOOM_BUTTON_STEP) }
                        )
                        CanvasUndoRedoButtons(
                            hazeState = hazeState,
                            onUndo = { undoCanvasStep() },
                            onRedo = { redoCanvasStep() }
                        )
                        CanvasDotGridButton(
                            hazeState = hazeState,
                            isDotGridVisible = isDotGridVisible,
                            onToggle = { toggleDotGrid() }
                        )
                    }
                } else {
                    CanvasMobileTopBar(
                        hazeState = hazeState,
                        isFullScreen = isFullScreen,
                        onToggleFullScreen = onToggleFullScreen,
                        zoomPercent = { (viewport.zoom * 100).roundToInt() },
                        onZoomIn = { zoomAroundBoardCenter(ZOOM_BUTTON_STEP) },
                        onZoomOut = { zoomAroundBoardCenter(1f / ZOOM_BUTTON_STEP) },
                        onShowBusiestArea = { showBusiestArea() },
                        isDotGridVisible = isDotGridVisible,
                        onToggleDotGrid = { toggleDotGrid() },
                        onHideControls = { areControlsHidden = true },
                        showFavoriteOption = !isEmbedded,
                        showMoveToTrashOption = !isEmbedded,
                        isFavorite = isFavorite,
                        loadCurrentTitle = { viewModel.currentTitle() },
                        onRename = { newTitle -> viewModel.renameCanvas(newTitle) },
                        onToggleFavorite = { viewModel.toggleFavorite() },
                        onMoveToTrash = { viewModel.moveCanvasToTrash(onMoved = onNavigateBack) }
                    )
                }
            }

            val isDesktopBackButtonVisible = isDesktopPlatform && !isEmbedded && !isStickyNote && showBackButton
            if (isDesktopBackButtonVisible) {
                val onShowSidebar = LocalDesktopSidebarToggle.current
                Row(
                    modifier = Modifier.align(Alignment.TopStart).padding(top = 20.dp, start = 22.dp),
                    horizontalArrangement = Arrangement.spacedBy(DesktopSidebarToggleGap)
                ) {
                    if (onShowSidebar != null) {
                        DesktopSidebarToggleButton(onClick = onShowSidebar, hazeState = hazeState)
                    }
                    CanvasBackButton(hazeState = hazeState, onClick = onNavigateBack)
                }
            }

            val hasControlAboveToolPanel = isEmbedded || isDesktopBackButtonVisible
            val toolPanelTop = if (hasControlAboveToolPanel) 76.dp else 20.dp
            val boardHeight = with(LocalDensity.current) { boardSize.height.toDp() }
            val toolPanelMaxHeight = (boardHeight - toolPanelTop - TOOL_PANEL_BOTTOM_CLEARANCE).coerceAtLeast(TOOL_PANEL_MIN_HEIGHT)
            val toolPanelModifier = if (isDesktopPlatform) {
                Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 22.dp, top = toolPanelTop)
                    .heightIn(max = toolPanelMaxHeight)
            } else {
                Modifier
                    .align(Alignment.BottomCenter)
                    .then(if (drawsUnderSystemBars) Modifier.systemBarsPadding() else Modifier)
                    .padding(start = 16.dp, top = MOBILE_TOOL_PANEL_TOP_CLEARANCE, end = 16.dp, bottom = MOBILE_TOOL_PANEL_BOTTOM_CLEARANCE)
                    .then(drawingFadeModifier)
            }
            val areMobileToolPanelsAllowed = areShownControlsVisible && !isSelectionBarVisible && editingNodeId == null

            fun isToolPanelShown(tool: CanvasTool): Boolean =
                activeTool == tool && (isDesktopPlatform || (isToolPanelOpen && areMobileToolPanelsAllowed))

            if (isEmbedded && !areControlsHidden) {
                val canvasTitle by viewModel.title.collectAsState()
                CanvasTitlePill(
                    title = canvasTitle,
                    hazeState = hazeState,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .then(
                            if (isDesktopPlatform) Modifier.padding(start = 22.dp, top = 20.dp, end = 82.dp)
                            else Modifier.then(if (drawsUnderSystemBars) Modifier.statusBarsPadding() else Modifier).padding(start = 16.dp, top = 10.dp, end = MOBILE_TITLE_PILL_END_SPACE)
                        )
                        .then(drawingFadeModifier)
                )
            }

            if (!isDesktopPlatform && !isEmbedded && !areControlsHidden) {
                CanvasBackButton(
                    hazeState = hazeState,
                    onClick = onNavigateBack,
                    modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(top = 10.dp, start = 16.dp).then(drawingFadeModifier)
                )
            }

            val selectedFreeText = selection.singleSelectedNodeId?.let { nodeId ->
                canvas.nodes.firstOrNull { it.nodeId == nodeId && it.isFreeText }
            }
            val hasCardToOpen = activeTool.hasToolSettings() || selectedFreeText != null
            LaunchedEffect(hasCardToOpen) {
                if (!hasCardToOpen) isToolPanelOpen = false
            }
            val isMobileOverlayOpen = !isDesktopPlatform && areMobileToolPanelsAllowed && (isToolListOpen || (isToolPanelOpen && hasCardToOpen))
            val toolCardScrimAlpha = mobileMenuScrimAlpha()
            AnimatedVisibility(
                visible = isMobileOverlayOpen,
                enter = fadeIn(tween(MobileMenuScrimFadeMillis)),
                exit = fadeOut(tween(MobileMenuScrimFadeMillis)),
                modifier = Modifier.matchParentSize()
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = toolCardScrimAlpha))
                        .clickable(interactionSource = null, indication = null) { closeToolCards() }
                )
            }

            AnimatedVisibility(
                visible = isToolPanelShown(CanvasTool.PEN),
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = toolPanelModifier
            ) {
                CanvasStrokeStylePanel(
                    tool = CanvasStrokeTool.PEN,
                    style = penStyle,
                    hazeState = hazeState,
                    onStyleChange = { newStyle -> penStyle = newStyle },
                    onInteractionFinished = { canvasFocusRequester.requestFocus() }
                )
            }
            AnimatedVisibility(
                visible = isToolPanelShown(CanvasTool.HIGHLIGHTER),
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = toolPanelModifier
            ) {
                CanvasStrokeStylePanel(
                    tool = CanvasStrokeTool.HIGHLIGHTER,
                    style = highlighterStyle,
                    hazeState = hazeState,
                    onStyleChange = { newStyle -> highlighterStyle = newStyle },
                    onInteractionFinished = { canvasFocusRequester.requestFocus() }
                )
            }
            AnimatedVisibility(
                visible = isToolPanelShown(CanvasTool.TEXT) || (selectedFreeText != null && (isDesktopPlatform || (isToolPanelOpen && areMobileToolPanelsAllowed))),
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = toolPanelModifier
            ) {
                CanvasTextStylePanel(
                    style = selectedFreeText?.textStyle ?: textToolStyle,
                    hazeState = hazeState,
                    onStyleChange = { newStyle ->
                        textToolStyle = newStyle
                        selectedFreeText?.let { viewModel.setFreeTextStyle(it.nodeId, newStyle) }
                    }
                )
            }
            AnimatedVisibility(
                visible = isToolPanelShown(CanvasTool.LINE),
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = toolPanelModifier
            ) {
                CanvasLinePanel(
                    selectedStyle = lineStyle,
                    strokeStyle = lineStrokeStyle,
                    hazeState = hazeState,
                    onStyleChange = { newStyle -> lineStyle = newStyle },
                    onStrokeStyleChange = { newStyle -> lineStrokeStyle = newStyle }
                )
            }
            AnimatedVisibility(
                visible = isToolPanelShown(CanvasTool.SHAPES),
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = toolPanelModifier
            ) {
                CanvasShapePanel(
                    hazeState = hazeState,
                    selectedShape = if (isDesktopPlatform) shapeToDraw else null,
                    onShapeSelected = { shape ->
                        if (isDesktopPlatform) shapeToDraw = shape else placeShapeAtBoardCenter(shape)
                    }
                )
            }
            AnimatedVisibility(
                visible = isToolPanelShown(CanvasTool.ERASER),
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = toolPanelModifier
            ) {
                CanvasEraserSizePanel(
                    radius = eraserRadius,
                    hazeState = hazeState,
                    onRadiusChange = { newRadius -> eraserRadius = newRadius },
                    onInteractionFinished = { canvasFocusRequester.requestFocus() }
                )
            }

            if (!isDesktopPlatform) {
                if (areControlsVisible && areControlsHidden) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .then(if (drawsUnderSystemBars) Modifier.navigationBarsPadding() else Modifier)
                            .padding(end = 16.dp, bottom = 16.dp)
                            .then(drawingFadeModifier)
                    ) {
                        CanvasShowControlsButton(hazeState = hazeState, onClick = { areControlsHidden = false })
                    }
                }

                CanvasSelectionActionBar(
                    isVisible = isSelectionBarVisible,
                    selectedCount = if (selection is CanvasSelection.Edge) 1 else selection.selectedItemCount,
                    options = contextMenuOptionsFor(selection).map { option ->
                        option.copy(onClick = {
                            option.onClick()
                            isSelectingMultiple = selection.showsSelectionBox
                        })
                    },
                    onClose = { leaveEditingAndSelection() },
                    hazeState = hazeState,
                    modifier = Modifier.align(Alignment.BottomCenter).then(if (drawsUnderSystemBars) Modifier.navigationBarsPadding() else Modifier)
                )
            }

            fun chooseTool(tool: CanvasTool) {
                activeTool = if (activeTool == tool || tool == CanvasTool.IMAGE) null else tool
                isToolPanelOpen = !isDesktopPlatform && activeTool == CanvasTool.SHAPES
                editingNodeId = null
                selection = CanvasSelection.None
                isSelectingMultiple = false
                hoveredNodeId = null
                eraserScreenPosition = null
                pointerIcon = when {
                    activeTool.drawsOnBoard || activeTool == CanvasTool.LASSO -> PointerIcon.Crosshair
                    activeTool == CanvasTool.TEXT -> PointerIcon.Text
                    else -> PointerIcon.Default
                }
                canvasFocusRequester.requestFocus()
                if (tool == CanvasTool.IMAGE) {
                    pickImages()
                }
            }

            val navigationBarSidesPx = if (drawsUnderSystemBars) {
                WindowInsets.navigationBars.getLeft(LocalDensity.current, LocalLayoutDirection.current) +
                    WindowInsets.navigationBars.getRight(LocalDensity.current, LocalLayoutDirection.current)
            } else {
                0
            }
            val toolListStart = with(LocalDensity.current) {
                ((boardSize.width - navigationBarSidesPx - maxOf(toolPillWidthPx, toolListWidthPx)) / 2).coerceAtLeast(0).toDp()
            }
            AnimatedVisibility(
                visible = !isDesktopPlatform && isToolListOpen && areMobileToolPanelsAllowed,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .then(if (drawsUnderSystemBars) Modifier.systemBarsPadding() else Modifier)
                    .padding(start = toolListStart, top = MOBILE_TOOL_PANEL_TOP_CLEARANCE, end = 16.dp, bottom = MOBILE_TOOL_PANEL_BOTTOM_CLEARANCE)
                    .then(drawingFadeModifier)
            ) {
                CanvasMobileToolList(
                    hazeState = hazeState,
                    activeTool = activeTool,
                    modifier = Modifier.onSizeChanged { toolListWidthPx = it.width },
                    onMovePicked = {
                        isToolListOpen = false
                        dropActiveTool()
                    },
                    onToolPicked = { tool ->
                        isToolListOpen = false
                        chooseTool(tool)
                    }
                )
            }

            if (isDesktopPlatform || (!isSelectionBarVisible && editingNodeId == null)) {
                AnimatedVisibility(
                    visible = areShownControlsVisible,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(if (isDesktopPlatform) Alignment.BottomStart else Alignment.BottomCenter)
                        .then(
                            when {
                                isDesktopPlatform -> Modifier.padding(start = 22.dp, end = 22.dp, bottom = 20.dp)
                                drawsUnderSystemBars -> Modifier.navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                                else -> Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                            }
                        )
                        .then(drawingFadeModifier)
                ) {
                    if (isDesktopPlatform) {
                        CanvasToolbar(
                            hazeState = hazeState,
                            activeTool = activeTool,
                            onMoveClick = {
                                dropActiveTool()
                                canvasFocusRequester.requestFocus()
                            },
                            onToolClick = { tool -> chooseTool(tool) }
                        )
                    } else {
                        CanvasMobileToolPill(
                            hazeState = hazeState,
                            activeTool = activeTool,
                            isToolListOpen = isToolListOpen,
                            isToolPanelOpen = isToolPanelOpen,
                            showsToolSettings = hasCardToOpen,
                            onToolButtonClick = {
                                isToolListOpen = !isToolListOpen
                                isToolPanelOpen = false
                            },
                            onToolSettingsClick = {
                                isToolListOpen = false
                                isToolPanelOpen = !isToolPanelOpen
                            },
                            onUndo = { undoCanvasStep() },
                            onRedo = { redoCanvasStep() },
                            modifier = Modifier.onSizeChanged { toolPillWidthPx = it.width }
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun CanvasGroupCard(
    group: CanvasNodeEntity,
    viewport: CanvasViewport,
    isSelected: Boolean,
    isEditingTitle: Boolean,
    cursorColor: Color,
    onTitleChange: (String) -> Unit
) {
    val baseDensity = LocalDensity.current
    val screenTopLeft = viewport.worldToScreen(group.groupTitleWorldRect.topLeft, baseDensity.density)
    val zoomedDensity = Density(baseDensity.density * viewport.zoom, baseDensity.fontScale)
    val groupShape = RoundedCornerShape(GROUP_CORNER_RADIUS)
    val selectionBorderWidth = (2f / viewport.zoom).dp
    val groupBorderWidth = (1f / viewport.zoom).dp
    val groupBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = GROUP_BORDER_ALPHA)
    val fillColor = if (group.color == null) {
        MaterialTheme.colorScheme.background
    } else {
        canvasNodeBackgroundFor(group.color).copy(alpha = COLORED_GROUP_FILL_ALPHA)
    }
    val titleStyle = MaterialTheme.typography.bodyLarge.copy(
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = GROUP_TITLE_ALPHA),
        fontWeight = FontWeight.Medium
    )

    Box(
        Modifier
            .offset { IntOffset(screenTopLeft.x.roundToInt(), screenTopLeft.y.roundToInt()) }
            .wrapContentSize(align = Alignment.TopStart, unbounded = true)
    ) {
        CompositionLocalProvider(LocalDensity provides zoomedDensity) {
            Column {
                Box(
                    modifier = Modifier
                        .size(group.width.dp, CANVAS_GROUP_TITLE_HEIGHT.dp)
                        .padding(start = 4.dp, bottom = 4.dp),
                    contentAlignment = Alignment.BottomStart
                ) {
                    val shownTitle = shownCanvasGroupTitle(group.text)
                    if (isEditingTitle) {
                        CanvasNodeTextField(
                            text = shownTitle,
                            textStyle = titleStyle,
                            cursorColor = cursorColor,
                            onTextChange = onTitleChange,
                            singleLine = true
                        )
                    } else {
                        Text(text = shownTitle, style = titleStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Box(
                    Modifier
                        .size(group.width.dp, group.height.dp)
                        .background(fillColor, groupShape)
                        .then(
                            if (isSelected) Modifier.border(selectionBorderWidth, CanvasSelectionColor, groupShape)
                            else Modifier.border(groupBorderWidth, groupBorderColor, groupShape)
                        )
                )
            }
        }
    }
}

@Composable
internal fun CanvasNodeCard(
    node: CanvasNodeEntity,
    viewport: CanvasViewport,
    isSelected: Boolean,
    isEditing: Boolean,
    scrollState: ScrollState,
    cursorColor: Color,
    onTextChange: (String) -> Unit,
    onTextHeightMeasured: (Float) -> Unit
) {
    val baseDensity = LocalDensity.current
    val screenTopLeft = viewport.worldToScreen(Offset(node.x, node.y), baseDensity.density)
    val zoomedDensity = Density(baseDensity.density * viewport.zoom, baseDensity.fontScale)
    val shape = node.shape
    val cardShape = remember(shape) {
        if (shape.isPlainCard) RoundedCornerShape(CARD_CORNER_RADIUS) else CanvasNodeOutlineShape(shape, CARD_CORNER_RADIUS)
    }
    val selectionBorderWidth = (2f / viewport.zoom).dp
    val shapeLineWidth = (1f / viewport.zoom).dp
    val shapeLineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = SHAPE_LINE_ALPHA)
    val backgroundColor = canvasNodeBackgroundFor(node.color)
    val textStyle = MaterialTheme.typography.bodyLarge.copy(
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = if (shape.hasRectangularTextArea) TextAlign.Start else TextAlign.Center
    )
    val textPadding = shape.textPadding(node.width, node.height)
    val textAreaHeight = node.height - textPadding.top - textPadding.bottom
    var textHiddenWhenEditingStarted by remember(isEditing) { mutableStateOf<Int?>(null) }

    Box(
        Modifier
            .offset { IntOffset(screenTopLeft.x.roundToInt(), screenTopLeft.y.roundToInt()) }
            .wrapContentSize(align = Alignment.TopStart, unbounded = true)
    ) {
        CompositionLocalProvider(LocalDensity provides zoomedDensity) {
            Box(
                modifier = Modifier
                    .width(node.width.dp)
                    .then(if (isEditing) Modifier.heightIn(min = node.height.dp) else Modifier.height(node.height.dp))
                    .then(if (isSelected) Modifier.border(selectionBorderWidth, CanvasSelectionColor, cardShape) else Modifier)
                    .clip(cardShape)
                    .background(backgroundColor)
                    .then(
                        if (shape.isPlainCard) Modifier
                        else Modifier.drawBehind { drawShapeLines(shape, shapeLineColor, shapeLineWidth.toPx()) }
                    )
                    .padding(
                        start = textPadding.start.dp,
                        top = textPadding.top.dp,
                        end = textPadding.end.dp,
                        bottom = textPadding.bottom.dp
                    ),
                contentAlignment = if (shape.hasRectangularTextArea) Alignment.TopStart else Alignment.Center
            ) {
                if (isEditing) {
                    CanvasNodeTextField(
                        text = node.text,
                        textStyle = textStyle,
                        cursorColor = cursorColor,
                        onTextChange = onTextChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .layout { measurable, constraints ->
                                val fullTextHeight = measurable.maxIntrinsicHeight(constraints.maxWidth)
                                val hiddenTextHeight = textHiddenWhenEditingStarted
                                    ?: (fullTextHeight - textAreaHeight.dp.roundToPx()).coerceAtLeast(0)
                                        .also { textHiddenWhenEditingStarted = it }
                                val shownTextHeight = (fullTextHeight - hiddenTextHeight)
                                    .coerceIn(constraints.minHeight, constraints.maxHeight)
                                val placeable = measurable.measure(
                                    constraints.copy(minHeight = shownTextHeight, maxHeight = shownTextHeight)
                                )
                                onTextHeightMeasured(shownTextHeight.toDp().value)
                                layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                            }
                    )
                } else {
                    Text(text = node.text, style = textStyle, modifier = Modifier.verticalScroll(scrollState))
                }
            }
        }
    }
}

@Composable
internal fun CanvasEdgeLabel(
    text: String,
    worldCenter: Offset,
    viewport: CanvasViewport,
    isSelected: Boolean,
    isEditing: Boolean,
    cursorColor: Color,
    onTextChange: (String) -> Unit,
    onDone: () -> Unit,
    onSizeMeasured: (Size) -> Unit
) {
    val baseDensity = LocalDensity.current
    val screenCenter = viewport.worldToScreen(worldCenter, baseDensity.density)
    val pixelsPerUnit = viewport.pixelsPerUnit(baseDensity.density)
    val zoomedDensity = Density(pixelsPerUnit, baseDensity.fontScale)
    val textStyle = MaterialTheme.typography.bodyMedium.copy(
        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = EDGE_LABEL_TEXT_ALPHA),
        textAlign = TextAlign.Center
    )

    Box(
        Modifier.layout { measurable, _ ->
            val placeable = measurable.measure(Constraints())
            layout(placeable.width, placeable.height) {
                placeable.place(
                    x = (screenCenter.x - placeable.width / 2f).roundToInt(),
                    y = (screenCenter.y - placeable.height / 2f).roundToInt()
                )
            }
        }
    ) {
        CompositionLocalProvider(LocalDensity provides zoomedDensity) {
            val labelModifier = Modifier
                .onSizeChanged { measured -> onSizeMeasured(Size(measured.width / pixelsPerUnit, measured.height / pixelsPerUnit)) }
                .widthIn(min = if (isEditing) EDGE_LABEL_MIN_EDITING_WIDTH else 0.dp, max = CANVAS_EDGE_LABEL_MAX_WIDTH.dp)
                .background(MaterialTheme.colorScheme.background, RoundedCornerShape(EDGE_LABEL_CORNER_RADIUS))
                .padding(horizontal = EDGE_LABEL_HORIZONTAL_PADDING, vertical = EDGE_LABEL_VERTICAL_PADDING)
            if (isEditing) {
                CanvasNodeTextField(
                    text = text,
                    textStyle = textStyle,
                    cursorColor = cursorColor,
                    onTextChange = onTextChange,
                    singleLine = true,
                    onDone = onDone,
                    modifier = labelModifier
                )
            } else {
                Text(text = text, style = textStyle, modifier = labelModifier)
            }
        }
    }
}

@Composable
internal fun CanvasFreeTextCard(
    node: CanvasNodeEntity,
    viewport: CanvasViewport,
    isSelected: Boolean,
    isEditing: Boolean,
    cursorColor: Color,
    onTextChange: (String) -> Unit,
    onSizeMeasured: (width: Float, height: Float) -> Unit
) {
    val baseDensity = LocalDensity.current
    val screenTopLeft = viewport.worldToScreen(Offset(node.x, node.y), baseDensity.density)
    val zoomedDensity = Density(baseDensity.density * viewport.zoom, baseDensity.fontScale)
    val selectionBorderWidth = (1f / viewport.zoom).dp
    val style = node.textStyle
    val textStyle = MaterialTheme.typography.bodyLarge.copy(
        color = CanvasInkColor.named(style.textColor)?.color ?: MaterialTheme.colorScheme.onSurface,
        fontFamily = CanvasTextFont.named(style.fontFamily).fontFamily(),
        fontWeight = FontWeight(style.fontWeight),
        fontSize = style.fontSize.sp,
        lineHeight = (style.fontSize * CANVAS_FREE_TEXT_LINE_HEIGHT_RATIO).sp,
        textAlign = CanvasTextAlignment.named(style.textAlign).textAlign
    )
    val backgroundColor = style.backgroundColor?.let { canvasNodeBackgroundFor(it) }

    Box(
        Modifier
            .offset { IntOffset(screenTopLeft.x.roundToInt(), screenTopLeft.y.roundToInt()) }
            .wrapContentSize(align = Alignment.TopStart, unbounded = true)
    ) {
        CompositionLocalProvider(LocalDensity provides zoomedDensity) {
            Box(
                modifier = Modifier
                    .onSizeChanged { size ->
                        val measuredWidth = size.width / zoomedDensity.density
                        val measuredHeight = size.height / zoomedDensity.density
                        val sizeChanged = abs(measuredWidth - node.width) > FREE_TEXT_SIZE_CHANGE_TO_SAVE ||
                            abs(measuredHeight - node.height) > FREE_TEXT_SIZE_CHANGE_TO_SAVE
                        if ((isEditing || isSelected) && sizeChanged) onSizeMeasured(measuredWidth, measuredHeight)
                    }
                    .then(
                        if (isSelected && !isEditing) Modifier.border(selectionBorderWidth, CanvasSelectionColor, RoundedCornerShape(CARD_CORNER_RADIUS))
                        else Modifier
                    )
                    .then(
                        if (backgroundColor != null) Modifier.background(backgroundColor, RoundedCornerShape(CARD_CORNER_RADIUS))
                        else Modifier
                    )
                    .padding(CANVAS_FREE_TEXT_PADDING.dp)
            ) {
                if (isEditing) {
                    CanvasNodeTextField(
                        text = node.text,
                        textStyle = textStyle,
                        cursorColor = cursorColor,
                        onTextChange = onTextChange,
                        modifier = Modifier.widthIn(min = FREE_TEXT_MIN_TEXT_WIDTH).width(IntrinsicSize.Max)
                    )
                } else {
                    Text(text = node.text, style = textStyle, softWrap = false)
                }
            }
        }
    }
}

private fun DrawScope.drawShapeLines(shape: CanvasNodeShape, color: Color, lineWidth: Float) {
    val cornerRadius = CARD_CORNER_RADIUS.toPx()
    drawPath(shape.outlinePath(size, cornerRadius), color, style = Stroke(width = lineWidth * 2f))
    shape.detailLinePath(size, CANVAS_DOUBLE_LINE_GAP.dp.toPx(), cornerRadius)?.let { detailLine ->
        drawPath(detailLine, color, style = Stroke(width = lineWidth))
    }
}

@Composable
private fun CanvasNodeTextField(
    text: String,
    textStyle: TextStyle,
    cursorColor: Color,
    onTextChange: (String) -> Unit,
    singleLine: Boolean = false,
    onDone: (() -> Unit)? = null,
    modifier: Modifier = Modifier.fillMaxSize()
) {
    val focusRequester = remember { FocusRequester() }
    var fieldValue by remember { mutableStateOf(TextFieldValue(text, TextRange(text.length))) }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    BasicTextField(
        value = fieldValue,
        onValueChange = { newValue ->
            fieldValue = newValue
            if (newValue.text != text) onTextChange(newValue.text)
        },
        textStyle = textStyle,
        singleLine = singleLine,
        keyboardOptions = if (onDone == null) KeyboardOptions.Default else KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = if (onDone == null) KeyboardActions.Default else KeyboardActions(onDone = { onDone() }),
        cursorBrush = SolidColor(cursorColor),
        modifier = modifier.focusRequester(focusRequester)
    )
}

private suspend fun AwaitPointerEventScope.awaitPressWhileTrackingHoverAndWheel(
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

private enum class CanvasTouchStart { Tap, Drag, LongPress, Pinch }

private enum class OnePointerGestureEnd { Lifted, SecondFingerDown }

private val CanvasTool?.strokeTool: CanvasStrokeTool?
    get() = when (this) {
        CanvasTool.PEN -> CanvasStrokeTool.PEN
        CanvasTool.HIGHLIGHTER -> CanvasStrokeTool.HIGHLIGHTER
        else -> null
    }

private val CanvasTool?.drawsOrErases: Boolean
    get() = strokeTool != null || this == CanvasTool.ERASER

private val CanvasTool?.drawsOnBoard: Boolean
    get() = drawsOrErases || this == CanvasTool.LINE

private val PointerInputChange.isFromStylus: Boolean
    get() = type == PointerType.Stylus || type == PointerType.Eraser

private val PointerInputChange.penPressure: Float?
    get() = if (type == PointerType.Stylus) pressure else null

private suspend fun AwaitPointerEventScope.trackOnePointerUntilLift(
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

private suspend fun AwaitPointerEventScope.awaitTouchStart(downId: PointerId, downPosition: Offset): CanvasTouchStart {
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        event.changes.forEach { it.consume() }
        if (event.changes.count { it.pressed } >= 2) return CanvasTouchStart.Pinch
        val change = event.changes.firstOrNull { it.id == downId } ?: return CanvasTouchStart.Tap
        if (!change.pressed) return CanvasTouchStart.Tap
        if ((change.position - downPosition).getDistance() > viewConfiguration.touchSlop) return CanvasTouchStart.Drag
    }
}

private class BoardPinchEnd(val releaseVelocity: Velocity, val tapFingerCount: Int?)

private suspend fun AwaitPointerEventScope.trackPinchAndPan(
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

private suspend fun AwaitPointerEventScope.trackDragUntilRelease(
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

    fun followPointer(position: Offset, touchSlop: Float) {
        val start = dragStart ?: position.also { dragStart = it }
        if ((position - start).getDistance() > touchSlop) hasTraveledPastSlop = true
        latestPosition = position
    }

    fun millisSincePreviousTick(): Long {
        val elapsedMillis = previousTick.elapsedNow().inWholeMilliseconds
        previousTick = TimeSource.Monotonic.markNow()
        return elapsedMillis
    }
}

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

internal fun screenCurveFor(
    edge: CanvasEdgeEntity,
    nodesById: Map<String, CanvasNodeEntity>,
    viewport: CanvasViewport,
    density: Float
): CanvasCurve? = worldCurveFor(edge, nodesById)?.toScreen(viewport, density)

internal fun worldCurveFor(edge: CanvasEdgeEntity, nodesById: Map<String, CanvasNodeEntity>): CanvasCurve? {
    val fromNode = nodesById[edge.fromNodeId] ?: return null
    val toNode = nodesById[edge.toNodeId] ?: return null
    val startWorld = fromNode.anchorOn(edge.fromSide)
    val endWorld = toNode.anchorOn(edge.toSide)
    return edgeCurve(
        start = startWorld,
        startSide = edge.fromSide,
        end = endWorld,
        endSide = edge.toSide,
        controlDistance = edgeControlDistance(startWorld, endWorld, EDGE_MIN_CONTROL_UNITS, EDGE_MAX_CONTROL_UNITS)
    )
}

private fun CanvasCurve.toScreen(viewport: CanvasViewport, density: Float): CanvasCurve = CanvasCurve(
    start = viewport.worldToScreen(start, density),
    startControl = viewport.worldToScreen(startControl, density),
    endControl = viewport.worldToScreen(endControl, density),
    end = viewport.worldToScreen(end, density)
)

internal fun DrawScope.dashedSelectionLine(): Stroke = Stroke(
    width = SELECTION_LINE_WIDTH.toPx(),
    cap = StrokeCap.Round,
    pathEffect = PathEffect.dashPathEffect(floatArrayOf(SELECTION_DASH_LENGTH.toPx(), SELECTION_DASH_GAP.toPx()))
)

internal fun DrawScope.drawSelectionBox(screenRect: Rect, alpha: Float = 1f) {
    drawRoundRect(
        color = CanvasSelectionColor,
        topLeft = screenRect.topLeft,
        size = screenRect.size,
        cornerRadius = CornerRadius(SELECTION_BOX_CORNER_RADIUS.toPx()),
        alpha = alpha,
        style = dashedSelectionLine()
    )
}

internal fun DrawScope.drawDotGrid(viewport: CanvasViewport, density: Float, color: Color) {
    var spacing = GRID_SPACING_UNITS * viewport.pixelsPerUnit(density)
    while (spacing < 14f * density) spacing *= 2f
    val dots = mutableListOf<Offset>()
    var x = viewport.panOffset.x.mod(spacing)
    while (x < size.width) {
        var y = viewport.panOffset.y.mod(spacing)
        while (y < size.height) {
            dots.add(Offset(x, y))
            y += spacing
        }
        x += spacing
    }
    drawPoints(dots, PointMode.Points, color, strokeWidth = 2f * density, cap = StrokeCap.Round)
}

internal fun DrawScope.drawCanvasEdge(curve: CanvasCurve, color: Color, strokeWidth: Float, arrowSize: Float, linePattern: String? = null) {
    val directionIntoTarget = (curve.end - curve.endControl).takeIf { it.getDistance() > 0.01f } ?: (curve.end - curve.start)
    val directionLength = directionIntoTarget.getDistance()
    if (directionLength < 0.01f) return

    val linePath = Path().apply {
        moveTo(curve.start.x, curve.start.y)
        cubicTo(curve.startControl.x, curve.startControl.y, curve.endControl.x, curve.endControl.y, curve.end.x, curve.end.y)
    }
    drawPath(linePath, color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, pathEffect = canvasEdgePathEffect(linePattern, strokeWidth)))
    drawOpenArrowHead(
        tip = curve.end,
        directionIntoTip = directionIntoTarget / directionLength,
        wingLength = arrowSize,
        color = color,
        strokeWidth = strokeWidth
    )
}
