package com.emberr.presentation.shared.canvas

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import com.emberr.data.local.room.entity.CanvasNodeEntity
import com.emberr.data.local.room.entity.CanvasSide
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

const val CANVAS_MIN_ZOOM = 0.05f
const val CANVAS_MAX_ZOOM = 4f
const val CANVAS_MIN_NODE_WIDTH = 80f
const val CANVAS_MIN_NODE_HEIGHT = 40f
const val CANVAS_DEFAULT_NODE_WIDTH = 250f
const val CANVAS_DEFAULT_NODE_HEIGHT = 80f
const val CANVAS_GROUP_PADDING = 24f
const val CANVAS_DUPLICATE_OFFSET = 24f
const val CANVAS_GROUP_TITLE_HEIGHT = 32f
const val CANVAS_FREE_TEXT_PADDING = 4f
const val CANVAS_FREE_TEXT_STARTING_WIDTH = 16f
const val CANVAS_FREE_TEXT_LINE_HEIGHT_RATIO = 1.5f
const val CANVAS_CLUSTER_RADIUS = 600f
const val CANVAS_PREVIEW_MIN_ZOOM = 0.1f
const val CANVAS_PREVIEW_MAX_ZOOM = 1f
const val CANVAS_PREVIEW_FILL_RATIO = 0.85f
const val CANVAS_FIT_FILL_RATIO = 0.85f
const val CANVAS_FIT_MAX_ZOOM = 1f
const val CANVAS_FIT_LINK_DISTANCE = 600f
const val CANVAS_EDGE_LABEL_MAX_WIDTH = 200f

data class CanvasViewport(
    val panOffset: Offset = Offset.Zero,
    val zoom: Float = 1f
) {
    /** Returns how many screen pixels one board unit covers at the current zoom and screen density. */
    fun pixelsPerUnit(density: Float): Float = zoom * density

    /** Converts a position in board (world) units to a position in screen pixels. */
    fun worldToScreen(world: Offset, density: Float): Offset = world * pixelsPerUnit(density) + panOffset

    /** Converts a position in screen pixels to a position in board (world) units. */
    fun screenToWorld(screen: Offset, density: Float): Offset = (screen - panOffset) / pixelsPerUnit(density)

    /** Converts a rectangle in board (world) units to the same rectangle in screen pixels. */
    fun worldRectToScreen(world: Rect, density: Float): Rect = Rect(
        topLeft = worldToScreen(world.topLeft, density),
        bottomRight = worldToScreen(world.bottomRight, density)
    )

    /** Returns a copy of this viewport moved by the given distance in screen pixels. */
    fun pannedBy(screenDelta: Offset): CanvasViewport = copy(panOffset = panOffset + screenDelta)

    /** Returns a viewport zoomed by a factor while the board point under the given screen pixel stays in place. */
    fun zoomedAround(screenPoint: Offset, zoomFactor: Float, density: Float): CanvasViewport {
        val worldPointUnderCursor = screenToWorld(screenPoint, density)
        val newZoom = (zoom * zoomFactor).coerceIn(CANVAS_MIN_ZOOM, CANVAS_MAX_ZOOM)
        return CanvasViewport(
            panOffset = screenPoint - worldPointUnderCursor * (newZoom * density),
            zoom = newZoom
        )
    }
}

/** Returns a viewport at the given zoom that puts a board (world) point at the given screen center. */
fun canvasViewportCenteredOn(worldCenter: Offset, zoom: Float, screenCenter: Offset, density: Float): CanvasViewport {
    val clampedZoom = zoom.coerceIn(CANVAS_MIN_ZOOM, CANVAS_MAX_ZOOM)
    return CanvasViewport(panOffset = screenCenter - worldCenter * (clampedZoom * density), zoom = clampedZoom)
}

