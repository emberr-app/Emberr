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

internal fun List<NoteBlock>.idsWithEverythingInside(ids: Set<String>): Set<String> {
    val idsWithInsides = ids.toHashSet()
    forEachIndexed { index, block ->
        if (block.id !in ids || block.isDeleted) return@forEachIndexed
        liveDescendantIndicesOf(index).forEach { descendantIndex -> idsWithInsides += this[descendantIndex].id }
    }
    return idsWithInsides
}

internal fun List<NoteBlock>.withIndentationShiftedWithEverythingInside(
    chosenIds: Set<String>,
    increment: Boolean,
    lowestIndentationLevelFor: (blockId: String) -> Int,
    now: Long
): List<NoteBlock> {
    val shiftedBlocks = toMutableList()
    var index = 0
    while (index < size) {
        val block = this[index]
        if (block.id !in chosenIds || block.isDeleted) {
            index++
            continue
        }
        val shift = newIndentationLevel(block, increment, lowestIndentationLevelFor(block.id)) - block.indentationLevel
        val lastIndexInside = descendantIndexRangeOf(index).last
        if (shift != 0) {
            for (shiftedIndex in index..lastIndexInside) {
                val shiftedBlock = this[shiftedIndex]
                if (shiftedBlock.isDeleted) continue
                shiftedBlocks[shiftedIndex] = shiftedBlock.withIndentationLevel(shiftedBlock.indentationLevel + shift).withUpdatedAt(now)
            }
        }
        index = lastIndexInside + 1
    }
    return shiftedBlocks
}

private fun newIndentationLevel(block: NoteBlock, increment: Boolean, lowestLevel: Int): Int =
    if (increment) block.indentationLevel + 1 else maxOf(lowestLevel, block.indentationLevel - 1)
