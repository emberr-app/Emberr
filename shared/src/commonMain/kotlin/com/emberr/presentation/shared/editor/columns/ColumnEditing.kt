package com.emberr.presentation.shared.editor.columns

import com.emberr.domain.model.ColumnBlock
import com.emberr.domain.model.ColumnsBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.TextBlock
import com.emberr.domain.model.withPin

fun lowestIndentationLevelFor(blocks: List<NoteBlock>, blockId: String): Int {
    val column = columnHoldingBlock(blocks, blockId) ?: return 0
    return column.indentationLevel + 1
}

fun isInsideAColumn(blocks: List<NoteBlock>, blockId: String): Boolean = columnHoldingBlock(blocks, blockId) != null

private fun columnHoldingBlock(blocks: List<NoteBlock>, blockId: String): ColumnBlock? {
    val blockIndex = blocks.indexOfFirst { it.id == blockId && !it.isDeleted }
    if (blockIndex == -1) return null
    return indexOfColumnHolding(blockIndex, blocks)?.let { blocks[it] as? ColumnBlock }
}

internal fun indexOfColumnHolding(blockIndex: Int, blocks: List<NoteBlock>): Int? =
    indexOfColumnHoldingPlace(blockIndex, blocks[blockIndex].indentationLevel, blocks)

internal fun indexOfColumnHoldingPlace(placeIndex: Int, indentationLevel: Int, blocks: List<NoteBlock>): Int? {
    var levelOfCurrentBlock = indentationLevel
    for (index in placeIndex - 1 downTo 0) {
        if (levelOfCurrentBlock == 0) return null
        val blockAbove = blocks[index]
        if (blockAbove.isDeleted || blockAbove.indentationLevel >= levelOfCurrentBlock) continue
        if (blockAbove is ColumnBlock) return index
        levelOfCurrentBlock = blockAbove.indentationLevel
    }
    return null
}

fun List<NoteBlock>.withBlocksPinnedLikeTheirColumnRow(now: Long): List<NoteBlock> {
    if (none { it is ColumnsBlock && !it.isDeleted }) return this
    val rows = outermostColumnRowAboveEachBlock()
    return mapIndexed { index, block ->
        val row = rows[index]
        if (row != null && block.isPinned != row.isPinned) block.withPin(row.isPinned, now) else block
    }
}

fun List<NoteBlock>.idsWithBlocksInARowSwappedForTheirRow(blockIds: Set<String>): Set<String> {
    val rows = outermostColumnRowAboveEachBlock()
    return blockIds.mapTo(HashSet()) { blockId ->
        val index = indexOfFirst { it.id == blockId }
        rows.getOrNull(index)?.id ?: blockId
    }
}

private fun List<NoteBlock>.outermostColumnRowAboveEachBlock(): List<NoteBlock?> {
    var openRow: NoteBlock? = null
    val rowAboveEachBlock = mutableListOf<NoteBlock?>()
    for (block in this) {
        if (block.isDeleted) {
            rowAboveEachBlock += null
            continue
        }
        val rowStillOpen = openRow?.takeIf { block.indentationLevel > it.indentationLevel }
        rowAboveEachBlock += rowStillOpen
        openRow = rowStillOpen ?: block.takeIf { it is ColumnsBlock }
    }
    return rowAboveEachBlock
}

class NewColumnRow(val blocks: List<NoteBlock>, val firstEmptyLineId: String)

fun newColumnRow(
    columnCount: Int,
    indentationLevel: Int,
    isPinned: Boolean,
    now: Long,
    newBlockId: () -> String
): NewColumnRow {
    val rowMarker = ColumnsBlock(id = newBlockId(), indentationLevel = indentationLevel, isPinned = isPinned, updatedAt = now)
    val columns = List(columnCount) {
        listOf(
            ColumnBlock(id = newBlockId(), indentationLevel = indentationLevel + 1, isPinned = isPinned, updatedAt = now),
            TextBlock(id = newBlockId(), text = "", indentationLevel = indentationLevel + 2, isPinned = isPinned, updatedAt = now)
        )
    }
    return NewColumnRow(
        blocks = listOf(rowMarker) + columns.flatten(),
        firstEmptyLineId = columns.first().last().id
    )
}
