// Finds the block a Callout 2 shows beside its icon and the id a top-row block is selected under, and moves top rows out of their box.
package com.emberr.domain.model

/** Gives the block shown beside a Callout 2's icon, going into boxes that start with another box, or null when the box is empty. */
internal fun List<NoteBlock>.topRowBlockIdOfCalloutBox(boxId: String): String? {
    var index = indexOfFirst { it.id == boxId && !it.isDeleted }
    if (index == -1 || this[index] !is CalloutBoxBlock) return null
    while (this[index] is CalloutBoxBlock) {
        index = firstLiveIndexInside(index) ?: return null
    }
    return this[index].id
}

/** Gives the id a block is selected under: the outermost Callout 2 whose top row it is, or the block's own id. */
internal fun List<NoteBlock>.selectionIdOfBlock(blockId: String): String {
    var index = indexOfFirst { it.id == blockId && !it.isDeleted }
    if (index == -1) return blockId
    var selectionId = blockId
    var indexAbove = previousLiveIndex(index)
    while (indexAbove != null && isCalloutBoxAround(indexAbove, index)) {
        selectionId = this[indexAbove].id
        index = indexAbove
        indexAbove = previousLiveIndex(index)
    }
    return selectionId
}

/** Gives the Callout 2 that holds this block as its very first block, the innermost one when boxes are nested, or null. */
internal fun List<NoteBlock>.calloutBoxRightAbove(blockId: String): CalloutBoxBlock? {
    val index = indexOfFirst { it.id == blockId && !it.isDeleted }
    if (index == -1) return null
    val indexAbove = previousLiveIndex(index) ?: return null
    if (!isCalloutBoxAround(indexAbove, index)) return null
    return this[indexAbove] as CalloutBoxBlock
}

/** Moves each chosen top-row block that one outdent would take out of its Callout 2 to just above the box, with everything inside it. */
internal fun List<NoteBlock>.withTopRowsLeavingCalloutBoxesMovedAbove(chosenIds: Set<String>): List<NoteBlock> {
    var blocks = this
    val chosenIdsTopToBottom = filter { it.id in chosenIds }.map { it.id }
    for (chosenId in chosenIdsTopToBottom) {
        val box = blocks.calloutBoxRightAbove(chosenId) ?: continue
        val rowIndex = blocks.indexOfFirst { it.id == chosenId && !it.isDeleted }
        val leavesBox = blocks[rowIndex].indentationLevel - 1 <= box.indentationLevel
        if (!leavesBox) continue
        val boxIndex = blocks.indexOfFirst { it.id == box.id }
        val lastIndexInside = blocks.descendantIndexRangeOf(rowIndex).last
        val blocksAboveBox = blocks.take(boxIndex)
        val movedBlocks = blocks.subList(rowIndex, lastIndexInside + 1)
        val boxUntilRow = blocks.subList(boxIndex, rowIndex)
        val blocksBelowMoved = blocks.drop(lastIndexInside + 1)
        blocks = blocksAboveBox + movedBlocks + boxUntilRow + blocksBelowMoved
    }
    return blocks
}

/** Whether the block at boxIndex is a Callout 2 that holds the block at insideIndex. */
private fun List<NoteBlock>.isCalloutBoxAround(boxIndex: Int, insideIndex: Int): Boolean =
    this[boxIndex] is CalloutBoxBlock && this[boxIndex].indentationLevel < this[insideIndex].indentationLevel

/** Gives the first block that is not deleted inside the block at parentIndex, or null when nothing is inside it. */
private fun List<NoteBlock>.firstLiveIndexInside(parentIndex: Int): Int? {
    val index = (parentIndex + 1 until size).firstOrNull { !this[it].isDeleted } ?: return null
    return if (this[index].indentationLevel > this[parentIndex].indentationLevel) index else null
}

/** Gives the nearest block above that is not deleted. */
private fun List<NoteBlock>.previousLiveIndex(index: Int): Int? = (index - 1 downTo 0).firstOrNull { !this[it].isDeleted }
