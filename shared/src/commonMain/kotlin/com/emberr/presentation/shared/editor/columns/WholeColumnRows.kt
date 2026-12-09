package com.emberr.presentation.shared.editor.columns

import com.emberr.domain.model.ColumnsBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.columnMarkersAboveEachBlock
import com.emberr.domain.model.hasColumnRows
import com.emberr.domain.model.isColumnMarker
import com.emberr.domain.model.liveDescendantIndicesOf
import com.emberr.domain.model.outermostColumnRowAboveEachBlock
import com.emberr.domain.model.withIndentationLevel

fun List<NoteBlock>.copiedWithWholeColumnRowsKept(copiedBlocks: List<NoteBlock>): List<NoteBlock> {
    if (!hasColumnRows()) return copiedBlocks
    val markersAboveEachBlock = columnMarkersAboveEachBlock()
    val indexOfLiveBlockById = HashMap<String, Int>()
    forEachIndexed { index, block -> if (!block.isDeleted) indexOfLiveBlockById[block.id] = index }
    val wholeRowIds = rowIdsCoveredWhole(copiedBlocks.mapTo(HashSet()) { it.id }, markersAboveEachBlock)
    val keptMarkerIds = wholeRowIds + blocksInsideRows(wholeRowIds, markersAboveEachBlock).filter { it.isColumnMarker() }.map { it.id }
    val addedMarkerIds = HashSet<String>()
    return copiedBlocks.flatMap { block ->
        val markersAbove = indexOfLiveBlockById[block.id]?.let { markersAboveEachBlock[it] }.orEmpty()
        val markersToAddFirst = markersAbove.filter { it.id in keptMarkerIds && addedMarkerIds.add(it.id) }
        (markersToAddFirst + block).map { it.movedLeftPastMarkersLeftOut(markersAbove, keptMarkerIds) }
    }
}

fun List<NoteBlock>.idsWithEachRowBlockReplacedByItsRow(blockIds: Set<String>): Set<String> {
    val rows = outermostColumnRowAboveEachBlock()
    return blockIds.mapTo(HashSet()) { blockId ->
        val index = indexOfFirst { it.id == blockId }
        rows.getOrNull(index)?.id ?: blockId
    }
}

fun List<NoteBlock>.idsWithFullyChosenRowsReplacedByTheirRow(movedBlockIds: Set<String>): Set<String> {
    if (!hasColumnRows()) return movedBlockIds
    val markersAboveEachBlock = columnMarkersAboveEachBlock()
    val wholeRowIds = rowIdsCoveredWhole(idsMovedWithTheirChildren(movedBlockIds), markersAboveEachBlock)
    if (wholeRowIds.isEmpty()) return movedBlockIds
    val idsInsideWholeRows = blocksInsideRows(wholeRowIds, markersAboveEachBlock).mapTo(HashSet()) { it.id }
    return movedBlockIds - idsInsideWholeRows + wholeRowIds
}

private fun List<NoteBlock>.rowIdsCoveredWhole(coveredIds: Set<String>, markersAboveEachBlock: List<List<NoteBlock>>): Set<String> {
    val rowIdsWithACoveredBlock = HashSet<String>()
    val rowIdsWithABlockLeftOut = HashSet<String>()
    forEachIndexed { index, block ->
        if (block.isDeleted || block.isColumnMarker()) return@forEachIndexed
        val rowIdsAbove = markersAboveEachBlock[index].filterIsInstance<ColumnsBlock>().map { it.id }
        if (block.id in coveredIds) rowIdsWithACoveredBlock += rowIdsAbove else rowIdsWithABlockLeftOut += rowIdsAbove
    }
    return rowIdsWithACoveredBlock - rowIdsWithABlockLeftOut
}

private fun List<NoteBlock>.blocksInsideRows(rowIds: Set<String>, markersAboveEachBlock: List<List<NoteBlock>>): List<NoteBlock> =
    filterIndexed { index, _ -> markersAboveEachBlock[index].any { it.id in rowIds } }

private fun List<NoteBlock>.idsMovedWithTheirChildren(movedBlockIds: Set<String>): Set<String> {
    val idsMoved = HashSet<String>()
    var index = 0
    while (index < size) {
        val block = this[index]
        if (block.isDeleted || block.id !in movedBlockIds) {
            index++
            continue
        }
        val liveChildIndices = liveDescendantIndicesOf(index)
        idsMoved += block.id
        liveChildIndices.mapTo(idsMoved) { this[it].id }
        index = (liveChildIndices.lastOrNull() ?: index) + 1
    }
    return idsMoved
}

private fun NoteBlock.movedLeftPastMarkersLeftOut(markersAbove: List<NoteBlock>, keptMarkerIds: Set<String>): NoteBlock {
    val markersAboveThisBlock = markersAbove.takeWhile { it.id != id }
    val stepsLeft = markersAboveThisBlock.count { it.id !in keptMarkerIds }
    return if (stepsLeft == 0) this else withIndentationLevel(indentationLevel - stepsLeft)
}
