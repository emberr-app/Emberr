// The What's New preview of the canvas tools: a small working canvas with sample cards on desktop and phone.
package com.emberr.presentation.whatsnew

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.data.local.room.entity.CanvasEdgeEntity
import com.emberr.data.local.room.entity.CanvasNodeEntity
import com.emberr.data.local.room.entity.CanvasNodeShape
import com.emberr.data.local.room.entity.CanvasSide
import com.emberr.data.local.room.entity.CanvasStrokeTool
import com.emberr.domain.canvas.CanvasStrokePoint
import com.emberr.domain.canvas.defaultStyle
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.canvas.ARROW_SIZE
import com.emberr.presentation.shared.canvas.CanvasBackButton
import com.emberr.presentation.shared.canvas.CanvasDotGridButton
import com.emberr.presentation.shared.canvas.CanvasMobileToolList
import com.emberr.presentation.shared.canvas.CanvasMobileToolPill
import com.emberr.presentation.shared.canvas.CanvasMobileTopBar
import com.emberr.presentation.shared.canvas.CanvasNodeCard
import com.emberr.presentation.shared.canvas.CanvasShapePanel
import com.emberr.presentation.shared.canvas.CanvasShowControlsButton
import com.emberr.presentation.shared.canvas.CanvasStrokeStylePanel
import com.emberr.presentation.shared.canvas.CanvasTool
import com.emberr.presentation.shared.canvas.CanvasToolbar
import com.emberr.presentation.shared.canvas.CanvasUndoRedoButtons
import com.emberr.presentation.shared.canvas.CanvasViewport
import com.emberr.presentation.shared.canvas.CanvasZoomButtons
import com.emberr.presentation.shared.canvas.DOT_ALPHA
import com.emberr.presentation.shared.canvas.EDGE_STROKE_WIDTH
import com.emberr.presentation.shared.canvas.ZoomStepper
import com.emberr.presentation.shared.canvas.canvasStrokeOutline
import com.emberr.presentation.shared.canvas.drawCanvasEdge
import com.emberr.presentation.shared.canvas.drawDotGrid
import com.emberr.presentation.shared.canvas.favoriteIconFor
import com.emberr.presentation.shared.canvas.favoriteLabelFor
import com.emberr.presentation.shared.canvas.hasToolSettings
import com.emberr.presentation.shared.canvas.rectDrawnBetween
import com.emberr.presentation.shared.canvas.screenCurveFor
import com.emberr.presentation.shared.canvas.toSmoothPath
import com.emberr.presentation.shared.components.menus.EmberrMenuIcon
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuDivider
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuOption
import com.emberr.presentation.shared.components.layout.TopHeaderBarButtonSize
import com.emberr.ui.theme.HighlightColor
import com.emberr.ui.theme.LocalAppIsDark
import com.emberr.ui.theme.PaperTextureBox
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.canvas_go_to_boxes
import emberr.shared.generated.resources.canvas_hide_controls
import emberr.shared.generated.resources.canvas_hide_dots
import emberr.shared.generated.resources.canvas_move_to_trash
import emberr.shared.generated.resources.canvas_rename
import emberr.shared.generated.resources.canvas_zoom
import emberr.shared.generated.resources.dot_grid_off
import emberr.shared.generated.resources.eye_closed
import emberr.shared.generated.resources.pen
import emberr.shared.generated.resources.scan_line
import emberr.shared.generated.resources.search
import emberr.shared.generated.resources.trash
import emberr.shared.generated.resources.whatsnew_preview_canvas_tools_cake
import emberr.shared.generated.resources.whatsnew_preview_canvas_tools_invites
import emberr.shared.generated.resources.whatsnew_preview_canvas_tools_party
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.PI
import kotlin.math.sin
import kotlin.time.Duration.Companion.milliseconds

