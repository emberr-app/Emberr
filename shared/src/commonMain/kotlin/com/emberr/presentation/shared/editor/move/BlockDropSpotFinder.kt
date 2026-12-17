// Finds where a dragged block would land under the pointer and where its drop line is drawn.
package com.emberr.presentation.shared.editor.move

import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.editor.ColumnRowItem
import com.emberr.presentation.shared.editor.EditorListItem
import com.emberr.presentation.shared.editor.EditorListItems
import com.emberr.presentation.shared.editor.ShownBlock
import com.emberr.presentation.shared.editor.SingleBlockItem
import com.emberr.presentation.shared.editor.blockViews.callout.CalloutBoxInsideDropLineOffset
import com.emberr.presentation.shared.editor.blockViews.callout.isHiddenCalloutBoxRow
import com.emberr.presentation.shared.editor.hidesItsChildren

private const val CollapsedBlockEdgeZoneFraction = 0.25f
private const val BesideDropZoneShareOfBlock = 0.2f
private val BesideDropZoneMostWidth = 64.dp
private val BesideDropLineGapFromText = 8.dp

private class BlockOnScreen(val shownBlock: ShownBlock, val bounds: Rect) {
    val id: String get() = shownBlock.block.id
}

/** A block, or a whole inner row taken as one piece, inside a column as it sits on screen. */
private class ColumnPiece(val item: EditorListItem, val bounds: Rect, val loneBlock: BlockOnScreen?) {
    val innerRow: ColumnRowItem? get() = item as? ColumnRowItem
    val firstShownBlock: ShownBlock get() = item.shownBlocks.first()
    val lastShownBlock: ShownBlock get() = item.shownBlocks.last()
}

/** A column of a row as it sits on screen, with its blocks and inner rows from top to bottom. */
private class MeasuredColumn(val id: String, val baseIndentationLevel: Int, val pieces: List<ColumnPiece>) {
    val loneBlocks: List<BlockOnScreen> = pieces.mapNotNull { it.loneBlock }
    val left: Float = pieces.minOf { it.bounds.left }
    val right: Float = pieces.maxOf { it.bounds.right }
    val top: Float = pieces.first().bounds.top
    val bottom: Float = pieces.last().bounds.bottom

    /** How far the x position is to the left or right of this column, or 0 when it is over it. */
    fun horizontalDistanceTo(x: Float): Float = when {
        x < left -> left - x
        x > right -> x - right
        else -> 0f
    }

    /** Finds the inner row level with the pointer, when the pointer is over this column. */
    fun innerRowAt(pointer: Offset): ColumnRowItem? {
        if (horizontalDistanceTo(pointer.x) > 0f) return null
        val pieceLevelWithPointer = pieces.firstOrNull { pointer.y >= it.bounds.top && pointer.y < it.bounds.bottom }
        return pieceLevelWithPointer?.innerRow
    }
}

private class BesideZone(val blockId: String, val side: BlockSide, val line: BlockDropLinePlace.AlongBlockSide)

private class BesideEdges(
    private val textLeft: Float,
    private val textRight: Float,
    private val boxRight: Float,
    private val zoneWidth: Float,
    private val lineGapFromText: Float
) {
    fun isInRightZone(x: Float): Boolean = x > boxRight - zoneWidth && x <= boxRight
    fun lineXBesideText(side: BlockSide): Float = when (side) {
        BlockSide.Left -> textLeft - lineGapFromText
        BlockSide.Right -> textRight + lineGapFromText
    }
}

internal fun EditorListItems.indexOfVisibleItem(item: LazyListItemInfo): Int? =
    (item.key as? String)?.let { itemIndexByKey[it] }

