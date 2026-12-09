package com.emberr.domain.model

fun NoteBlock.isColumnMarker(): Boolean = this is ColumnsBlock || this is ColumnBlock

fun List<NoteBlock>.hasColumnRows(): Boolean = any { it is ColumnsBlock && !it.isDeleted }

fun List<NoteBlock>.columnMarkersAboveEachBlock(): List<List<NoteBlock>> {
    val openMarkers = mutableListOf<NoteBlock>()
    return map { block ->
        if (block.isDeleted) return@map emptyList()
        openMarkers.removeAll { it.indentationLevel >= block.indentationLevel }
        val markersAbove = openMarkers.toList()
        if (block.isColumnMarker()) openMarkers += block
        markersAbove
    }
}

fun List<NoteBlock>.outermostColumnRowAboveEachBlock(): List<NoteBlock?> =
    columnMarkersAboveEachBlock().map { markers -> markers.firstOrNull { it is ColumnsBlock } }

fun List<NoteBlock>.withColumnRowsStacked(): List<NoteBlock> {
    if (none { it.isColumnMarker() }) return this
    val markersAboveEachBlock = columnMarkersAboveEachBlock()
    return mapIndexedNotNull { index, block ->
        if (block.isColumnMarker()) null
        else block.withIndentationLevel(block.indentationLevel - markersAboveEachBlock[index].size)
    }
}
