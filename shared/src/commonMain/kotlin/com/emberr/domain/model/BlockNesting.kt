package com.emberr.domain.model

internal fun List<NoteBlock>.parentIndexOf(index: Int): Int? {
    val level = this[index].indentationLevel
    return (index - 1 downTo 0).firstOrNull { !this[it].isDeleted && this[it].indentationLevel < level }
}

internal fun List<NoteBlock>.descendantIndexRangeOf(parentIndex: Int): IntRange {
    val parentLevel = this[parentIndex].indentationLevel
    var lastDescendantIndex = parentIndex
    for (index in parentIndex + 1 until size) {
        val block = this[index]
        if (block.isDeleted) continue
        if (block.indentationLevel <= parentLevel) break
        lastDescendantIndex = index
    }
    return parentIndex + 1..lastDescendantIndex
}

internal fun List<NoteBlock>.liveDescendantIndicesOf(parentIndex: Int): List<Int> =
    descendantIndexRangeOf(parentIndex).filter { !this[it].isDeleted }