private const val PREVIEW_CANVAS_NOTE_ID = "whatsnew_preview_canvas_tools"
private const val PARTY_CARD_ID = "party"
private const val CAKE_CARD_ID = "cake"
private const val INVITES_CARD_ID = "invites"
private const val FIRST_SHAPE_ID = "first_shape"
private const val SECOND_SHAPE_ID = "second_shape"
private const val TOOL_CARDS_DIM_ALPHA = 0.3f
private const val TOOL_CARDS_DARK_DIM_ALPHA = 0.6f
private const val TOOL_CARDS_DIM_FADE_MILLIS = 150
private const val PRESSED_POINTER_SCALE = 0.88f
private const val CONTROLS_FADE_OUT_MILLIS = 150
private const val CONTROLS_FADE_IN_MILLIS = 250
private val ControlsReturnDelay = 600.milliseconds
private const val UNDERLINE_DRAW_MILLIS = 1000
private const val UNDERLINE_POINT_COUNT = 48
private const val UNDERLINE_LENGTH = 144f
private const val UNDERLINE_WAVE_HEIGHT = 4f
private const val UNDERLINE_WAVE_COUNT = 2.5f
private val UnderlineStart = Offset(128f, 322f)
private const val CANVAS_MENU_APPEAR_MILLIS = 120
private val CanvasMenuGapBelowButton = 6.dp
private val CanvasMenuInnerPadding = 6.dp

private val PhoneFrameWidth = 360.dp
private val PhoneFrameHeight = 480.dp
private val PhoneControlsTopPadding = 10.dp
private val PhoneControlsSidePadding = 16.dp
private val PhoneToolPillBottomPadding = 16.dp
private val PhoneToolPillHeight = 48.dp
private val PhoneToolCardsTopClearance = 66.dp
private val PhoneToolCardsBottomClearance = 76.dp
private val PhoneToolButtonCenterFromPillStart = 31.dp
private val PhoneSettingsButtonCenterFromPillStart = 100.dp
private val PhoneMoveOptionCenterFromListTopStart = Offset(64f, 30f)

private val DesktopControlsTopPadding = 20.dp
private val DesktopControlsSidePadding = 22.dp
private val DesktopToolCardTop = 76.dp
private val DesktopToolbarBottomPadding = 20.dp

private val DesktopPanDistance = Offset(-180f, -60f)
private val DesktopHandStart = Offset(360f, 250f)
private val DesktopShapesButtonCenter = Offset(340f, 438f)
private val DesktopCircleOptionCenter = Offset(178.5f, 136f)
private val DesktopFirstShapeStart = Offset(330f, 290f)
private val DesktopFirstShapeEnd = Offset(500f, 380f)
private val DesktopSecondShapeStart = Offset(570f, 280f)
private val DesktopSecondShapeEnd = Offset(670f, 380f)

private val PhonePanDistance = Offset(-100f, -80f)
private val PhonePanTouchStart = Offset(230f, 330f)

private val PenStyle = CanvasStrokeTool.PEN.defaultStyle

private val UnderlinePoints: List<CanvasStrokePoint> = List(UNDERLINE_POINT_COUNT) { index ->
    val progress = index / (UNDERLINE_POINT_COUNT - 1f)
    CanvasStrokePoint(
        x = UnderlineStart.x + progress * UNDERLINE_LENGTH,
        y = UnderlineStart.y + UNDERLINE_WAVE_HEIGHT * sin(progress * UNDERLINE_WAVE_COUNT * 2 * PI).toFloat()
    )
}

private val PointerGlideSpec = tween<Offset>(650, easing = FastOutSlowInEasing)
private val ShapeDragSpec = tween<Offset>(750, easing = FastOutSlowInEasing)
private const val PAN_MILLIS = 1100

private class CanvasToolsCardPlacement(val id: String, val x: Float, val y: Float, val width: Float, val height: Float, val colorName: String? = null)

private class CanvasToolsDrawnShape(val id: String, val shape: CanvasNodeShape, val worldRect: Rect)

private class PhoneCanvasPreviewTapTargets {
    var frame: LayoutCoordinates? = null
    var topBar: LayoutCoordinates? = null
    var hideControlsRow: LayoutCoordinates? = null
    var showControlsButton: LayoutCoordinates? = null

    fun centerInFrame(target: LayoutCoordinates?): Offset {
        val frameCoordinates = frame?.takeIf { it.isAttached } ?: return Offset.Zero
        val targetCoordinates = target?.takeIf { it.isAttached } ?: return Offset.Zero
        val pixelsPerDp = frameCoordinates.size.width / PhoneFrameWidth.value
        return frameCoordinates.localBoundingBoxOf(targetCoordinates).center / pixelsPerDp
    }
}

private val DesktopCards = listOf(
    CanvasToolsCardPlacement(PARTY_CARD_ID, 620f, 170f, 170f, 60f, HighlightColor.YELLOW.storageName),
    CanvasToolsCardPlacement(CAKE_CARD_ID, 870f, 110f, 150f, 56f),
    CanvasToolsCardPlacement(INVITES_CARD_ID, 870f, 240f, 150f, 56f)
)

