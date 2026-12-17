// Finds the column a block or a place sits in, and the lowest indent a block in it may have.
package com.emberr.presentation.shared.editor.columns

import com.emberr.domain.model.ColumnBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.liveAncestorIndicesOfPlace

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

/** Finds the nearest column around a place at this index and indentation level, or null when it sits on the page. */
internal fun List<NoteBlock>.indexOfColumnHoldingPlace(placeIndex: Int, indentationLevel: Int): Int? =
    liveAncestorIndicesOfPlace(placeIndex, indentationLevel).firstOrNull { this[it] is ColumnBlock }
