package com.emberr.presentation.shared.canvas

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.emberr.data.local.room.entity.CanvasEdgeEntity
import com.emberr.data.local.room.entity.CanvasNodeEntity
import com.emberr.data.local.room.entity.CanvasSide
import com.emberr.domain.canvas.CanvasContent
import com.emberr.domain.canvas.isFreeText
import com.emberr.domain.canvas.isGroup

internal data class CanvasHandle(val nodeId: String, val side: CanvasSide)

internal class CanvasHitTester(
    private val canvas: CanvasContent,
    private val viewport: CanvasViewport,
    private val density: Float,
    private val edgeLabelSizes: Map<String, Size> = emptyMap()
) {

    /** Returns the node's rectangle in screen pixels. */
    fun screenRectOf(node: CanvasNodeEntity): Rect = viewport.worldRectToScreen(node.worldRect, density)

    /** Returns the screen pixel position where an edge attaches to the given side of the node. */
    fun screenAnchorOf(node: CanvasNodeEntity, side: CanvasSide): Offset = viewport.worldToScreen(node.anchorOn(side), density)

    /** Returns the screen pixel rectangle of the title bar above a group. */
    fun groupTitleScreenRectOf(group: CanvasNodeEntity): Rect =
        viewport.worldRectToScreen(group.groupTitleWorldRect, density)

    /** Returns all non-group nodes, with the ones drawn on top listed first. */
    fun textNodesTopFirst(): List<CanvasNodeEntity> = canvas.nodes.filter { !it.isGroup }.asReversed()

    /** Returns all group nodes sorted from the smallest area to the largest. */
    fun groupsSmallestFirst(): List<CanvasNodeEntity> =
        canvas.nodes.filter { it.isGroup }.sortedBy { it.width * it.height }

    /** Returns the topmost non-group node under the screen point, with an optional extra margin, or null. */
    fun textNodeAt(screenPoint: Offset, margin: Float = 0f): CanvasNodeEntity? =
        textNodesTopFirst().firstOrNull { screenRectOf(it).inflate(margin).contains(screenPoint) }

    /** Returns the smallest group whose box or title bar is under the screen point, or null. */
    fun groupAt(screenPoint: Offset, margin: Float = 0f): CanvasNodeEntity? =
        groupsSmallestFirst().firstOrNull { group ->
            screenRectOf(group).inflate(margin).contains(screenPoint) ||
                groupTitleScreenRectOf(group).contains(screenPoint)
        }

    /** Returns the node under the screen point, preferring normal nodes over groups, or null. */
    fun nodeAt(screenPoint: Offset, margin: Float = 0f): CanvasNodeEntity? =
        textNodeAt(screenPoint, margin) ?: groupAt(screenPoint, margin)

    /** Returns the connection handle of a candidate node within the hit radius of the screen point, or null. */
    fun handleAt(screenPoint: Offset, candidateNodeIds: Collection<String>, hitRadius: Float): CanvasHandle? {
        for (node in canvas.nodes.filter { it.nodeId in candidateNodeIds }) {
            val side = CanvasSide.entries.firstOrNull { side ->
                (screenAnchorOf(node, side) - screenPoint).getDistance() <= hitRadius
            }
            if (side != null) return CanvasHandle(node.nodeId, side)
        }
        return null
    }

    /** Returns the node and the edges grabbed for resizing at the screen point, or null if none is grabbed. */
    fun resizeZoneAt(
        screenPoint: Offset,
        grabDistance: Float,
        onlyNodeIds: Set<String>? = null
    ): Pair<CanvasNodeEntity, CanvasResizeEdges>? {
        for (node in textNodesTopFirst() + groupsSmallestFirst()) {
            if (onlyNodeIds != null && node.nodeId !in onlyNodeIds) continue
            val screenRect = screenRectOf(node)
            if (!node.isFreeText) {
                val edges = screenRect.resizeEdgesAt(screenPoint, grabDistance)
                if (edges != null) return node to edges
            }
            if (screenRect.contains(screenPoint)) return null
        }
        return null
    }

    /** Returns the topmost edge whose curve or label is near the screen point, or null. */
    fun edgeAt(screenPoint: Offset, hitDistance: Float): CanvasEdgeEntity? {
        val nodesById = canvas.nodes.associateBy { it.nodeId }
        return canvas.edges.lastOrNull { edge ->
            val curve = screenCurveFor(edge, nodesById, viewport, density) ?: return@lastOrNull false
            curve.distanceTo(screenPoint) <= hitDistance || edgeLabelScreenRectOf(edge, nodesById)?.contains(screenPoint) == true
        }
    }

    /** Returns the screen rectangle of the label of the edge with this id, or null if it is not found or not measured. */
    fun labelAreaOfEdge(edgeId: String?): Rect? {
        val edge = canvas.edges.firstOrNull { it.edgeId == edgeId } ?: return null
        return labelScreenRectOf(edge, canvas.nodes.associateBy { it.nodeId })
    }

    /** Returns the screen rectangle of an edge's label, or null if the edge has no label text. */
    private fun edgeLabelScreenRectOf(edge: CanvasEdgeEntity, nodesById: Map<String, CanvasNodeEntity>): Rect? {
        if (edge.label.isNullOrBlank()) return null
        return labelScreenRectOf(edge, nodesById)
    }

    /** Returns the screen rectangle where the edge's label is drawn, or null if its size or curve is unknown. */
    private fun labelScreenRectOf(edge: CanvasEdgeEntity, nodesById: Map<String, CanvasNodeEntity>): Rect? {
        val labelSize = edgeLabelSizes[edge.edgeId] ?: return null
        val worldCurve = worldCurveFor(edge, nodesById) ?: return null
        return viewport.worldRectToScreen(edgeLabelWorldRect(worldCurve, labelSize), density)
    }

    /** Returns the handle a dragged edge end snaps to: a nearby anchor, or the closest side of the node underneath. */
    fun snapTargetNear(screenPoint: Offset, anchoredNodeId: String, snapRadius: Float): CanvasHandle? {
        val candidateNodes = (textNodesTopFirst() + groupsSmallestFirst()).filter { it.nodeId != anchoredNodeId }
        val nearestPoint = candidateNodes.flatMap { node ->
            CanvasSide.entries.map { side ->
                CanvasHandle(node.nodeId, side) to (screenAnchorOf(node, side) - screenPoint).getDistance()
            }
        }.minByOrNull { (_, distance) -> distance }
        if (nearestPoint != null && nearestPoint.second <= snapRadius) return nearestPoint.first

        val nodeUnderPointer = candidateNodes.firstOrNull { screenRectOf(it).contains(screenPoint) } ?: return null
        val closestSide = nodeUnderPointer.worldRect.sideClosestTo(viewport.screenToWorld(screenPoint, density))
        return CanvasHandle(nodeUnderPointer.nodeId, closestSide)
    }

    /** Returns the screen area used for editing the node's text, or null if the node is not found. */
    fun editingAreaOf(editingNodeId: String?, edgeGrabDistance: Float): Rect? {
        val editingNode = canvas.nodes.firstOrNull { it.nodeId == editingNodeId } ?: return null
        return when {
            editingNode.isGroup -> groupTitleScreenRectOf(editingNode)
            editingNode.isFreeText -> screenRectOf(editingNode)
            else -> screenRectOf(editingNode).deflate(edgeGrabDistance)
        }
    }
}