private val PhoneCards = listOf(
    CanvasToolsCardPlacement(PARTY_CARD_ID, 124f, 250f, 150f, 56f, HighlightColor.YELLOW.storageName),
    CanvasToolsCardPlacement(CAKE_CARD_ID, 296f, 190f, 140f, 52f),
    CanvasToolsCardPlacement(INVITES_CARD_ID, 296f, 320f, 140f, 52f)
)

@Composable
internal fun CanvasToolsUpdatePreview() {
    val cardTexts = mapOf(
        PARTY_CARD_ID to stringResource(Res.string.whatsnew_preview_canvas_tools_party),
        CAKE_CARD_ID to stringResource(Res.string.whatsnew_preview_canvas_tools_cake),
        INVITES_CARD_ID to stringResource(Res.string.whatsnew_preview_canvas_tools_invites)
    )
    if (isDesktopPlatform) {
        DesktopCanvasToolsPreview(cardTexts)
    } else {
        PhoneCanvasToolsPreview(cardTexts)
    }
}

@Composable
private fun DesktopCanvasToolsPreview(cardTexts: Map<String, String>) {
    var activeTool by remember { mutableStateOf<CanvasTool?>(null) }
    var shapeToDraw by remember { mutableStateOf(CanvasNodeShape.RECTANGLE) }
    var drawnShapes by remember { mutableStateOf(emptyList<CanvasToolsDrawnShape>()) }
    var selectedShapeId by remember { mutableStateOf<String?>(null) }
    var shapeDragStart by remember { mutableStateOf<Offset?>(null) }
    var isPointerHand by remember { mutableStateOf(true) }
    var isPointerPressed by remember { mutableStateOf(false) }
    val pointerPosition = remember { Animatable(DesktopHandStart, Offset.VectorConverter) }
    val panProgress = remember { Animatable(0f) }
    val boardAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        suspend fun clickThen(action: () -> Unit) {
            isPointerPressed = true
            delay(120.milliseconds)
            action()
            isPointerPressed = false
        }

        suspend fun drawShape(id: String, start: Offset, end: Offset) {
            pointerPosition.animateTo(start, PointerGlideSpec)
            delay(150.milliseconds)
            isPointerPressed = true
            shapeDragStart = start
            pointerPosition.animateTo(end, ShapeDragSpec)
            isPointerPressed = false
            shapeDragStart = null
            drawnShapes = drawnShapes + CanvasToolsDrawnShape(
                id = id,
                shape = shapeToDraw,
                worldRect = shapeToDraw.rectDrawnBetween(start - DesktopPanDistance, end - DesktopPanDistance)
            )
            selectedShapeId = id
        }

        while (true) {
            activeTool = null
            shapeToDraw = CanvasNodeShape.RECTANGLE
            drawnShapes = emptyList()
            selectedShapeId = null
            shapeDragStart = null
            isPointerHand = true
            isPointerPressed = false
            panProgress.snapTo(0f)
            pointerPosition.snapTo(DesktopHandStart)
            boardAlpha.animateTo(1f, tween(400))
            delay(600.milliseconds)
            isPointerPressed = true
            delay(150.milliseconds)
            coroutineScope {
                launch { panProgress.animateTo(1f, tween(PAN_MILLIS, easing = FastOutSlowInEasing)) }
                pointerPosition.animateTo(DesktopHandStart + DesktopPanDistance, tween(PAN_MILLIS, easing = FastOutSlowInEasing))
            }
            isPointerPressed = false
            delay(500.milliseconds)
            pointerPosition.animateTo(DesktopShapesButtonCenter, PointerGlideSpec)
            isPointerHand = false
            delay(250.milliseconds)
            clickThen { activeTool = CanvasTool.SHAPES }
            delay(600.milliseconds)
            drawShape(FIRST_SHAPE_ID, DesktopFirstShapeStart, DesktopFirstShapeEnd)
            delay(500.milliseconds)
            pointerPosition.animateTo(DesktopCircleOptionCenter, PointerGlideSpec)
            delay(200.milliseconds)
            clickThen { shapeToDraw = CanvasNodeShape.CIRCLE }
            delay(400.milliseconds)
            drawShape(SECOND_SHAPE_ID, DesktopSecondShapeStart, DesktopSecondShapeEnd)
            delay(1800.milliseconds)
            boardAlpha.animateTo(0f, tween(400))
        }
    }

    val currentPan = DesktopPanDistance * panProgress.value
    val nodes = canvasToolsNodes(DesktopCards, cardTexts) + drawnShapes.map { drawnShape -> drawnShape.toNode() }
    val shapeBeingDrawn = shapeDragStart?.let { start ->
        shapeToDraw.rectDrawnBetween(start - currentPan, pointerPosition.value - currentPan)
    }
    val pointerScale by animateFloatAsState(
        targetValue = if (isPointerPressed) PRESSED_POINTER_SCALE else 1f,
        animationSpec = tween(100),
        label = "canvas_tools_preview_pointer_press"
    )

    UpdatePreviewFrame {
        val hazeState = remember { HazeState() }
        val pixelDensity = LocalDensity.current.density
        val viewport = CanvasViewport(panOffset = currentPan * pixelDensity, zoom = 1f)

        CanvasToolsBoard(
            nodes = nodes,
            viewport = viewport,
            selectedNodeId = selectedShapeId,
            shapeBeingDrawn = shapeBeingDrawn,
            boardAlpha = boardAlpha.value,
            hazeState = hazeState
        )

        CanvasBackButton(
            hazeState = hazeState,
            onClick = {},
            modifier = Modifier.align(Alignment.TopStart).padding(start = DesktopControlsSidePadding, top = DesktopControlsTopPadding)
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.align(Alignment.TopEnd).padding(end = DesktopControlsSidePadding, top = DesktopControlsTopPadding)
        ) {
            CanvasZoomButtons(hazeState = hazeState, onZoomIn = {}, onShowBusiestArea = {}, onZoomOut = {})
            CanvasUndoRedoButtons(hazeState = hazeState, onUndo = {}, onRedo = {})
            CanvasDotGridButton(hazeState = hazeState, isDotGridVisible = true, onToggle = {})
        }
        AnimatedVisibility(
            visible = activeTool == CanvasTool.SHAPES,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopStart).padding(start = DesktopControlsSidePadding, top = DesktopToolCardTop)
        ) {
            CanvasShapePanel(hazeState = hazeState, selectedShape = shapeToDraw, onShapeSelected = {})
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = DesktopControlsSidePadding, end = DesktopControlsSidePadding, bottom = DesktopToolbarBottomPadding)
        ) {
            CanvasToolbar(hazeState = hazeState, activeTool = activeTool, onMoveClick = {}, onToolClick = {})
        }

        val hotspot = updatePreviewPointerHotspot(isPointerHand)
        UpdatePreviewPointer(
            isHand = isPointerHand,
            modifier = Modifier
                .offset(x = (pointerPosition.value.x - hotspot.x).dp, y = (pointerPosition.value.y - hotspot.y).dp)
                .graphicsLayer {
                    alpha = boardAlpha.value
                    scaleX = pointerScale
                    scaleY = pointerScale
                }
        )
    }
}

