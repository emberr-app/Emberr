package com.emberr.presentation.shared.editor.move

import com.emberr.domain.model.CalloutBlock
import com.emberr.domain.model.ColumnBlock
import com.emberr.domain.model.ColumnsBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.PersonDetailBlock
import com.emberr.domain.model.TextBlock
import com.emberr.domain.model.ToggleBlock
import com.emberr.domain.model.withIndentationLevel
import com.emberr.domain.model.withUpdatedAt

sealed interface BlockDropTarget {
    data class BetweenBlocks(val afterBlockId: String?) : BlockDropTarget
    data class IntoCollapsedBlock(val blockId: String) : BlockDropTarget
}

fun idsOfBlocksMovedTogether(blocks: List<NoteBlock>, draggedBlockIds: Set<String>): Set<String> =
    groupsOfMovedBlocks(blocks, draggedBlockIds).flatten().mapTo(HashSet()) { it.id }

fun indentationLevelForDrop(
    blocks: List<NoteBlock>,
    draggedBlockIds: Set<String>,
    target: BlockDropTarget
): Int? = dropPlanFor(blocks, draggedBlockIds, target)?.indentationLevel

fun blocksAfterDrop(
    blocks: List<NoteBlock>,
    draggedBlockIds: Set<String>,
    target: BlockDropTarget,
    now: Long
): List<NoteBlock> {
    val plan = dropPlanFor(blocks, draggedBlockIds, target) ?: return blocks
    val blocksBeforeDrop = plan.blocksLeftBehind.subList(0, plan.insertIndex)
    val blocksAfterDropSpot = plan.blocksLeftBehind.subList(plan.insertIndex, plan.blocksLeftBehind.size)
    val droppedBlocks = plan.movedGroups.flatMap { group -> group.withFirstBlockAt(plan.indentationLevel, now) }
    val newBlocks = blocksBeforeDrop + droppedBlocks + blocksAfterDropSpot
    return if (newBlocks == blocks) blocks else newBlocks
}

fun dropTargetForMovingOneStep(
    blocks: List<NoteBlock>,
    blockIds: Set<String>,
    direction: BlockMoveDirection
): BlockDropTarget? {
    val movedBlockIds = idsOfBlocksMovedTogether(blocks, blockIds)
    val shownBlocks = blocksShownInEditor(blocks)
    val indexOfFirstMovedBlock = shownBlocks.indexOfFirst { it.id in movedBlockIds }.takeIf { it != -1 } ?: return null
    val indexOfLastMovedBlock = shownBlocks.indexOfLast { it.id in movedBlockIds }
    return when (direction) {
        BlockMoveDirection.Up -> {
            if (indexOfFirstMovedBlock == 0) return null
            BlockDropTarget.BetweenBlocks(afterBlockId = shownBlocks.getOrNull(indexOfFirstMovedBlock - 2)?.id)
        }
        BlockMoveDirection.Down -> {
            val blockBelow = shownBlocks.getOrNull(indexOfLastMovedBlock + 1) ?: return null
            val isTrailingEmptyLine = blockBelow === shownBlocks.last() && blockBelow is TextBlock && blockBelow.text.isEmpty()
            if (isTrailingEmptyLine) return null
            BlockDropTarget.BetweenBlocks(afterBlockId = blockBelow.id)
        }
    }
}

private fun blocksShownInEditor(blocks: List<NoteBlock>): List<NoteBlock> {
    val shownBlocks = mutableListOf<NoteBlock>()
    var index = 0
    while (index < blocks.size) {
        val block = blocks[index]
        if (block.isShownInEditor()) {
            shownBlocks += block
            index += 1 + hiddenChildrenCountOf(index, blocks)
        } else {
            index++
        }
    }
    return shownBlocks
}

internal fun NoteBlock.hidesItsChildren(): Boolean =
    (this is ToggleBlock && !isExpanded) || (this is CalloutBlock && !showsBody)

private class DropPlan(
    val blocksLeftBehind: List<NoteBlock>,
    val movedGroups: List<List<NoteBlock>>,
    val insertIndex: Int,
    val indentationLevel: Int
)

private class DropPlace(val insertIndex: Int, val indentationLevel: Int)

private fun dropPlanFor(
    blocks: List<NoteBlock>,
    draggedBlockIds: Set<String>,
    target: BlockDropTarget
): DropPlan? {
    val movedGroups = groupsOfMovedBlocks(blocks, draggedBlockIds)
    if (movedGroups.isEmpty()) return null
    val movedBlockIds = movedGroups.flatten().mapTo(HashSet()) { it.id }
    val blocksLeftBehind = blocks.filter { it.id !in movedBlockIds }
    val place = when (target) {
        is BlockDropTarget.BetweenBlocks -> placeBetweenBlocks(target.afterBlockId, movedBlockIds, blocks, blocksLeftBehind)
        is BlockDropTarget.IntoCollapsedBlock -> placeInsideCollapsedBlock(target.blockId, movedBlockIds, blocksLeftBehind)
    } ?: return null
    return DropPlan(blocksLeftBehind, movedGroups, place.insertIndex, place.indentationLevel)
}

