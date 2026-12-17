// Puts blocks inside new Callout 2 boxes.
package com.emberr.domain.model

/** The icon a new Callout 2 box starts with. */
const val DEFAULT_CALLOUT_BOX_ICON = "💡"

/** Puts each chosen block that is not inside another chosen block, with everything inside it, into its own new Callout 2 box. */
internal fun List<NoteBlock>.withBlocksWrappedInCalloutBoxes(chosenIds: Set<String>, newBoxId: () -> String, now: Long): List<NoteBlock> {
    var wrappedBlocks = this
    for (index in indices.reversed()) {
        val block = this[index]
        val canBeWrapped = block.id in chosenIds && !block.isDeleted && block !is CalloutBoxBlock
        if (canBeWrapped && !hasChosenParent(index, chosenIds)) {
            wrappedBlocks = wrappedBlocks.withBlockWrappedInCalloutBox(index, newBoxId(), now)
        }
    }
    return wrappedBlocks
}

/** Whether any block this block sits inside is also chosen. */
private fun List<NoteBlock>.hasChosenParent(index: Int, chosenIds: Set<String>): Boolean {
    var parentIndex = parentIndexOf(index)
    while (parentIndex != null) {
        if (this[parentIndex].id in chosenIds) return true
        parentIndex = parentIndexOf(parentIndex)
    }
    return false
}

/** Adds a Callout 2 box where the block at the index sits and moves the block and everything inside it one step in, under the box. */
private fun List<NoteBlock>.withBlockWrappedInCalloutBox(index: Int, boxId: String, now: Long): List<NoteBlock> {
    val block = this[index]
    val wrappedBlocks = toMutableList()
    for (insideIndex in index..descendantIndexRangeOf(index).last) {
        val insideBlock = this[insideIndex]
        if (insideBlock.isDeleted) continue
        wrappedBlocks[insideIndex] = insideBlock.withIndentationLevel(insideBlock.indentationLevel + 1).withUpdatedAt(now)
    }
    val box = CalloutBoxBlock(
        id = boxId,
        icon = DEFAULT_CALLOUT_BOX_ICON,
        indentationLevel = block.indentationLevel,
        isPinned = block.isPinned,
        updatedAt = now
    )
    wrappedBlocks.add(index, box)
    return wrappedBlocks
}
