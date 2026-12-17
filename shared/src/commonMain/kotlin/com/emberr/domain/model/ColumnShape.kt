// Repairs the shape of column rows after every edit, load and merge, without losing any text.
package com.emberr.domain.model

fun withValidColumnShape(blocks: List<NoteBlock>, now: Long): List<NoteBlock> {
    if (blocks.none { !it.isDeleted && it.isColumnMarker() }) return blocks
    val repair = ColumnShapeRepair(blocks, now)
    repair.repairUntilValid()
    return if (repair.hasChanged) repair.blocks else blocks
}

internal fun List<NoteBlock>.columnIndicesOfRowAt(rowIndex: Int): List<Int> =
    directChildIndicesOf(rowIndex).filter { this[it] is ColumnBlock }

private fun List<NoteBlock>.directChildIndicesOf(parentIndex: Int): List<Int> =
    liveDescendantIndicesOf(parentIndex).filter { parentIndexOf(it) == parentIndex }

private class ColumnShapeRepair(originalBlocks: List<NoteBlock>, private val now: Long) {

    val blocks: MutableList<NoteBlock> = originalBlocks.toMutableList()

    private var changeCount = 0

    val hasChanged: Boolean get() = changeCount > 0

    fun repairUntilValid() {
        do {
            val changeCountBeforePass = changeCount
            dissolveRowsWhereNoRowMaySit()
            removeColumnsOutsideRows()
            moveLooseBlocksIntoColumns()
            removeColumnsPastTheLimit()
            removeEmptyColumns()
            dissolveRowsWithOneColumn()
            removeRowsWithNoColumns()
        } while (changeCount != changeCountBeforePass)
    }

    /** Turns rows that sit where a row may not into plain blocks; a row inside a Callout 2 box in a column stays. */
    private fun dissolveRowsWhereNoRowMaySit() {
        for (index in blocks.indices) {
            if (isLiveRowAt(index) && blocks.rowPlaceOf(index) == RowPlace.NotAllowed) dissolveRowAt(index)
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

    /** Removes the columns past the limit for where the row sits, so their blocks join the last column kept. */
    private fun removeColumnsPastTheLimit() {
        for (index in blocks.indices) {
            if (!isLiveRowAt(index)) continue
            val maximumColumns = blocks.maximumColumnsOfRowAt(index) ?: continue
            blocks.columnIndicesOfRowAt(index).drop(maximumColumns).forEach { columnIndex -> deleteBlockAt(columnIndex) }
        }
    }

    private fun removeEmptyColumns() {
        for (index in blocks.indices) {
            if (isColumnInARowAt(index) && blocks.liveDescendantIndicesOf(index).isEmpty()) deleteBlockAt(index)
        }
    }

    private fun dissolveRowsWithOneColumn() {
        for (index in blocks.indices) {
            if (isLiveRowAt(index) && blocks.columnIndicesOfRowAt(index).size == 1) dissolveRowAt(index)
        }
    }

    private fun removeRowsWithNoColumns() {
        for (index in blocks.indices) {
            if (isLiveRowAt(index) && blocks.columnIndicesOfRowAt(index).isEmpty()) removeMarkerMovingItsContentsLeft(index)
        }
    }

    private fun moveLooseBlocksOfRowAt(rowIndex: Int): Int {
        var currentRowIndex = rowIndex
        while (true) {
            val directChildIndices = blocks.directChildIndicesOf(currentRowIndex)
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
        val movedIndices = listOf(blockIndex) + blocks.liveDescendantIndicesOf(blockIndex)
        movedIndices.forEach { index -> shiftBlockAt(index, -stepsLeft) }
        val movedBlocks = movedIndices.map { blocks[it] }
        movedIndices.asReversed().forEach { blocks.removeAt(it) }
        blocks.addAll(rowIndex, movedBlocks)
        return movedBlocks.size
    }

    private fun dissolveRowAt(rowIndex: Int) {
        blocks.columnIndicesOfRowAt(rowIndex).forEach { columnIndex -> removeMarkerMovingItsContentsLeft(columnIndex) }
        removeMarkerMovingItsContentsLeft(rowIndex)
    }

    private fun removeMarkerMovingItsContentsLeft(markerIndex: Int) {
        val contentIndices = blocks.liveDescendantIndicesOf(markerIndex)
        deleteBlockAt(markerIndex)
        contentIndices.forEach { index -> shiftBlockAt(index, -1) }
    }

    private fun shiftWithItsContents(blockIndex: Int, steps: Int) {
        (listOf(blockIndex) + blocks.liveDescendantIndicesOf(blockIndex)).forEach { index -> shiftBlockAt(index, steps) }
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
        val parentIndex = blocks.parentIndexOf(index) ?: return false
        return blocks[parentIndex] is ColumnsBlock
    }
}