/** Returns the board (world) rectangle of an edge label, centered on the middle of the edge curve. */
fun edgeLabelWorldRect(curve: CanvasCurve, labelSize: Size): Rect {
    val middle = curve.pointAt(0.5f)
    return Rect(offset = middle - Offset(labelSize.width / 2f, labelSize.height / 2f), size = labelSize)
}

val CanvasNodeEntity.worldRect: Rect
    get() = Rect(left = x, top = y, right = x + width, bottom = y + height)

val CanvasNodeEntity.groupTitleWorldRect: Rect
    get() = Rect(left = x, top = y - CANVAS_GROUP_TITLE_HEIGHT, right = x + width, bottom = y)

/** Returns the largest group of boxes whose centers lie within the cluster radius of one box's center. */
fun busiestClusterOf(boxes: List<Rect>, clusterRadius: Float): List<Rect> {
    if (boxes.isEmpty()) return emptyList()
    return boxes
        .map { candidate -> boxes.filter { (it.center - candidate.center).getDistance() <= clusterRadius } }
        .maxBy { cluster -> cluster.size }
}

/** Returns a viewport that fits the busiest cluster of content into the preview, or null if there is no content. */
fun canvasPreviewViewport(contentRects: List<Rect>, previewSize: Size, density: Float): CanvasViewport? {
    val busiestCluster = busiestClusterOf(contentRects, CANVAS_CLUSTER_RADIUS).ifEmpty { return null }
    return canvasViewportFitting(
        contentBounds = busiestCluster.reduce { bounds, rect -> bounds.expandedToInclude(rect) },
        viewSize = previewSize,
        density = density,
        fillRatio = CANVAS_PREVIEW_FILL_RATIO,
        allowedZoom = CANVAS_PREVIEW_MIN_ZOOM..CANVAS_PREVIEW_MAX_ZOOM
    )
}

/** Returns a viewport that fits the largest chain of nearby content on the board, or null if there is no content. */
fun canvasViewportFittingLargestChain(contentRects: List<Rect>, boardSize: Size, density: Float): CanvasViewport? {
    val largestChain = largestChainOf(contentRects, CANVAS_FIT_LINK_DISTANCE).ifEmpty { return null }
    return canvasViewportFitting(
        contentBounds = largestChain.reduce { bounds, rect -> bounds.expandedToInclude(rect) },
        viewSize = boardSize,
        density = density,
        fillRatio = CANVAS_FIT_FILL_RATIO,
        allowedZoom = CANVAS_MIN_ZOOM..CANVAS_FIT_MAX_ZOOM
    )
}

/** Returns the biggest group of boxes linked to each other by gaps no wider than the link distance. */
fun largestChainOf(boxes: List<Rect>, linkDistance: Float): List<Rect> {
    val boxesNotInAChain = boxes.toMutableList()
    var largestChain = emptyList<Rect>()
    while (boxesNotInAChain.isNotEmpty()) {
        val chain = mutableListOf(boxesNotInAChain.removeAt(boxesNotInAChain.lastIndex))
        var nextIndexToCheck = 0
        while (nextIndexToCheck < chain.size) {
            val box = chain[nextIndexToCheck]
            val nearbyBoxes = boxesNotInAChain.filter { gapBetween(box, it) <= linkDistance }
            boxesNotInAChain.removeAll(nearbyBoxes)
            chain += nearbyBoxes
            nextIndexToCheck++
        }
        if (chain.size > largestChain.size) largestChain = chain
    }
    return largestChain
}

/** Returns the shortest empty distance between two rectangles, or zero if they touch or overlap. */
private fun gapBetween(first: Rect, second: Rect): Float {
    val horizontalGap = max(0f, max(first.left - second.right, second.left - first.right))
    val verticalGap = max(0f, max(first.top - second.bottom, second.top - first.bottom))
    return Offset(horizontalGap, verticalGap).getDistance()
}

