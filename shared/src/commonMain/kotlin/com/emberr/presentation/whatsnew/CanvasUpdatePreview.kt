package com.emberr.presentation.whatsnew

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.emberr.data.local.room.entity.CanvasEdgeEntity
import com.emberr.data.local.room.entity.CanvasNodeEntity
import com.emberr.data.local.room.entity.CanvasSide
import com.emberr.domain.canvas.LINE_PATTERN_DASHED
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.canvas.ARROW_SIZE
import com.emberr.presentation.shared.canvas.CanvasBackButton
import com.emberr.presentation.shared.canvas.CanvasEdgeSelectionPill
import com.emberr.presentation.shared.canvas.CanvasInkColor
import com.emberr.presentation.shared.canvas.CanvasNodeCard
import com.emberr.presentation.shared.canvas.CanvasSelectionColor
import com.emberr.presentation.shared.canvas.CanvasTool
import com.emberr.presentation.shared.canvas.CanvasToolbar
import com.emberr.presentation.shared.canvas.CanvasUndoRedoButtons
import com.emberr.presentation.shared.canvas.CanvasZoomButtons
import com.emberr.presentation.shared.canvas.DOT_ALPHA
import com.emberr.presentation.shared.canvas.EDGE_STROKE_WIDTH
import com.emberr.presentation.shared.canvas.SELECTED_EDGE_STROKE_WIDTH
import com.emberr.presentation.shared.canvas.SELECTION_BOX_CORNER_RADIUS
import com.emberr.presentation.shared.canvas.SELECTION_BOX_PADDING
import com.emberr.presentation.shared.canvas.SELECTION_DASH_GAP
import com.emberr.presentation.shared.canvas.SELECTION_DASH_LENGTH
import com.emberr.presentation.shared.canvas.SELECTION_LINE_WIDTH
import com.emberr.presentation.shared.canvas.canvasViewportCenteredOn
import com.emberr.presentation.shared.canvas.drawCanvasEdge
import com.emberr.presentation.shared.canvas.drawDotGrid
import com.emberr.presentation.shared.canvas.screenCurveFor
import com.emberr.presentation.shared.canvas.worldCurveFor
import com.emberr.ui.theme.HighlightColor
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.whatsnew_preview_canvas_museum
import emberr.shared.generated.resources.whatsnew_preview_canvas_packing
import emberr.shared.generated.resources.whatsnew_preview_canvas_tickets
import emberr.shared.generated.resources.whatsnew_preview_canvas_trip
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.time.Duration.Companion.milliseconds

private const val PREVIEW_CANVAS_NOTE_ID = "whatsnew_preview_canvas"
private const val TRIP_CARD_ID = "trip"
private const val TICKETS_CARD_ID = "tickets"
private const val PACKING_CARD_ID = "packing"
private const val MUSEUM_CARD_ID = "museum"
private const val HIGHLIGHTED_EDGE_ID = "trip_to_packing"
private const val LASSO_POINT_COUNT = 72
private const val LASSO_WOBBLE = 0.035f
private const val LASSO_EXTRA_TURN = 0.12f
private const val PEN_STROKE_POINT_COUNT = 28
private const val PEN_STROKE_WAVES = 3
private const val PEN_STROKE_WIDTH_UNITS = 3f
private val LassoHeadRadius = 3.dp
private val CanvasPreviewDesktopTopStartPadding = PaddingValues(start = 22.dp, top = 20.dp)
private val CanvasPreviewMobileTopStartPadding = PaddingValues(start = 16.dp, top = 10.dp)
private val CanvasPreviewDesktopTopEndPadding = PaddingValues(end = 22.dp, top = 20.dp)
private val CanvasPreviewMobileTopEndPadding = PaddingValues(end = 16.dp, top = 10.dp)
private val CanvasPreviewDesktopToolbarPadding = PaddingValues(start = 22.dp, end = 22.dp, bottom = 20.dp)
private val CanvasPreviewMobileToolbarPadding = PaddingValues(16.dp)

private class CanvasPreviewCardPlacement(val id: String, val x: Float, val y: Float, val width: Float, val height: Float, val colorName: String? = null)

private class CanvasPreviewEdgePlacement(val id: String, val fromId: String, val fromSide: CanvasSide, val toId: String, val toSide: CanvasSide)

