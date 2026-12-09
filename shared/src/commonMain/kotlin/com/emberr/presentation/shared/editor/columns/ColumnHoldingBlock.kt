package com.emberr.presentation.shared.editor.columns

import com.emberr.domain.model.ColumnBlock
import com.emberr.domain.model.NoteBlock

fun List<NoteBlock>.lowestIndentationLevelFor(blockId: String): Int {
    val columnIndex = indexOfColumnHoldingBlock(blockId) ?: return 0
    return this[columnIndex].indentationLevel + 1
}

fun List<NoteBlock>.isInsideAColumn(blockId: String): Boolean = indexOfColumnHoldingBlock(blockId) != null

private fun List<NoteBlock>.indexOfColumnHoldingBlock(blockId: String): Int? {
    val blockIndex = indexOfFirst { it.id == blockId && !it.isDeleted }
    if (blockIndex == -1) return null
    return indexOfColumnHolding(blockIndex)
}

internal fun List<NoteBlock>.indexOfColumnHolding(blockIndex: Int): Int? =
    indexOfColumnHoldingPlace(blockIndex, this[blockIndex].indentationLevel)

internal fun List<NoteBlock>.indexOfColumnHoldingPlace(placeIndex: Int, indentationLevel: Int): Int? {
    var levelOfCurrentBlock = indentationLevel
    for (index in placeIndex - 1 downTo 0) {
        if (levelOfCurrentBlock == 0) return null
        val blockAbove = this[index]
        if (blockAbove.isDeleted || blockAbove.indentationLevel >= levelOfCurrentBlock) continue
        if (blockAbove is ColumnBlock) return index
        levelOfCurrentBlock = blockAbove.indentationLevel
    }
    return null
}
