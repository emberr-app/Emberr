// Decides where a row of columns may sit: on the page, or once more inside a Callout 2 box in a column.
package com.emberr.domain.model

internal const val MAXIMUM_COLUMNS_IN_A_ROW = 8
internal const val MAXIMUM_COLUMNS_IN_AN_INNER_ROW = 3

/** Where a row of columns sits, which decides whether it may stay there. */
internal enum class RowPlace { OnThePage, InsideABoxInAColumn, NotAllowed }

/** Finds where a row starting at this index and indentation level would sit, from the blocks around that place. */
internal fun List<NoteBlock>.rowPlaceAt(placeIndex: Int, indentationLevel: Int): RowPlace {
    val blocksAround = liveAncestorIndicesOfPlace(placeIndex, indentationLevel).map { this[it] }
    val columnPositions = blocksAround.indices.filter { position -> blocksAround.isColumnOfARowAt(position) }
    val nearestColumnPosition = columnPositions.firstOrNull() ?: return RowPlace.OnThePage
    val sitsInABoxInsideThatColumn = blocksAround.subList(0, nearestColumnPosition).any { it is CalloutBoxBlock }
    val thatColumnIsOnThePage = columnPositions.size == 1
    if (sitsInABoxInsideThatColumn && thatColumnIsOnThePage) return RowPlace.InsideABoxInAColumn
    return RowPlace.NotAllowed
}

/** Finds where the row at this index sits. */
internal fun List<NoteBlock>.rowPlaceOf(rowIndex: Int): RowPlace = rowPlaceAt(rowIndex, this[rowIndex].indentationLevel)

/** How many columns the row at this index may keep, or null when the row may not sit where it is. */
internal fun List<NoteBlock>.maximumColumnsOfRowAt(rowIndex: Int): Int? =
    maximumColumnsOfRowPlacedAt(rowIndex, this[rowIndex].indentationLevel)

/** How many columns a row starting at this index and indentation level may have, or null when no row may go there. */
internal fun List<NoteBlock>.maximumColumnsOfRowPlacedAt(placeIndex: Int, indentationLevel: Int): Int? = when (rowPlaceAt(placeIndex, indentationLevel)) {
    RowPlace.OnThePage -> MAXIMUM_COLUMNS_IN_A_ROW
    RowPlace.InsideABoxInAColumn -> MAXIMUM_COLUMNS_IN_AN_INNER_ROW
    RowPlace.NotAllowed -> null
}

/** Lists the indices of the live blocks a place sits inside, nearest first. */
internal fun List<NoteBlock>.liveAncestorIndicesOfPlace(placeIndex: Int, indentationLevel: Int): List<Int> {
    val ancestorIndices = mutableListOf<Int>()
    var levelOfCurrentBlock = indentationLevel
    for (index in placeIndex - 1 downTo 0) {
        if (levelOfCurrentBlock == 0) break
        val blockAbove = this[index]
        if (blockAbove.isDeleted || blockAbove.indentationLevel >= levelOfCurrentBlock) continue
        ancestorIndices += index
        levelOfCurrentBlock = blockAbove.indentationLevel
    }
    return ancestorIndices
}

/** Whether the block at this position is a column that sits directly in a row, so a stray column left by a merge doesn't count. */
private fun List<NoteBlock>.isColumnOfARowAt(position: Int): Boolean =
    this[position] is ColumnBlock && getOrNull(position + 1) is ColumnsBlock