@Composable
private fun PhoneCanvasToolsPreview(cardTexts: Map<String, String>) {
    var activeTool by remember { mutableStateOf<CanvasTool?>(CanvasTool.PEN) }
    var isToolListOpen by remember { mutableStateOf(false) }
    var isToolPanelOpen by remember { mutableStateOf(false) }
    var toolPillWidth by remember { mutableStateOf(0.dp) }
    var toolListWidth by remember { mutableStateOf(0.dp) }
    var toolListHeight by remember { mutableStateOf(0.dp) }
    var isTouchShown by remember { mutableStateOf(false) }
    val touchPosition = remember { Animatable(PhonePanTouchStart, Offset.VectorConverter) }
    val panProgress = remember { Animatable(0f) }
    val boardAlpha = remember { Animatable(0f) }
    val drawingControlsAlpha = remember { Animatable(1f) }
    var drawnUnderlinePointCount by remember { mutableIntStateOf(0) }
    var areControlsHidden by remember { mutableStateOf(false) }
    var isCanvasMenuShown by remember { mutableStateOf(false) }
    var isHideControlsHighlighted by remember { mutableStateOf(false) }
    val tapTargets = remember { PhoneCanvasPreviewTapTargets() }

    LaunchedEffect(Unit) {
        fun toolPillStart(): Float = ((PhoneFrameWidth - toolPillWidth) / 2).value
        fun toolPillCenterY(): Float = (PhoneFrameHeight - PhoneToolPillBottomPadding - PhoneToolPillHeight / 2).value

        suspend fun tapThen(position: Offset, action: () -> Unit) {
            touchPosition.snapTo(position)
            isTouchShown = true
            delay(160.milliseconds)
            action()
            delay(120.milliseconds)
            isTouchShown = false
        }

        suspend fun drawUnderline() {
            touchPosition.snapTo(Offset(UnderlinePoints.first().x, UnderlinePoints.first().y))
            isTouchShown = true
            delay(160.milliseconds)
            coroutineScope {
                launch { drawingControlsAlpha.animateTo(0f, tween(CONTROLS_FADE_OUT_MILLIS)) }
                UnderlinePoints.forEachIndexed { index, point ->
                    drawnUnderlinePointCount = index + 1
                    touchPosition.snapTo(Offset(point.x, point.y))
                    delay((UNDERLINE_DRAW_MILLIS / UNDERLINE_POINT_COUNT).milliseconds)
                }
            }
            isTouchShown = false
            delay(ControlsReturnDelay)
            drawingControlsAlpha.animateTo(1f, tween(CONTROLS_FADE_IN_MILLIS))
        }

        while (true) {
            activeTool = CanvasTool.PEN
            isToolListOpen = false
            isToolPanelOpen = false
            isTouchShown = false
            areControlsHidden = false
            isCanvasMenuShown = false
            isHideControlsHighlighted = false
            drawnUnderlinePointCount = 0
            drawingControlsAlpha.snapTo(1f)
            panProgress.snapTo(0f)
            boardAlpha.animateTo(1f, tween(400))
            delay(800.milliseconds)
            drawUnderline()
            delay(900.milliseconds)
            val settingsButton = Offset(toolPillStart() + PhoneSettingsButtonCenterFromPillStart.value, toolPillCenterY())
            tapThen(settingsButton) { isToolPanelOpen = true }
            delay(1600.milliseconds)
            tapThen(settingsButton) { isToolPanelOpen = false }
            delay(500.milliseconds)
            tapThen(Offset(toolPillStart() + PhoneToolButtonCenterFromPillStart.value, toolPillCenterY())) { isToolListOpen = true }
            delay(1000.milliseconds)
            val toolListTop = (PhoneFrameHeight - PhoneToolCardsBottomClearance - toolListHeight).value
            tapThen(Offset(phoneToolListStart(toolPillWidth, toolListWidth).value, toolListTop) + PhoneMoveOptionCenterFromListTopStart) {
                activeTool = null
                isToolListOpen = false
            }
            delay(700.milliseconds)
            touchPosition.snapTo(PhonePanTouchStart)
            isTouchShown = true
            delay(200.milliseconds)
            coroutineScope {
                launch { panProgress.animateTo(1f, tween(PAN_MILLIS, easing = FastOutSlowInEasing)) }
                touchPosition.animateTo(PhonePanTouchStart + PhonePanDistance, tween(PAN_MILLIS, easing = FastOutSlowInEasing))
            }
            isTouchShown = false
            delay(900.milliseconds)
            tapThen(tapTargets.centerInFrame(tapTargets.topBar)) { isCanvasMenuShown = true }
            delay(800.milliseconds)
            isHideControlsHighlighted = true
            tapThen(tapTargets.centerInFrame(tapTargets.hideControlsRow)) {
                isCanvasMenuShown = false
                areControlsHidden = true
            }
            isHideControlsHighlighted = false
            delay(1800.milliseconds)
            tapThen(tapTargets.centerInFrame(tapTargets.showControlsButton)) { areControlsHidden = false }
            delay(1400.milliseconds)
            boardAlpha.animateTo(0f, tween(400))
        }
    }

    val currentPan = PhonePanDistance * panProgress.value
    val touchAlpha by animateFloatAsState(
        targetValue = if (isTouchShown) 1f else 0f,
        animationSpec = tween(120),
        label = "canvas_tools_preview_touch"
    )
    val dimAlpha = if (LocalAppIsDark.current) TOOL_CARDS_DARK_DIM_ALPHA else TOOL_CARDS_DIM_ALPHA

    UpdatePreviewFrame {
        val hazeState = remember { HazeState() }
        val density = LocalDensity.current
        val viewport = CanvasViewport(panOffset = currentPan * density.density, zoom = 1f)
        val drawingFadeModifier = Modifier.graphicsLayer { alpha = drawingControlsAlpha.value }

        Spacer(Modifier.matchParentSize().onGloballyPositioned { tapTargets.frame = it })

        CanvasToolsBoard(
            nodes = canvasToolsNodes(PhoneCards, cardTexts),
            viewport = viewport,
            selectedNodeId = null,
            shapeBeingDrawn = null,
            boardAlpha = boardAlpha.value,
            hazeState = hazeState,
            penStrokePoints = UnderlinePoints.take(drawnUnderlinePointCount),
            isPenStrokeComplete = drawnUnderlinePointCount == UnderlinePoints.size
        )

        PhonePreviewTopBar(
            hazeState = hazeState,
            areControlsHidden = areControlsHidden,
            drawingFadeModifier = drawingFadeModifier,
            onTopBarPlaced = { tapTargets.topBar = it }
        )

        CanvasOptionsPreviewMenu(
            isShown = isCanvasMenuShown,
            isHideControlsHighlighted = isHideControlsHighlighted,
            onHideControlsRowPlaced = { tapTargets.hideControlsRow = it },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(
                    top = PhoneControlsTopPadding + TopHeaderBarButtonSize + CanvasMenuGapBelowButton,
                    end = PhoneControlsSidePadding
                )
        )

        AnimatedVisibility(
            visible = isToolListOpen || isToolPanelOpen,
            enter = fadeIn(tween(TOOL_CARDS_DIM_FADE_MILLIS)),
            exit = fadeOut(tween(TOOL_CARDS_DIM_FADE_MILLIS)),
            modifier = Modifier.matchParentSize()
        ) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dimAlpha)))
        }

        AnimatedVisibility(
            visible = isToolPanelOpen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(
                    start = PhoneControlsSidePadding,
                    top = PhoneToolCardsTopClearance,
                    end = PhoneControlsSidePadding,
                    bottom = PhoneToolCardsBottomClearance
                )
        ) {
            CanvasStrokeStylePanel(
                tool = CanvasStrokeTool.PEN,
                style = PenStyle,
                hazeState = hazeState,
                onStyleChange = {},
                onInteractionFinished = {}
            )
        }

        AnimatedVisibility(
            visible = isToolListOpen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(
                    start = phoneToolListStart(toolPillWidth, toolListWidth),
                    top = PhoneToolCardsTopClearance,
                    end = PhoneControlsSidePadding,
                    bottom = PhoneToolCardsBottomClearance
                )
        ) {
            CanvasMobileToolList(
                hazeState = hazeState,
                activeTool = activeTool,
                onMovePicked = {},
                onToolPicked = {},
                modifier = Modifier.onSizeChanged { size ->
                    toolListWidth = with(density) { size.width.toDp() }
                    toolListHeight = with(density) { size.height.toDp() }
                }
            )
        }

        AnimatedVisibility(
            visible = !areControlsHidden,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = PhoneControlsSidePadding, end = PhoneControlsSidePadding, bottom = PhoneToolPillBottomPadding)
                .then(drawingFadeModifier)
        ) {
            CanvasMobileToolPill(
                hazeState = hazeState,
                activeTool = activeTool,
                isToolListOpen = isToolListOpen,
                isToolPanelOpen = isToolPanelOpen,
                showsToolSettings = activeTool.hasToolSettings(),
                onToolButtonClick = {},
                onToolSettingsClick = {},
                onUndo = {},
                onRedo = {},
                modifier = Modifier.onSizeChanged { size -> toolPillWidth = with(density) { size.width.toDp() } }
            )
        }

        if (areControlsHidden) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = PhoneControlsSidePadding, bottom = PhoneToolPillBottomPadding)
                    .then(drawingFadeModifier)
                    .onGloballyPositioned { tapTargets.showControlsButton = it }
            ) {
                CanvasShowControlsButton(hazeState = hazeState, onClick = {})
            }
        }

        UpdatePreviewTouchDot(
            modifier = Modifier
                .offset(
                    x = touchPosition.value.x.dp - UpdatePreviewTouchDotSize / 2,
                    y = touchPosition.value.y.dp - UpdatePreviewTouchDotSize / 2
                )
                .graphicsLayer { alpha = touchAlpha }
        )
    }
}