/** Returns a viewport that centers the content in the view at a zoom that fits it, or null if the view has no size. */
private fun canvasViewportFitting(
    contentBounds: Rect,
    viewSize: Size,
    density: Float,
    fillRatio: Float,
    allowedZoom: ClosedFloatingPointRange<Float>
): CanvasViewport? {
    if (viewSize.isEmpty()) return null
    val fittingZoom = min(viewSize.width / contentBounds.width, viewSize.height / contentBounds.height) / density
    val zoom = (fittingZoom * fillRatio).coerceIn(allowedZoom)
    return CanvasViewport(panOffset = viewSize.center - contentBounds.center * (zoom * density), zoom = zoom)
}

/** Returns the smallest rectangle that contains both this rectangle and the other one. */
fun Rect.expandedToInclude(other: Rect): Rect = Rect(
    left = min(left, other.left),
    top = min(top, other.top),
    right = max(right, other.right),
    bottom = max(bottom, other.bottom)
)

/** Returns the smallest rectangle that contains every rectangle in the list, or null if the list is empty. */
fun List<Rect>.combinedBoundsOrNull(): Rect? = reduceOrNull { bounds, rect -> bounds.expandedToInclude(rect) }

/** Returns a rectangle of the given width and height whose center is at the given point. */
fun rectCenteredOn(center: Offset, width: Float, height: Float): Rect = Rect(
    left = center.x - width / 2f,
    top = center.y - height / 2f,
    right = center.x + width / 2f,
    bottom = center.y + height / 2f
)

/** Returns the middle point of the given side of this rectangle, where an edge connects. */
fun Rect.anchorOn(side: CanvasSide): Offset = when (side) {
    CanvasSide.TOP -> Offset(center.x, top)
    CanvasSide.RIGHT -> Offset(right, center.y)
    CanvasSide.BOTTOM -> Offset(center.x, bottom)
    CanvasSide.LEFT -> Offset(left, center.y)
}

/** Returns a one-unit direction pointing out of a box from this side, for example straight up for TOP. */
fun CanvasSide.outwardDirection(): Offset = when (this) {
    CanvasSide.TOP -> Offset(0f, -1f)
    CanvasSide.RIGHT -> Offset(1f, 0f)
    CanvasSide.BOTTOM -> Offset(0f, 1f)
    CanvasSide.LEFT -> Offset(-1f, 0f)
}

/** Returns the side of this rectangle that is closest to the given point. */
fun Rect.sideClosestTo(point: Offset): CanvasSide = listOf(
    CanvasSide.TOP to abs(point.y - top),
    CanvasSide.RIGHT to abs(point.x - right),
    CanvasSide.BOTTOM to abs(point.y - bottom),
    CanvasSide.LEFT to abs(point.x - left)
).minBy { (_, distance) -> distance }.first

data class CanvasResizeEdges(
    val left: Boolean,
    val top: Boolean,
    val right: Boolean,
    val bottom: Boolean
)

/** Returns which edges of this rectangle the point is close enough to grab for resizing, or null if none. */
fun Rect.resizeEdgesAt(point: Offset, grabDistance: Float): CanvasResizeEdges? {
    if (!inflate(grabDistance).contains(point)) return null
    val distanceToLeft = abs(point.x - left)
    val distanceToRight = abs(point.x - right)
    val distanceToTop = abs(point.y - top)
    val distanceToBottom = abs(point.y - bottom)
    val edges = CanvasResizeEdges(
        left = distanceToLeft <= grabDistance && distanceToLeft <= distanceToRight,
        top = distanceToTop <= grabDistance && distanceToTop <= distanceToBottom,
        right = distanceToRight <= grabDistance && distanceToRight < distanceToLeft,
        bottom = distanceToBottom <= grabDistance && distanceToBottom < distanceToTop
    )
    return edges.takeIf { it.left || it.top || it.right || it.bottom }
}

