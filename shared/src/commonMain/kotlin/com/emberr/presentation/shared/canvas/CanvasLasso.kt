package com.emberr.presentation.shared.canvas

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import com.emberr.data.local.room.entity.CanvasStrokeEntity
import com.emberr.data.local.room.entity.CanvasStrokeTool
import com.emberr.domain.canvas.CanvasContent

private const val SHARE_INSIDE_LOOP_TO_BE_PICKED = 0.5f
private const val BOX_SAMPLES_PER_SIDE = 5
private const val LINE_SAMPLE_STEPS = 10

class CanvasItemIds(val nodeIds: Set<String>, val strokeIds: Set<String>) {
    val isEmpty: Boolean
        get() = nodeIds.isEmpty() && strokeIds.isEmpty()
}

/** Returns the ids of nodes and strokes that are at least half inside the lasso loop, all in board units. */
fun itemsMostlyInsideLoop(canvas: CanvasContent, loop: List<Offset>, strokeCache: CanvasStrokeCache): CanvasItemIds {
    if (loop.size < 3) return CanvasItemIds(emptySet(), emptySet())
    val loopBounds = Rect(loop.minOf { it.x }, loop.minOf { it.y }, loop.maxOf { it.x }, loop.maxOf { it.y })
    val nodeIds = canvas.nodes
        .filter { node -> node.worldRect.overlaps(loopBounds) && node.worldRect.samplePoints().areMostlyInside(loop) }
        .mapTo(HashSet()) { it.nodeId }
    val strokeIds = canvas.strokes
        .filter { stroke -> strokeCache.boundsOnBoard(stroke).overlaps(loopBounds) && strokeCache.boardPointsOf(stroke).areMostlyInside(loop) }
        .mapTo(HashSet()) { it.strokeId }
    return CanvasItemIds(nodeIds, strokeIds)
}

/** Returns the board (world) rectangle that contains all the given nodes and strokes, or null if there are none. */
fun boundsOfItems(canvas: CanvasContent, nodeIds: Set<String>, strokeIds: Set<String>, strokeCache: CanvasStrokeCache): Rect? {
    val nodeRects = canvas.nodes.filter { it.nodeId in nodeIds }.map { it.worldRect }
    val strokeRects = canvas.strokes.filter { it.strokeId in strokeIds }.map { strokeCache.boundsOnBoard(it) }
    return (nodeRects + strokeRects).combinedBoundsOrNull()
}

/** Checks whether this point is inside the loop by counting how many loop sides a line to its right crosses. */
private fun Offset.isInsideLoop(loop: List<Offset>): Boolean {
    var isInside = false
    var previous = loop.last()
    for (current in loop) {
        if ((current.y > y) != (previous.y > y)) {
            val crossingX = previous.x + (y - previous.y) / (current.y - previous.y) * (current.x - previous.x)
            if (x < crossingX) isInside = !isInside
        }
        previous = current
    }
    return isInside
}

/** Checks whether the list is not empty and at least half of these points are inside the loop. */
private fun List<Offset>.areMostlyInside(loop: List<Offset>): Boolean =
    isNotEmpty() && count { it.isInsideLoop(loop) } >= size * SHARE_INSIDE_LOOP_TO_BE_PICKED

/** Returns a 5 by 5 grid of points spread evenly inside this rectangle. */
private fun Rect.samplePoints(): List<Offset> = (0 until BOX_SAMPLES_PER_SIDE).flatMap { column ->
    (0 until BOX_SAMPLES_PER_SIDE).map { row ->
        Offset(
            left + width * (column + 0.5f) / BOX_SAMPLES_PER_SIDE,
            top + height * (row + 0.5f) / BOX_SAMPLES_PER_SIDE
        )
    }
}

/** Returns points along a stroke in board (world) units, sampling evenly along straight line strokes. */
private fun CanvasStrokeCache.boardPointsOf(stroke: CanvasStrokeEntity): List<Offset> {
    if (stroke.tool == CanvasStrokeTool.LINE) {
        val (lineStart, lineEnd) = lineEndsOf(stroke) ?: return emptyList()
        return (0..LINE_SAMPLE_STEPS).map { step -> lerp(lineStart, lineEnd, step.toFloat() / LINE_SAMPLE_STEPS) }
    }
    return pointsFor(stroke).map { Offset(stroke.x + it.x, stroke.y + it.y) }
}