@Composable
private fun BoxScope.PhonePreviewTopBar(
    hazeState: HazeState,
    areControlsHidden: Boolean,
    drawingFadeModifier: Modifier,
    onTopBarPlaced: (LayoutCoordinates) -> Unit
) {
    AnimatedVisibility(
        visible = !areControlsHidden,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(top = PhoneControlsTopPadding, end = PhoneControlsSidePadding)
            .then(drawingFadeModifier)
            .onGloballyPositioned(onTopBarPlaced)
    ) {
        CanvasMobileTopBar(
            hazeState = hazeState,
            isFullScreen = false,
            onToggleFullScreen = null,
            zoomPercent = { 100 },
            onZoomIn = {},
            onZoomOut = {},
            onShowBusiestArea = {},
            isDotGridVisible = true,
            onToggleDotGrid = {},
            onHideControls = {},
            showFavoriteOption = true,
            showDuplicateOption = true,
            showMoveToTrashOption = true,
            isFavorite = false,
            notificationPin = null,
            loadCurrentTitle = { "" },
            onRename = {},
            onToggleFavorite = {},
            onDuplicate = {},
            moveOptions = null,
            onMoveToTrash = {}
        )
    }
    if (!areControlsHidden) {
        CanvasBackButton(
            hazeState = hazeState,
            onClick = {},
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = PhoneControlsTopPadding, start = PhoneControlsSidePadding)
                .then(drawingFadeModifier)
        )
    }
}