internal class BlockDropSpotFinder(
    private val listState: LazyListState,
    private val density: Density,
    private val layoutRegistry: BlockLayoutRegistry,
    private val shownBlocks: List<NoteBlock>,
    private val listItems: EditorListItems,
    private val draggedBlockIds: Set<String>,
    private val indentationLevelInNoteForDrop: (blockIds: Set<String>, target: BlockDropTarget) -> Int?
) {
    private val calloutBoxInsideDropLineOffsetPx = with(density) { CalloutBoxInsideDropLineOffset.toPx() }

    fun blockIdAt(pointer: Offset): String? {
        val itemUnderPointer = listState.layoutInfo.itemAt(pointer) ?: return null
        return singleBlockOf(itemUnderPointer)?.id
    }

    /** Finds where the dragged blocks would land under the pointer, or null when they can't land there. */
    fun dropSpotAt(pointer: Offset): BlockDropSpot? {
        val layoutInfo = listState.layoutInfo
        val blockItems = layoutInfo.visibleItemsInfo.filter { listItems.indexOfVisibleItem(it) != null }
        if (blockItems.isEmpty()) return null
        val pointerYInItems = pointer.y + layoutInfo.viewportStartOffset
        val itemUnderPointer = layoutInfo.itemAt(pointer)
        val listItemUnderPointer = itemUnderPointer?.let { listItemOf(it) }
        if (isDesktopPlatform && listItemUnderPointer != null) {
            when (listItemUnderPointer) {
                is ColumnRowItem -> return dropSpotInRowAt(pointer, listItemUnderPointer)
                is SingleBlockItem -> {
                    val zone = besideZoneOfLoneBlockAt(pointer, listItemUnderPointer)
                    if (zone != null) {
                        val besideSpot = besideDropSpotFor(zone)
                        if (besideSpot != null) return besideSpot
                    }
                }
            }
        }
        val dropIntoCollapsedBlock = collapsedBlockAt(pointerYInItems, itemUnderPointer)
            ?.let { blockId -> dropSpotFor(BlockDropTarget.IntoCollapsedBlock(blockId), line = null) }
        return dropIntoCollapsedBlock ?: dropSpotBetweenBlocksAt(pointerYInItems, blockItems, layoutInfo.viewportStartOffset)
    }

    private fun LazyListLayoutInfo.itemAt(pointer: Offset): LazyListItemInfo? {
        val pointerYInItems = pointer.y + viewportStartOffset
        return visibleItemsInfo.firstOrNull { pointerYInItems >= it.offset && pointerYInItems < it.offset + it.size }
    }

    private fun listItemOf(item: LazyListItemInfo): EditorListItem? = listItems.indexOfVisibleItem(item)?.let { listItems.items[it] }

    private fun singleBlockOf(item: LazyListItemInfo): NoteBlock? =
        (listItemOf(item) as? SingleBlockItem)?.shownBlock?.let { shownBlocks.getOrNull(it.index) }

    private fun collapsedBlockAt(pointerYInItems: Float, itemUnderPointer: LazyListItemInfo?): String? {
        if (itemUnderPointer == null) return null
        val block = singleBlockOf(itemUnderPointer) ?: return null
        if (!block.hidesItsChildren()) return null
        val isInMiddle = isInMiddleOfBlock(pointerYInItems, itemUnderPointer.offset.toFloat(), itemUnderPointer.size.toFloat())
        return if (isInMiddle) block.id else null
    }

    private fun isInMiddleOfBlock(y: Float, top: Float, height: Float): Boolean {
        val edgeZone = height * CollapsedBlockEdgeZoneFraction
        return y > top + edgeZone && y < top + height - edgeZone
    }

    /** Finds the gap between rows nearest the pointer; above a Callout 2's first row, the box's top edge splits it into "above the box" and "first inside the box". */
    private fun dropSpotBetweenBlocksAt(pointerYInItems: Float, blockItems: List<LazyListItemInfo>, viewportStartOffset: Int): BlockDropSpot? {
        val gapIndex = blockItems.gapIndexAt(pointerYInItems) { (it.offset + it.size / 2).toFloat() }
        val itemBelowPointer = blockItems.getOrNull(gapIndex)
        val afterBlockId: String?
        val lineYInItems: Float
        if (itemBelowPointer != null) {
            val indexOfFirstBlockBelow = listItemOf(itemBelowPointer)?.shownBlocks?.first()?.index ?: return null
            val boxesStartingBelow = calloutBoxCountStartingAt(indexOfFirstBlockBelow)
            val isPointerPastTopEdge = pointerYInItems >= itemBelowPointer.offset
            val boxToDropInto = calloutBoxDroppedInto(indexOfFirstBlockBelow, boxesStartingBelow, isPointerPastTopEdge)
            if (boxToDropInto != null) {
                afterBlockId = boxToDropInto.id
                lineYInItems = itemBelowPointer.offset + calloutBoxInsideDropLineOffsetPx
            } else {
                afterBlockId = shownBlocks.getOrNull(indexOfFirstBlockBelow - boxesStartingBelow - 1)?.id
                lineYInItems = itemBelowPointer.offset.toFloat()
            }
        } else {
            val lastBlockItem = blockItems.last()
            afterBlockId = listItemOf(lastBlockItem)?.shownBlocks?.last()?.block?.id
            lineYInItems = (lastBlockItem.offset + lastBlockItem.size).toFloat()
        }
        val line = BlockDropLinePlace.AcrossNote(y = lineYInItems - viewportStartOffset)
        return dropSpotFor(BlockDropTarget.BetweenBlocks(afterBlockId), line)
    }

    /** Gives the innermost of the Callout 2 boxes starting at the shown block when the pointer is past their top edge, or null. */
    private fun calloutBoxDroppedInto(indexInShownBlocks: Int, boxesStartingThere: Int, isPointerPastTopEdge: Boolean): NoteBlock? {
        if (!isPointerPastTopEdge || boxesStartingThere == 0) return null
        return shownBlocks[indexInShownBlocks - 1]
    }

    /** Counts the Callout 2 boxes whose first row is the shown block at this index; nested boxes can share one first row. */
    private fun calloutBoxCountStartingAt(indexInShownBlocks: Int): Int {
        var count = 0
        while (indexInShownBlocks - count - 1 >= 0 && isHiddenCalloutBoxRow(shownBlocks, indexInShownBlocks - count - 1)) count++
        return count
    }

    private fun dropSpotFor(target: BlockDropTarget, line: BlockDropLinePlace?): BlockDropSpot? {
        if (indentationLevelInNoteForDrop(draggedBlockIds, target) == null) return null
        val indentationLevel = indentationLevelForDrop(shownBlocks, draggedBlockIds, target) ?: return null
        return BlockDropSpot(target, indentationLevel, line)
    }

    /** Finds the drop spot over a row: inside the inner row level with the pointer (calling itself once, as inner rows hold no rows), beside a block, or in the nearest column. */
    private fun dropSpotInRowAt(pointer: Offset, rowItem: ColumnRowItem): BlockDropSpot? {
        val columns = measuredColumnsOf(rowItem)
        val innerRowUnderPointer = columns.firstNotNullOfOrNull { it.innerRowAt(pointer) }
        if (innerRowUnderPointer != null) return dropSpotInRowAt(pointer, innerRowUnderPointer)
        val zone = besideZoneInRowAt(pointer, rowItem, columns)
        if (zone != null) {
            val besideSpot = besideDropSpotFor(zone)
            if (besideSpot != null) return besideSpot
        }
        return dropSpotInsideRowAt(pointer, columns)
    }

    /** Turns a beside zone into a drop spot, or null when the blocks can't be dropped there. */
    private fun besideDropSpotFor(zone: BesideZone): BlockDropSpot? {
        val target = BlockDropTarget.BesideBlock(zone.blockId, zone.side)
        val indentationLevel = indentationLevelInNoteForDrop(draggedBlockIds, target) ?: return null
        return BlockDropSpot(target, indentationLevel, zone.line)
    }

    private fun besideZoneOfLoneBlockAt(pointer: Offset, item: SingleBlockItem): BesideZone? {
        val block = blocksOnScreenOf(item.shownBlocks).firstOrNull() ?: return null
        if (pointer.y < block.bounds.top || pointer.y >= block.bounds.bottom) return null
        val edges = besideEdgesOf(block)
        val side = when {
            pointer.x < block.bounds.left -> BlockSide.Left
            edges.isInRightZone(pointer.x) -> BlockSide.Right
            else -> return null
        }
        val line = BlockDropLinePlace.AlongBlockSide(edges.lineXBesideText(side), block.bounds.top, block.bounds.bottom)
        return BesideZone(block.id, side, line)
    }

    /** Finds the beside zone under the pointer: left of the row's first column, or at the right edge of a block in a column. */
    private fun besideZoneInRowAt(pointer: Offset, rowItem: ColumnRowItem, columns: List<MeasuredColumn>): BesideZone? {
        val firstColumn = columns.firstOrNull()?.takeIf { it.id == rowItem.columns.first().id }
        if (firstColumn != null && pointer.x < firstColumn.left) return besideZoneLeftOfRow(firstColumn)
        val (columnIndex, block) = columns.withIndex().firstNotNullOfOrNull { (index, column) ->
            column.loneBlocks.firstOrNull { it.bounds.contains(pointer) }?.let { index to it }
        } ?: return null
        val column = columns[columnIndex]
        val edges = besideEdgesOf(block)
        if (!edges.isInRightZone(pointer.x)) return null
        val columnOnTheRight = columns.getOrNull(columnIndex + 1)
        val lineX = if (columnOnTheRight != null) {
            (column.right + columnOnTheRight.left) / 2
        } else {
            edges.lineXBesideText(BlockSide.Right)
        }
        return BesideZone(block.id, BlockSide.Right, BlockDropLinePlace.AlongBlockSide(lineX, column.top, column.bottom))
    }

    /** Gives the beside zone left of a row, tied to the first block of its first column. */
    private fun besideZoneLeftOfRow(firstColumn: MeasuredColumn): BesideZone? {
        val firstBlock = firstColumn.loneBlocks.firstOrNull() ?: return null
        val lineX = besideEdgesOf(firstBlock).lineXBesideText(BlockSide.Left)
        return BesideZone(firstBlock.id, BlockSide.Left, BlockDropLinePlace.AlongBlockSide(lineX, firstColumn.top, firstColumn.bottom))
    }

    private fun besideEdgesOf(block: BlockOnScreen): BesideEdges = with(density) {
        val textIndent = BlockTextInsetAtNoIndent + BlockIndentStep * block.shownBlock.look.displayedIndentationLevel
        val textLeft = block.bounds.left + textIndent.toPx()
        val textRight = block.bounds.right - BlockTextInsetAtNoIndent.toPx()
        BesideEdges(
            textLeft = textLeft,
            textRight = textRight,
            boxRight = block.bounds.right,
            zoneWidth = minOf((textRight - textLeft) * BesideDropZoneShareOfBlock, BesideDropZoneMostWidth.toPx()),
            lineGapFromText = BesideDropLineGapFromText.toPx()
        )
    }

    /** Finds the drop spot in the column nearest the pointer: into a collapsed block under it, or in a gap. */
    private fun dropSpotInsideRowAt(pointer: Offset, columns: List<MeasuredColumn>): BlockDropSpot? {
        val column = columns.minByOrNull { it.horizontalDistanceTo(pointer.x) } ?: return null
        val collapsedBlockUnderPointer = column.loneBlocks.firstOrNull { block ->
            block.shownBlock.block.hidesItsChildren() && isInMiddleOfBlock(pointer.y, block.bounds.top, block.bounds.height)
        }
        val dropIntoCollapsedBlock = collapsedBlockUnderPointer
            ?.let { block -> dropSpotFor(BlockDropTarget.IntoCollapsedBlock(block.id), line = null) }
        return dropIntoCollapsedBlock ?: dropSpotInColumnAt(pointer.y, column)
    }

    /** Measures the row's columns on screen, each inner row as one piece, leaving out columns with nothing on screen. */
    private fun measuredColumnsOf(rowItem: ColumnRowItem): List<MeasuredColumn> =
        rowItem.columns.mapIndexedNotNull { index, column ->
            val pieces = column.items.mapNotNull { pieceOnScreenOf(it) }
            if (pieces.isEmpty()) null else MeasuredColumn(column.id, rowItem.row.columns[index].baseIndentationLevel, pieces)
        }

    /** Measures one item of a column on screen: a block, or an inner row covering all of its blocks. */
    private fun pieceOnScreenOf(item: EditorListItem): ColumnPiece? {
        val blocks = blocksOnScreenOf(item.shownBlocks)
        if (blocks.isEmpty()) return null
        val bounds = Rect(
            left = blocks.minOf { it.bounds.left },
            top = blocks.minOf { it.bounds.top },
            right = blocks.maxOf { it.bounds.right },
            bottom = blocks.maxOf { it.bounds.bottom }
        )
        val loneBlock = if (item is SingleBlockItem) blocks.first() else null
        return ColumnPiece(item, bounds, loneBlock)
    }

    private fun blocksOnScreenOf(shownBlocks: List<ShownBlock>): List<BlockOnScreen> =
        shownBlocks.mapNotNull { shownBlock -> layoutRegistry.boundsOfBlockInList(shownBlock.block.id)?.let { BlockOnScreen(shownBlock, it) } }

    /** Finds the gap in a column nearest the pointer, an inner row counting as one piece; above a Callout 2's first row, the box's top edge splits it into "above the box" and "first inside the box". */
    private fun dropSpotInColumnAt(pointerY: Float, column: MeasuredColumn): BlockDropSpot? {
        val gapIndex = column.pieces.gapIndexAt(pointerY) { it.bounds.center.y }
        val pieceAbove = column.pieces.getOrNull(gapIndex - 1)
        val pieceBelow = column.pieces.getOrNull(gapIndex)
        var boxToDropInto: NoteBlock? = null
        if (pieceBelow != null) {
            val indexBelow = pieceBelow.firstShownBlock.index
            val isPointerPastTopEdge = pointerY >= pieceBelow.bounds.top
            boxToDropInto = calloutBoxDroppedInto(indexBelow, calloutBoxCountStartingAt(indexBelow), isPointerPastTopEdge)
        }
        val afterBlockId = if (boxToDropInto != null) boxToDropInto.id else pieceAbove?.lastShownBlock?.block?.id
        val lineY = when {
            pieceBelow == null -> column.bottom
            boxToDropInto != null -> pieceBelow.bounds.top + calloutBoxInsideDropLineOffsetPx
            else -> pieceBelow.bounds.top
        }
        val target = BlockDropTarget.IntoColumn(column.id, afterBlockId)
        val indentationLevelInNote = indentationLevelInNoteForDrop(draggedBlockIds, target) ?: return null
        val line = BlockDropLinePlace.AcrossColumn(lineY, column.left, column.right)
        return BlockDropSpot(target, indentationLevel = indentationLevelInNote - column.baseIndentationLevel, line)
    }

    private fun <T> List<T>.gapIndexAt(pointerY: Float, centreYOf: (T) -> Float): Int =
        indexOfFirst { centreYOf(it) > pointerY }.takeIf { it != -1 } ?: size
}