/** Returns this rectangle with the grabbed edges moved by the drag delta, never smaller than the minimum size. */
fun Rect.resizedBy(edges: CanvasResizeEdges, delta: Offset, minimumWidth: Float, minimumHeight: Float): Rect = Rect(
    left = if (edges.left) min(left + delta.x, right - minimumWidth) else left,
    top = if (edges.top) min(top + delta.y, bottom - minimumHeight) else top,
    right = if (edges.right) max(right + delta.x, left + minimumWidth) else right,
    bottom = if (edges.bottom) max(bottom + delta.y, top + minimumHeight) else bottom
)

data class CanvasCurve(
    val start: Offset,
    val startControl: Offset,
    val endControl: Offset,
    val end: Offset
) {
    /** Returns the point on this curve at the given progress, where 0 is the start and 1 is the end. */
    fun pointAt(progress: Float): Offset {
        val remaining = 1f - progress
        return start * (remaining * remaining * remaining) +
            startControl * (3f * remaining * remaining * progress) +
            endControl * (3f * remaining * progress * progress) +
            end * (progress * progress * progress)
    }

    /** Returns the progress value (0 to 1) of the sampled curve point that is closest to the given point. */
    fun closestProgressTo(point: Offset, samples: Int = 48): Float =
        (0..samples).minBy { step -> (pointAt(step.toFloat() / samples) - point).getDistance() }.toFloat() / samples

    /** Returns the approximate shortest distance from a point to this curve by checking short straight pieces of it. */
    fun distanceTo(point: Offset, samples: Int = 24): Float {
        var closest = Float.MAX_VALUE
        var previous = start
        for (step in 1..samples) {
            val current = pointAt(step.toFloat() / samples)
            closest = min(closest, distanceFromPointToSegment(point, previous, current))
            previous = current
        }
        return closest
    }
}

/** Builds a curve between two points whose control points push straight out from the connected sides. */
fun edgeCurve(start: Offset, startSide: CanvasSide?, end: Offset, endSide: CanvasSide?, controlDistance: Float): CanvasCurve =
    CanvasCurve(
        start = start,
        startControl = if (startSide == null) start else start + startSide.outwardDirection() * controlDistance,
        endControl = if (endSide == null) end else end + endSide.outwardDirection() * controlDistance,
        end = end
    )

/** Returns how far the curve's control points sit from its ends: half the distance, kept between the limits. */
fun edgeControlDistance(start: Offset, end: Offset, minimum: Float, maximum: Float): Float =
    ((end - start).getDistance() / 2f).coerceIn(minimum, maximum)

/** Returns the shortest distance from a point to a straight line segment. */
fun distanceFromPointToSegment(point: Offset, segmentStart: Offset, segmentEnd: Offset): Float {
    val segment = segmentEnd - segmentStart
    val lengthSquared = segment.x * segment.x + segment.y * segment.y
    if (lengthSquared == 0f) return (point - segmentStart).getDistance()
    val toPoint = point - segmentStart
    val projection = ((toPoint.x * segment.x + toPoint.y * segment.y) / lengthSquared).coerceIn(0f, 1f)
    return (point - (segmentStart + segment * projection)).getDistance()
}

/** Returns the starting height of a free text box: one line at this font size plus top and bottom padding. */
fun freeTextStartingHeight(fontSize: Float): Float = fontSize * CANVAS_FREE_TEXT_LINE_HEIGHT_RATIO + CANVAS_FREE_TEXT_PADDING * 2

/** Returns how strongly the board should auto-scroll on each axis when the pointer is near a board edge. */
fun autoscrollPushNear(pointer: Offset, boardSize: Size, edgeZone: Float): Offset {
    /** Returns a push from -1 to 1 along one axis that grows as the position gets closer to either edge. */
    fun pushAlong(position: Float, length: Float): Float = when {
        position < edgeZone -> -((edgeZone - position) / edgeZone).coerceAtMost(1f)
        position > length - edgeZone -> ((position - (length - edgeZone)) / edgeZone).coerceAtMost(1f)
        else -> 0f
    }
    return Offset(pushAlong(pointer.x, boardSize.width), pushAlong(pointer.y, boardSize.height))
}
