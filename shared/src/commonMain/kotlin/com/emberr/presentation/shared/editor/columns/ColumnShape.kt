package com.emberr.presentation.shared.editor.columns

import com.emberr.domain.model.ColumnBlock
import com.emberr.domain.model.ColumnsBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.withDeleted
import com.emberr.domain.model.withIndentationLevel
import com.emberr.domain.model.withUpdatedAt

internal const val MAXIMUM_COLUMNS_IN_A_ROW = 8

fun withValidColumnShape(blocks: List<NoteBlock>, now: Long): List<NoteBlock> {
    if (blocks.none { !it.isDeleted && it.isColumnMarker() }) return blocks
    val repair = ColumnShapeRepair(blocks, now)
    repair.repairUntilValid()
    return if (repair.hasChanged) repair.blocks else blocks
}

private fun NoteBlock.isColumnMarker(): Boolean = this is ColumnsBlock || this is ColumnBlock

private class ColumnShapeRepair(originalBlocks: List<NoteBlock>, private val now: Long) {

    val blocks: MutableList<NoteBlock> = originalBlocks.toMutableList()

    private var changeCount = 0

    val hasChanged: Boolean get() = changeCount > 0

    fun repairUntilValid() {
        do {
            val changeCountBeforePass = changeCount
            dissolveRowsInsideColumns()
            removeColumnsOutsideRows()
            moveLooseBlocksIntoColumns()
            removeColumnsPastTheLimit()
            removeEmptyColumns()
            dissolveRowsWithOneColumn()
            removeRowsWithNoColumns()
        } while (changeCount != changeCountBeforePass)
    }

    private fun dissolveRowsInsideColumns() {
        for (index in blocks.indices) {
            if (isLiveRowAt(index) && isInsideAColumn(index)) dissolveRowAt(index)
        }
    }

    private fun removeColumnsOutsideRows() {
        for (index in blocks.indices) {
            val isLiveColumn = !blocks[index].isDeleted && blocks[index] is ColumnBlock
            if (isLiveColumn && !isColumnInARowAt(index)) removeMarkerMovingItsContentsLeft(index)
        }
    }

    private fun moveLooseBlocksIntoColumns() {
        var index = 0
        while (index < blocks.size) {
            if (isLiveRowAt(index)) index = moveLooseBlocksOfRowAt(index)
            index++
        }
    }

    private fun removeColumnsPastTheLimit() {
        for (index in blocks.indices) {
            if (!isLiveRowAt(index)) continue
            columnIndicesOfRowAt(index).drop(MAXIMUM_COLUMNS_IN_A_ROW).forEach { columnIndex -> deleteBlockAt(columnIndex) }
        }
    }

    private fun removeEmptyColumns() {
        for (index in blocks.indices) {
            if (isColumnInARowAt(index) && liveDescendantIndicesOf(index).isEmpty()) deleteBlockAt(index)
        }
    }

    private fun dissolveRowsWithOneColumn() {
        for (index in blocks.indices) {
            if (isLiveRowAt(index) && columnIndicesOfRowAt(index).size == 1) dissolveRowAt(index)
        }
    }

    private fun removeRowsWithNoColumns() {
        for (index in blocks.indices) {
            if (isLiveRowAt(index) && columnIndicesOfRowAt(index).isEmpty()) removeMarkerMovingItsContentsLeft(index)
        }
    }

    private fun moveLooseBlocksOfRowAt(rowIndex: Int): Int {
        var currentRowIndex = rowIndex
        while (true) {
            val directChildIndices = directChildIndicesOf(currentRowIndex)
            val looseBlockIndex = directChildIndices.firstOrNull { blocks[it] !is ColumnBlock } ?: return currentRowIndex
            val columnAboveIndex = directChildIndices.lastOrNull { it < looseBlockIndex && blocks[it] is ColumnBlock }
            if (columnAboveIndex != null) {
                val stepsRight = blocks[columnAboveIndex].indentationLevel + 1 - blocks[looseBlockIndex].indentationLevel
                shiftWithItsContents(looseBlockIndex, stepsRight)
            } else {
                currentRowIndex += moveOutToJustBeforeRow(looseBlockIndex, currentRowIndex)
            }
        }
    }

    private fun moveOutToJustBeforeRow(blockIndex: Int, rowIndex: Int): Int {
        val stepsLeft = blocks[blockIndex].indentationLevel - blocks[rowIndex].indentationLevel
        val movedIndices = listOf(blockIndex) + liveDescendantIndicesOf(blockIndex)
        movedIndices.forEach { index -> shiftBlockAt(index, -stepsLeft) }
        val movedBlocks = movedIndices.map { blocks[it] }
        movedIndices.asReversed().forEach { blocks.removeAt(it) }
        blocks.addAll(rowIndex, movedBlocks)
        return movedBlocks.size
    }

    private fun dissolveRowAt(rowIndex: Int) {
        columnIndicesOfRowAt(rowIndex).forEach { columnIndex -> removeMarkerMovingItsContentsLeft(columnIndex) }
        removeMarkerMovingItsContentsLeft(rowIndex)
    }

    private fun removeMarkerMovingItsContentsLeft(markerIndex: Int) {
        val contentIndices = liveDescendantIndicesOf(markerIndex)
        deleteBlockAt(markerIndex)
        contentIndices.forEach { index -> shiftBlockAt(index, -1) }
    }

    private fun shiftWithItsContents(blockIndex: Int, steps: Int) {
        (listOf(blockIndex) + liveDescendantIndicesOf(blockIndex)).forEach { index -> shiftBlockAt(index, steps) }
    }

    private fun deleteBlockAt(index: Int) {
        blocks[index] = blocks[index].withDeleted(deleted = true, now = now)
        changeCount++
    }

    private fun shiftBlockAt(index: Int, steps: Int) {
        val block = blocks[index]
        blocks[index] = block.withIndentationLevel(block.indentationLevel + steps).withUpdatedAt(now)
        changeCount++
    }

    private fun isLiveRowAt(index: Int): Boolean = !blocks[index].isDeleted && blocks[index] is ColumnsBlock

    private fun isColumnInARowAt(index: Int): Boolean {
        if (blocks[index].isDeleted || blocks[index] !is ColumnBlock) return false
        val parentIndex = parentIndexOf(index) ?: return false
        return blocks[parentIndex] is ColumnsBlock
    }

    private fun isInsideAColumn(index: Int): Boolean =
        generateSequence(parentIndexOf(index)) { parentIndexOf(it) }.any { isColumnInARowAt(it) }

    private fun columnIndicesOfRowAt(rowIndex: Int): List<Int> =
        directChildIndicesOf(rowIndex).filter { blocks[it] is ColumnBlock }

    private fun directChildIndicesOf(parentIndex: Int): List<Int> =
        liveDescendantIndicesOf(parentIndex).filter { parentIndexOf(it) == parentIndex }

    private fun liveDescendantIndicesOf(parentIndex: Int): List<Int> {
        val parentLevel = blocks[parentIndex].indentationLevel
        val descendantIndices = mutableListOf<Int>()
        for (index in parentIndex + 1 until blocks.size) {
            val block = blocks[index]
            if (block.isDeleted) continue
            if (block.indentationLevel <= parentLevel) break
            descendantIndices += index
        }
        return descendantIndices
    }

    private fun parentIndexOf(index: Int): Int? {
        val level = blocks[index].indentationLevel
        return (index - 1 downTo 0).firstOrNull { !blocks[it].isDeleted && blocks[it].indentationLevel < level }
    }
}
