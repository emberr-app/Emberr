// Remembers where blocks, their + and drag buttons and column dividers sit, for dragging blocks and skipping text selection.
package com.emberr.presentation.shared.editor.move

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow

/** The editor's registry of block buttons, so buttons drawn inside a block, like a table row's, can mark where text and box selection must not start. */
internal val LocalBlockLayoutRegistry = staticCompositionLocalOf<BlockLayoutRegistry?> { null }

/** Remembers the on-screen places of blocks, their buttons and column dividers for one editor. */
internal class BlockLayoutRegistry {
    var listCoordinates: LayoutCoordinates? = null
    private val layersOfBlocks = mutableMapOf<String, GraphicsLayer>()
    private val coordinatesOfBlocks = mutableMapOf<String, LayoutCoordinates>()
    private val coordinatesOfHandles = mutableMapOf<String, LayoutCoordinates>()
    private val coordinatesOfAddButtons = mutableMapOf<String, LayoutCoordinates>()
    private val coordinatesOfColumnDividers = mutableMapOf<String, LayoutCoordinates>()

    /** Tells whether a point is on a shown + button, drag handle or column divider, where text selection must not start. */
    fun isOnBlockButton(pointInWindow: Offset): Boolean =
        isOnAddOrMoveButton(pointInWindow) ||
            coordinatesOfColumnDividers.values.any { it.containsInWindow(pointInWindow) }

    /** Tells whether a point is on a shown + button or drag handle, which sit in front of column dividers. */
    fun isOnAddOrMoveButton(pointInWindow: Offset): Boolean =
        coordinatesOfHandles.values.any { it.containsInWindow(pointInWindow) } ||
            coordinatesOfAddButtons.values.any { it.containsInWindow(pointInWindow) }

    /** Remembers where the divider on the right of a column sits. */
    fun rememberColumnDivider(leftColumnId: String, coordinates: LayoutCoordinates) {
        coordinatesOfColumnDividers[leftColumnId] = coordinates
    }

    /** Forgets a column divider that left the screen. */
    fun forgetColumnDivider(leftColumnId: String) {
        coordinatesOfColumnDividers.remove(leftColumnId)
    }

    private fun LayoutCoordinates.containsInWindow(pointInWindow: Offset): Boolean =
        isAttached && boundsInWindow().contains(pointInWindow)

    fun rememberHandle(handleId: String, coordinates: LayoutCoordinates) {
        coordinatesOfHandles[handleId] = coordinates
    }

    fun forgetHandle(handleId: String) {
        coordinatesOfHandles.remove(handleId)
    }

    fun rememberAddButton(blockId: String, coordinates: LayoutCoordinates) {
        coordinatesOfAddButtons[blockId] = coordinates
    }

    fun forgetAddButton(blockId: String) {
        coordinatesOfAddButtons.remove(blockId)
    }

    fun coordinatesOfHandle(handleId: String): LayoutCoordinates? = coordinatesOfHandles[handleId]

    fun layerOfBlock(blockId: String): GraphicsLayer? = layersOfBlocks[blockId]

    fun rememberBlockLayer(blockId: String, layer: GraphicsLayer) {
        layersOfBlocks[blockId] = layer
    }

    fun rememberBlockCoordinates(blockId: String, coordinates: LayoutCoordinates) {
        coordinatesOfBlocks[blockId] = coordinates
    }

    fun forgetBlock(blockId: String, layer: GraphicsLayer) {
        if (layersOfBlocks[blockId] !== layer) return
        layersOfBlocks.remove(blockId)
        coordinatesOfBlocks.remove(blockId)
    }

    fun boundsOfBlockInList(blockId: String): Rect? {
        val list = listCoordinates?.takeIf { it.isAttached } ?: return null
        val blockCoordinates = coordinatesOfBlocks[blockId]?.takeIf { it.isAttached } ?: return null
        return list.localBoundingBoxOf(blockCoordinates, clipBounds = false)
    }

    fun topLeftOfBlockInList(blockId: String, list: LayoutCoordinates, fallback: Offset): Offset {
        val blockCoordinates = coordinatesOfBlocks[blockId]?.takeIf { it.isAttached } ?: return fallback
        return list.localPositionOf(blockCoordinates, Offset.Zero)
    }
}