@Composable
private fun CanvasToolsBoard(
    nodes: List<CanvasNodeEntity>,
    viewport: CanvasViewport,
    selectedNodeId: String?,
    shapeBeingDrawn: Rect?,
    boardAlpha: Float,
    hazeState: HazeState,
    penStrokePoints: List<CanvasStrokePoint> = emptyList(),
    isPenStrokeComplete: Boolean = false
) {
    val pixelDensity = LocalDensity.current.density
    val inkColor = MaterialTheme.colorScheme.onSurface
    val dotColor = MaterialTheme.colorScheme.onSurface.copy(alpha = DOT_ALPHA)
    val edgeColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
    val accentColor = MaterialTheme.colorScheme.primary
    val nodesById = nodes.associateBy { node -> node.nodeId }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .hazeSource(state = hazeState)
            .background(MaterialTheme.colorScheme.background)
            .clipToBounds()
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawDotGrid(viewport, pixelDensity, dotColor)
        }
        Box(modifier = Modifier.fillMaxSize().graphicsLayer { alpha = boardAlpha }) {
            Canvas(Modifier.fillMaxSize()) {
                val arrowSize = ARROW_SIZE.toPx() * viewport.zoom.coerceAtMost(1f)
                CanvasToolsEdges.forEach { edge ->
                    val curve = screenCurveFor(edge, nodesById, viewport, pixelDensity) ?: return@forEach
                    drawCanvasEdge(curve = curve, color = edgeColor, strokeWidth = EDGE_STROKE_WIDTH.toPx(), arrowSize = arrowSize)
                }
                if (penStrokePoints.isNotEmpty()) {
                    val outline = canvasStrokeOutline(penStrokePoints, PenStyle.width, PenStyle.usesPressure, isComplete = isPenStrokeComplete)
                    val pixelsPerUnit = pixelDensity * viewport.zoom
                    translate(viewport.panOffset.x, viewport.panOffset.y) {
                        scale(pixelsPerUnit, pixelsPerUnit, pivot = Offset.Zero) {
                            drawPath(outline.toSmoothPath(), inkColor)
                        }
                    }
                }
            }
            nodes.forEach { node ->
                key(node.nodeId) {
                    CanvasNodeCard(
                        node = node,
                        viewport = viewport,
                        isSelected = node.nodeId == selectedNodeId,
                        isEditing = false,
                        scrollState = rememberScrollState(),
                        cursorColor = accentColor,
                        onTextChange = {},
                        onTextHeightMeasured = {}
                    )
                }
            }
            Canvas(Modifier.fillMaxSize()) {
                if (shapeBeingDrawn != null) {
                    val screenRect = viewport.worldRectToScreen(shapeBeingDrawn, pixelDensity)
                    drawRect(
                        color = accentColor,
                        topLeft = screenRect.topLeft,
                        size = screenRect.size,
                        style = Stroke(width = EDGE_STROKE_WIDTH.toPx())
                    )
                }
            }
        }
    }
}