private class CanvasPreviewBoardLayout(
    val cards: List<CanvasPreviewCardPlacement>,
    val edges: List<CanvasPreviewEdgePlacement>,
    val penStrokeStart: Offset,
    val penStrokeLength: Float,
    val penStrokeWaveHeight: Float,
    val lassoCenter: Offset,
    val lassoRadiusX: Float,
    val lassoRadiusY: Float,
    val movedCardIds: Set<String>,
    val moveDistance: Offset,
    val boardCenter: Offset,
    val zoom: Float,
    val screenCenterRatio: Offset
)

private val DesktopBoardLayout = CanvasPreviewBoardLayout(
    cards = listOf(
        CanvasPreviewCardPlacement(TRIP_CARD_ID, 40f, 150f, 170f, 64f, HighlightColor.YELLOW.storageName),
        CanvasPreviewCardPlacement(TICKETS_CARD_ID, 300f, 60f, 150f, 56f),
        CanvasPreviewCardPlacement(PACKING_CARD_ID, 300f, 240f, 150f, 56f),
        CanvasPreviewCardPlacement(MUSEUM_CARD_ID, 590f, 150f, 150f, 56f)
    ),
    edges = listOf(
        CanvasPreviewEdgePlacement("trip_to_tickets", TRIP_CARD_ID, CanvasSide.RIGHT, TICKETS_CARD_ID, CanvasSide.LEFT),
        CanvasPreviewEdgePlacement(HIGHLIGHTED_EDGE_ID, TRIP_CARD_ID, CanvasSide.RIGHT, PACKING_CARD_ID, CanvasSide.LEFT),
        CanvasPreviewEdgePlacement("tickets_to_museum", TICKETS_CARD_ID, CanvasSide.RIGHT, MUSEUM_CARD_ID, CanvasSide.LEFT),
        CanvasPreviewEdgePlacement("packing_to_museum", PACKING_CARD_ID, CanvasSide.RIGHT, MUSEUM_CARD_ID, CanvasSide.LEFT)
    ),
    penStrokeStart = Offset(306f, 316f),
    penStrokeLength = 138f,
    penStrokeWaveHeight = 5f,
    lassoCenter = Offset(375f, 192f),
    lassoRadiusX = 140f,
    lassoRadiusY = 166f,
    movedCardIds = setOf(TICKETS_CARD_ID, PACKING_CARD_ID),
    moveDistance = Offset(50f, 0f),
    boardCenter = Offset(390f, 191f),
    zoom = 1f,
    screenCenterRatio = Offset(0.49f, 0.45f)
)

private val MobileBoardLayout = CanvasPreviewBoardLayout(
    cards = listOf(
        CanvasPreviewCardPlacement(TRIP_CARD_ID, 125f, 40f, 170f, 60f, HighlightColor.YELLOW.storageName),
        CanvasPreviewCardPlacement(TICKETS_CARD_ID, 20f, 200f, 150f, 56f),
        CanvasPreviewCardPlacement(PACKING_CARD_ID, 250f, 200f, 150f, 56f),
        CanvasPreviewCardPlacement(MUSEUM_CARD_ID, 135f, 400f, 150f, 56f)
    ),
    edges = listOf(
        CanvasPreviewEdgePlacement("trip_to_tickets", TRIP_CARD_ID, CanvasSide.BOTTOM, TICKETS_CARD_ID, CanvasSide.TOP),
        CanvasPreviewEdgePlacement(HIGHLIGHTED_EDGE_ID, TRIP_CARD_ID, CanvasSide.BOTTOM, PACKING_CARD_ID, CanvasSide.TOP),
        CanvasPreviewEdgePlacement("tickets_to_museum", TICKETS_CARD_ID, CanvasSide.BOTTOM, MUSEUM_CARD_ID, CanvasSide.TOP),
        CanvasPreviewEdgePlacement("packing_to_museum", PACKING_CARD_ID, CanvasSide.BOTTOM, MUSEUM_CARD_ID, CanvasSide.TOP)
    ),
    penStrokeStart = Offset(70f, 300f),
    penStrokeLength = 280f,
    penStrokeWaveHeight = 6f,
    lassoCenter = Offset(210f, 254f),
    lassoRadiusX = 232f,
    lassoRadiusY = 100f,
    movedCardIds = setOf(TICKETS_CARD_ID, PACKING_CARD_ID),
    moveDistance = Offset(0f, 36f),
    boardCenter = Offset(210f, 248f),
    zoom = 0.68f,
    screenCenterRatio = Offset(0.46f, 0.49f)
)

