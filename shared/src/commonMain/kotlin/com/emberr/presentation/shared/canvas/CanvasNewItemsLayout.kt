package com.emberr.presentation.shared.canvas

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntSize
import com.emberr.data.local.room.entity.CanvasNodeEntity
import com.emberr.data.local.room.entity.CanvasNodeType
import com.emberr.domain.canvas.CanvasContent
import com.emberr.domain.canvas.CanvasStrokePoints
import com.emberr.domain.canvas.CanvasViewPosition
import com.emberr.domain.model.BookmarkBlock
import com.emberr.domain.model.ImageBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.TextBlock
import java.util.UUID
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

private const val NEW_IMAGE_LONGEST_SIDE = 320f
private const val NEW_ITEMS_GAP = 24f
private val emptyCanvasTopLeft = Offset(NEW_ITEMS_GAP * 2f, NEW_ITEMS_GAP * 2f)

class CanvasGridLayout(val topLeftCorners: List<Offset>, val size: Size)

private class CardFromBlock(val blockId: String, val size: Size, val imageFileName: String?, val text: String)

/** Returns the starting card size for an image, keeping its shape and scaling its longest side to a fixed size. */
fun canvasImageCardSize(pixelSize: IntSize?): Size {
    val imageWidth = pixelSize?.width?.toFloat() ?: 4f
    val imageHeight = pixelSize?.height?.toFloat() ?: 3f
    val scale = max(NEW_IMAGE_LONGEST_SIDE / max(imageWidth, imageHeight), CANVAS_MIN_NODE_HEIGHT / min(imageWidth, imageHeight))
    return Size(imageWidth * scale, imageHeight * scale)
}

/** Creates a new image card node for a canvas at the given position and size, pointing at the image file. */
fun canvasImageNode(
    canvasNoteId: String,
    fileName: String,
    topLeft: Offset,
    size: Size,
    now: Long,
    nodeId: String = UUID.randomUUID().toString()
) = CanvasNodeEntity(
    nodeId = nodeId,
    noteId = canvasNoteId,
    x = topLeft.x,
    y = topLeft.y,
    width = size.width,
    height = size.height,
    text = "",
    createdAt = now,
    updatedAt = now,
    type = CanvasNodeType.IMAGE,
    imagePath = fileName
)

/** Arranges items in a roughly square grid with gaps and returns each item's top-left corner and the grid's size. */
fun gridLayoutOf(itemSizes: List<Size>): CanvasGridLayout {
    if (itemSizes.isEmpty()) return CanvasGridLayout(emptyList(), Size.Zero)
    val columnCount = ceil(sqrt(itemSizes.size.toDouble())).toInt()
    val topLeftCorners = mutableListOf<Offset>()
    var rowTop = 0f
    var widestRowWidth = 0f
    itemSizes.chunked(columnCount).forEach { row ->
        var nextLeft = 0f
        row.forEach { itemSize ->
            topLeftCorners += Offset(nextLeft, rowTop)
            nextLeft += itemSize.width + NEW_ITEMS_GAP
        }
        widestRowWidth = max(widestRowWidth, nextLeft - NEW_ITEMS_GAP)
        rowTop += row.maxOf { it.height } + NEW_ITEMS_GAP
    }
    return CanvasGridLayout(topLeftCorners, Size(widestRowWidth, rowTop - NEW_ITEMS_GAP))
}

/** Returns the top-left corner that places a grid of the given size centered on a world point. */
fun gridTopLeftCenteredOn(worldCenter: Offset, gridSize: Size): Offset =
    worldCenter - Offset(gridSize.width / 2f, gridSize.height / 2f)

/** Picks where to put items added from outside the canvas: the saved view center, beside existing content, or a corner. */
fun gridTopLeftForItemsAddedFromOutside(
    gridSize: Size,
    savedViewPosition: CanvasViewPosition?,
    existingContent: CanvasContent
): Offset {
    if (savedViewPosition != null) {
        return gridTopLeftCenteredOn(Offset(savedViewPosition.centerX, savedViewPosition.centerY), gridSize)
    }
    val contentBounds = liveContentBoundsOf(existingContent) ?: return emptyCanvasTopLeft
    return Offset(contentBounds.right + NEW_ITEMS_GAP * 2f, contentBounds.center.y - gridSize.height / 2f)
}

/** Returns the rectangle around all non-deleted nodes and strokes, or null if the canvas is empty. */
private fun liveContentBoundsOf(content: CanvasContent): Rect? {
    val live = content.liveOnly()
    val nodeAreas = live.nodes.map { it.worldRect }
    val strokeAreas = live.strokes.map { stroke -> CanvasStrokePoints.decode(stroke.points).bounds().translate(stroke.x, stroke.y) }
    return (nodeAreas + strokeAreas).reduceOrNull { bounds, area -> bounds.expandedToInclude(area) }
}

/** Turns image, text and bookmark blocks into canvas cards laid out in a grid, reusing each block id as the node id. */
fun canvasNodesFromBlocks(
    blocks: List<NoteBlock>,
    canvasNoteId: String,
    savedViewPosition: CanvasViewPosition?,
    existingContent: CanvasContent,
    now: Long,
    imagePixelSizeOf: (fileName: String) -> IntSize?
): List<CanvasNodeEntity> {
    val textCardSize = Size(CANVAS_DEFAULT_NODE_WIDTH, CANVAS_DEFAULT_NODE_HEIGHT)
    val cards = blocks.filter { !it.isDeleted }.mapNotNull { block ->
        when {
            block is ImageBlock && !block.localFilePath.isNullOrBlank() -> CardFromBlock(
                blockId = block.id,
                size = canvasImageCardSize(imagePixelSizeOf(block.localFilePath)),
                imageFileName = block.localFilePath,
                text = ""
            )
            block is TextBlock && block.text.isNotBlank() ->
                CardFromBlock(blockId = block.id, size = textCardSize, imageFileName = null, text = block.text)
            block is BookmarkBlock && block.url.isNotBlank() ->
                CardFromBlock(blockId = block.id, size = textCardSize, imageFileName = null, text = block.url)
            else -> null
        }
    }
    val grid = gridLayoutOf(cards.map { it.size })
    val gridTopLeft = gridTopLeftForItemsAddedFromOutside(grid.size, savedViewPosition, existingContent)
    return cards.mapIndexed { index, card ->
        val topLeft = gridTopLeft + grid.topLeftCorners[index]
        if (card.imageFileName != null) {
            canvasImageNode(canvasNoteId, card.imageFileName, topLeft, card.size, now, nodeId = card.blockId)
        } else {
            CanvasNodeEntity(
                nodeId = card.blockId,
                noteId = canvasNoteId,
                x = topLeft.x,
                y = topLeft.y,
                width = card.size.width,
                height = card.size.height,
                text = card.text,
                createdAt = now,
                updatedAt = now
            )
        }
    }
}