private fun canvasToolsNodes(cards: List<CanvasToolsCardPlacement>, cardTexts: Map<String, String>): List<CanvasNodeEntity> =
    cards.map { card ->
        CanvasNodeEntity(
            nodeId = card.id,
            noteId = PREVIEW_CANVAS_NOTE_ID,
            x = card.x,
            y = card.y,
            width = card.width,
            height = card.height,
            text = cardTexts[card.id].orEmpty(),
            createdAt = 0L,
            updatedAt = 0L,
            color = card.colorName
        )
    }

private fun CanvasToolsDrawnShape.toNode(): CanvasNodeEntity = CanvasNodeEntity(
    nodeId = id,
    noteId = PREVIEW_CANVAS_NOTE_ID,
    x = worldRect.left,
    y = worldRect.top,
    width = worldRect.width,
    height = worldRect.height,
    text = "",
    createdAt = 0L,
    updatedAt = 0L,
    shape = shape
)

private val CanvasToolsEdges: List<CanvasEdgeEntity> = listOf(CAKE_CARD_ID, INVITES_CARD_ID).map { targetId ->
    CanvasEdgeEntity(
        edgeId = "${PARTY_CARD_ID}_to_$targetId",
        noteId = PREVIEW_CANVAS_NOTE_ID,
        fromNodeId = PARTY_CARD_ID,
        fromSide = CanvasSide.RIGHT,
        toNodeId = targetId,
        toSide = CanvasSide.LEFT,
        createdAt = 0L,
        updatedAt = 0L
    )
}