private fun CanvasPreviewBoardLayout.lassoLoopPoints(): List<Offset> {
    val lastStep = (LASSO_POINT_COUNT * (1f + LASSO_EXTRA_TURN)).toInt()
    return (0..lastStep).map { step ->
        val angle = (step.toFloat() / LASSO_POINT_COUNT) * 2f * PI.toFloat() - PI.toFloat() / 2f
        val wobble = 1f + LASSO_WOBBLE * sin(angle * 3f)
        Offset(
            x = lassoCenter.x + lassoRadiusX * wobble * cos(angle),
            y = lassoCenter.y + lassoRadiusY * wobble * sin(angle)
        )
    }
}

private fun CanvasPreviewBoardLayout.penStrokePoints(): List<Offset> = (0..PEN_STROKE_POINT_COUNT).map { step ->
    val progress = step.toFloat() / PEN_STROKE_POINT_COUNT
    Offset(
        x = penStrokeStart.x + penStrokeLength * progress,
        y = penStrokeStart.y + penStrokeWaveHeight * sin(progress * PEN_STROKE_WAVES * 2f * PI.toFloat())
    )
}

private fun smoothPathThrough(points: List<Offset>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points[0].x, points[0].y)
    for (index in 0 until points.lastIndex) {
        val current = points[index]
        val next = points[index + 1]
        path.quadraticTo(current.x, current.y, (current.x + next.x) / 2f, (current.y + next.y) / 2f)
    }
    path.lineTo(points.last().x, points.last().y)
    return path
}

private fun Rect.includingPoints(points: List<Offset>): Rect = Rect(
    left = minOf(left, points.minOf { it.x }),
    top = minOf(top, points.minOf { it.y }),
    right = maxOf(right, points.maxOf { it.x }),
    bottom = maxOf(bottom, points.maxOf { it.y })
)