private fun placeBetweenBlocks(
    afterBlockId: String?,
    movedBlockIds: Set<String>,
    blocks: List<NoteBlock>,
    blocksLeftBehind: List<NoteBlock>
): DropPlace? {
    if (afterBlockId in movedBlockIds) return null
    val indexBelowBeforeMove = indexRightBelow(afterBlockId, blocks) ?: return null
    val isRightAboveMovedBlocks = firstShownBlockFrom(indexBelowBeforeMove, blocks)?.id in movedBlockIds

    val insertIndex = indexRightBelow(afterBlockId, blocksLeftBehind) ?: return null
    val blockAbove = blocksLeftBehind.firstOrNull { it.id == afterBlockId }
    if (blockAbove != null && blockAbove.isOpenToggleOrCallout()) {
        return DropPlace(insertIndex, indentationLevel = blockAbove.indentationLevel + 1)
    }
    if (isRightAboveMovedBlocks) return null
    val rowBelow = blocksLeftBehind.drop(insertIndex).firstOrNull { !it.isDeleted } as? ColumnsBlock
    if (rowBelow != null) return DropPlace(insertIndex, indentationLevel = rowBelow.indentationLevel)
    val blockBelow = firstShownBlockFrom(insertIndex, blocksLeftBehind)
    return DropPlace(insertIndex, indentationLevel = blockBelow?.indentationLevel ?: 0)
}

private fun placeInsideCollapsedBlock(blockId: String, movedBlockIds: Set<String>, blocksLeftBehind: List<NoteBlock>): DropPlace? {
    if (blockId in movedBlockIds) return null
    val indexOfCollapsedBlock = blocksLeftBehind.indexOfFirst { it.id == blockId }.takeIf { it != -1 } ?: return null
    val collapsedBlock = blocksLeftBehind[indexOfCollapsedBlock]
    if (!collapsedBlock.hidesItsChildren()) return null
    val insertIndex = indexOfCollapsedBlock + 1 + childrenOfBlockAt(indexOfCollapsedBlock, blocksLeftBehind).size
    return DropPlace(insertIndex, indentationLevel = collapsedBlock.indentationLevel + 1)
}

private fun groupsOfMovedBlocks(blocks: List<NoteBlock>, draggedBlockIds: Set<String>): List<List<NoteBlock>> {
    val groups = mutableListOf<List<NoteBlock>>()
    var index = 0
    while (index < blocks.size) {
        if (blocks[index].id in draggedBlockIds) {
            val group = listOf(blocks[index]) + childrenOfBlockAt(index, blocks)
            groups += group
            index += group.size
        } else {
            index++
        }
    }
    return groups
}

private fun childrenOfBlockAt(parentIndex: Int, blocks: List<NoteBlock>): List<NoteBlock> {
    val parentLevel = blocks[parentIndex].indentationLevel
    return blocks.drop(parentIndex + 1)
        .takeWhile { it.isDeleted || it.indentationLevel > parentLevel }
        .dropLastWhile { it.isDeleted }
}

private fun indexRightBelow(afterBlockId: String?, blocks: List<NoteBlock>): Int? {
    if (afterBlockId == null) return 0
    val indexOfBlockAbove = blocks.indexOfFirst { it.id == afterBlockId }.takeIf { it != -1 } ?: return null
    return indexOfBlockAbove + 1 + hiddenChildrenCountOf(indexOfBlockAbove, blocks)
}

private fun firstShownBlockFrom(index: Int, blocks: List<NoteBlock>): NoteBlock? =
    blocks.drop(index).firstOrNull { it.isShownInEditor() }

private fun hiddenChildrenCountOf(parentIndex: Int, blocks: List<NoteBlock>): Int =
    if (blocks[parentIndex].hidesItsChildren()) childrenOfBlockAt(parentIndex, blocks).size else 0

private fun NoteBlock.isOpenToggleOrCallout(): Boolean =
    (this is ToggleBlock && isExpanded) || (this is CalloutBlock && showsBody)

private fun NoteBlock.isShownInEditor(): Boolean =
    !isDeleted && this !is PersonDetailBlock && this !is ColumnsBlock && this !is ColumnBlock

private fun List<NoteBlock>.withFirstBlockAt(indentationLevel: Int, now: Long): List<NoteBlock> {
    val shift = indentationLevel - first().indentationLevel
    if (shift == 0) return this
    return map { it.withIndentationLevel(it.indentationLevel + shift).withUpdatedAt(now) }
}