@Composable
private fun CanvasOptionsPreviewMenu(
    isShown: Boolean,
    isHideControlsHighlighted: Boolean,
    onHideControlsRowPlaced: (LayoutCoordinates) -> Unit,
    modifier: Modifier = Modifier
) {
    val appearProgress by animateFloatAsState(
        targetValue = if (isShown) 1f else 0f,
        animationSpec = tween(CANVAS_MENU_APPEAR_MILLIS),
        label = "canvas_options_menu_appear"
    )
    if (appearProgress == 0f) return

    PaperTextureBox(
        modifier = modifier.updatePreviewMobileMenuSurface(appearProgress)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(CanvasMenuInnerPadding)) {
            EmberrMobileMenuOption(
                label = stringResource(Res.string.canvas_zoom),
                icon = { EmberrMenuIcon(Res.drawable.search) },
                trailing = { ZoomStepper(zoomPercent = { 100 }, onZoomIn = {}, onZoomOut = {}) },
                onClick = {}
            )
            EmberrMobileMenuOption(
                label = stringResource(Res.string.canvas_go_to_boxes),
                icon = { EmberrMenuIcon(Res.drawable.scan_line) },
                onClick = {}
            )
            EmberrMobileMenuOption(
                label = stringResource(Res.string.canvas_hide_dots),
                icon = { EmberrMenuIcon(Res.drawable.dot_grid_off) },
                onClick = {}
            )
            EmberrMobileMenuOption(
                label = stringResource(Res.string.canvas_hide_controls),
                icon = { EmberrMenuIcon(Res.drawable.eye_closed) },
                isHighlighted = isHideControlsHighlighted,
                onClick = {},
                modifier = Modifier.onGloballyPositioned(onHideControlsRowPlaced)
            )
            EmberrMobileMenuDivider()
            EmberrMobileMenuOption(
                label = stringResource(Res.string.canvas_rename),
                icon = { EmberrMenuIcon(Res.drawable.pen) },
                onClick = {}
            )
            EmberrMobileMenuOption(
                label = favoriteLabelFor(false),
                icon = { EmberrMenuIcon(favoriteIconFor(false)) },
                onClick = {}
            )
            EmberrMobileMenuDivider()
            EmberrMobileMenuOption(
                label = stringResource(Res.string.canvas_move_to_trash),
                icon = { EmberrMenuIcon(Res.drawable.trash, tint = MaterialTheme.colorScheme.error) },
                labelColor = MaterialTheme.colorScheme.error,
                onClick = {}
            )
        }
    }
}

private fun phoneToolListStart(toolPillWidth: Dp, toolListWidth: Dp): Dp =
    ((PhoneFrameWidth - maxOf(toolPillWidth, toolListWidth)) / 2).coerceAtLeast(0.dp)