@Composable
internal fun CanvasUpdatePreview() {
    val layout = if (isDesktopPlatform) DesktopBoardLayout else MobileBoardLayout
    var activeTool by remember { mutableStateOf<CanvasTool?>(null) }
    var isLassoShown by remember { mutableStateOf(false) }
    var isSelectionBoxShown by remember { mutableStateOf(false) }
    var isEdgeSelected by remember { mutableStateOf(false) }
    var edgeColorName by remember { mutableStateOf<String?>(null) }
    var edgeLinePattern by remember { mutableStateOf<String?>(null) }
    val lassoProgress = remember { Animatable(0f) }
    val moveProgress = remember { Animatable(0f) }
    val boardAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        while (true) {
            activeTool = null
            isLassoShown = false
            isSelectionBoxShown = false
            isEdgeSelected = false
            edgeColorName = null
            edgeLinePattern = null
            lassoProgress.snapTo(0f)
            moveProgress.snapTo(0f)
            boardAlpha.animateTo(1f, tween(400))
            delay(700.milliseconds)
            activeTool = CanvasTool.LASSO
            delay(600.milliseconds)
            isLassoShown = true
            lassoProgress.animateTo(1f, tween(1400, easing = LinearEasing))
            delay(150.milliseconds)
            isLassoShown = false
            isSelectionBoxShown = true
            delay(600.milliseconds)
            moveProgress.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
            delay(700.milliseconds)
            isSelectionBoxShown = false
            activeTool = null
            delay(600.milliseconds)
            isEdgeSelected = true
            delay(1000.milliseconds)
            edgeColorName = CanvasInkColor.BLUE.storageName
            delay(900.milliseconds)
            edgeLinePattern = LINE_PATTERN_DASHED
            delay(1600.milliseconds)
            isEdgeSelected = false
            delay(900.milliseconds)
            boardAlpha.animateTo(0f, tween(400))
        }
    }

    val cardTexts = mapOf(
        TRIP_CARD_ID to stringResource(Res.string.whatsnew_preview_canvas_trip),
        TICKETS_CARD_ID to stringResource(Res.string.whatsnew_preview_canvas_tickets),
        PACKING_CARD_ID to stringResource(Res.string.whatsnew_preview_canvas_packing),
        MUSEUM_CARD_ID to stringResource(Res.string.whatsnew_preview_canvas_museum)
    )
    val lassoLoop = remember(layout) { layout.lassoLoopPoints() }
    val penStroke = remember(layout) { layout.penStrokePoints() }
    val currentMove = layout.moveDistance * moveProgress.value
    val nodes = layout.cards.map { card ->
        val shift = if (card.id in layout.movedCardIds) currentMove else Offset.Zero
        CanvasNodeEntity(
            nodeId = card.id,
            noteId = PREVIEW_CANVAS_NOTE_ID,
            x = card.x + shift.x,
            y = card.y + shift.y,
            width = card.width,
            height = card.height,
            text = cardTexts[card.id].orEmpty(),
            createdAt = 0L,
            updatedAt = 0L,
            color = card.colorName
        )
    }
    val edges = layout.edges.map { edge ->
        val isHighlightedEdge = edge.id == HIGHLIGHTED_EDGE_ID
        CanvasEdgeEntity(
            edgeId = edge.id,
            noteId = PREVIEW_CANVAS_NOTE_ID,
            fromNodeId = edge.fromId,
            fromSide = edge.fromSide,
            toNodeId = edge.toId,
            toSide = edge.toSide,
            createdAt = 0L,
            updatedAt = 0L,
            color = if (isHighlightedEdge) edgeColorName else null,
            linePattern = if (isHighlightedEdge) edgeLinePattern else null
        )
    }
    val movedPenStroke = penStroke.map { point -> point + currentMove }
    val selectionBoxAlpha by animateFloatAsState(
        targetValue = if (isSelectionBoxShown) 1f else 0f,
        animationSpec = tween(250),
        label = "canvas_preview_selection_box"
    )

    UpdatePreviewFrame {
        val hazeState = remember { HazeState() }
        val pixelDensity = LocalDensity.current.density
        val dotColor = MaterialTheme.colorScheme.onSurface.copy(alpha = DOT_ALPHA)
        val edgeColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
        val accentColor = MaterialTheme.colorScheme.primary
        val inkColor = MaterialTheme.colorScheme.onSurface

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val boardWidth = constraints.maxWidth.toFloat()
            val boardHeight = constraints.maxHeight.toFloat()
            val viewport = remember(layout, boardWidth, boardHeight, pixelDensity) {
                canvasViewportCenteredOn(
                    worldCenter = layout.boardCenter,
                    zoom = layout.zoom,
                    screenCenter = Offset(boardWidth * layout.screenCenterRatio.x, boardHeight * layout.screenCenterRatio.y),
                    density = pixelDensity
                )
            }
            val nodesById = nodes.associateBy { it.nodeId }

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
                Box(modifier = Modifier.fillMaxSize().graphicsLayer { alpha = boardAlpha.value }) {
                    Canvas(Modifier.fillMaxSize()) {
                        val arrowSize = ARROW_SIZE.toPx() * viewport.zoom.coerceAtMost(1f)
                        edges.forEach { edge ->
                            val curve = screenCurveFor(edge, nodesById, viewport, pixelDensity) ?: return@forEach
                            val isSelected = isEdgeSelected && edge.edgeId == HIGHLIGHTED_EDGE_ID
                            drawCanvasEdge(
                                curve = curve,
                                color = CanvasInkColor.named(edge.color)?.color ?: if (isSelected) accentColor else edgeColor,
                                strokeWidth = (if (isSelected) SELECTED_EDGE_STROKE_WIDTH else EDGE_STROKE_WIDTH).toPx(),
                                arrowSize = arrowSize,
                                linePattern = edge.linePattern
                            )
                        }
                    }
                    nodes.forEach { node ->
                        key(node.nodeId) {
                            CanvasNodeCard(
                                node = node,
                                viewport = viewport,
                                isSelected = false,
                                isEditing = false,
                                scrollState = rememberScrollState(),
                                cursorColor = accentColor,
                                onTextChange = {},
                                onTextHeightMeasured = {}
                            )
                        }
                    }
                    Canvas(Modifier.fillMaxSize()) {
                        val penPath = smoothPathThrough(movedPenStroke.map { point -> viewport.worldToScreen(point, pixelDensity) })
                        drawPath(
                            penPath,
                            inkColor,
                            style = Stroke(
                                width = PEN_STROKE_WIDTH_UNITS * viewport.pixelsPerUnit(pixelDensity),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                        val dashedSelectionLineStyle = Stroke(
                            width = SELECTION_LINE_WIDTH.toPx(),
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(SELECTION_DASH_LENGTH.toPx(), SELECTION_DASH_GAP.toPx()))
                        )
                        if (isLassoShown) {
                            val shownPointCount = (lassoLoop.size * lassoProgress.value).toInt().coerceIn(0, lassoLoop.size)
                            val shownLoop = lassoLoop.take(shownPointCount).map { point -> viewport.worldToScreen(point, pixelDensity) }
                            if (shownLoop.size >= 2) {
                                drawPath(smoothPathThrough(shownLoop), CanvasSelectionColor, style = dashedSelectionLineStyle)
                                drawCircle(CanvasSelectionColor, radius = LassoHeadRadius.toPx(), center = shownLoop.last())
                            }
                        }
                        if (selectionBoxAlpha > 0f) {
                            val movedNodeBounds = nodes
                                .filter { it.nodeId in layout.movedCardIds }
                                .map { Rect(it.x, it.y, it.x + it.width, it.y + it.height) }
                                .reduce { bounds, nodeBounds ->
                                    Rect(
                                        left = minOf(bounds.left, nodeBounds.left),
                                        top = minOf(bounds.top, nodeBounds.top),
                                        right = maxOf(bounds.right, nodeBounds.right),
                                        bottom = maxOf(bounds.bottom, nodeBounds.bottom)
                                    )
                                }
                                .includingPoints(movedPenStroke)
                            val selectionBox = viewport.worldRectToScreen(movedNodeBounds, pixelDensity)
                                .inflate(SELECTION_BOX_PADDING.toPx())
                            drawRoundRect(
                                color = CanvasSelectionColor,
                                topLeft = selectionBox.topLeft,
                                size = selectionBox.size,
                                cornerRadius = CornerRadius(SELECTION_BOX_CORNER_RADIUS.toPx()),
                                alpha = selectionBoxAlpha,
                                style = dashedSelectionLineStyle
                            )
                        }
                    }
                }
                val highlightedEdge = edges.first { it.edgeId == HIGHLIGHTED_EDGE_ID }
                val highlightedCurve = worldCurveFor(highlightedEdge, nodesById)
                AnimatedVisibility(
                    visible = isEdgeSelected && highlightedCurve != null,
                    enter = fadeIn(tween(200)),
                    exit = fadeOut(tween(200))
                ) {
                    if (highlightedCurve != null) {
                        CanvasEdgeSelectionPill(
                            anchorOnScreen = viewport.worldToScreen(highlightedCurve.pointAt(0.5f), pixelDensity),
                            currentColorName = highlightedEdge.color,
                            currentLinePattern = highlightedEdge.linePattern,
                            onDelete = {},
                            onColorSelected = {},
                            onLinePatternSelected = {}
                        )
                    }
                }
            }

            CanvasBackButton(
                hazeState = hazeState,
                onClick = {},
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(if (isDesktopPlatform) CanvasPreviewDesktopTopStartPadding else CanvasPreviewMobileTopStartPadding)
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(if (isDesktopPlatform) CanvasPreviewDesktopTopEndPadding else CanvasPreviewMobileTopEndPadding)
            ) {
                CanvasZoomButtons(hazeState = hazeState, onZoomIn = {}, onShowBusiestArea = {}, onZoomOut = {})
                CanvasUndoRedoButtons(hazeState = hazeState, onUndo = {}, onRedo = {})
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(if (isDesktopPlatform) CanvasPreviewDesktopToolbarPadding else CanvasPreviewMobileToolbarPadding)
            ) {
                CanvasToolbar(hazeState = hazeState, activeTool = activeTool, onToolClick = {})
            }
        }
    }
}
