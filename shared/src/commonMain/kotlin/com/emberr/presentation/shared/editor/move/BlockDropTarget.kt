package com.emberr.presentation.shared.editor.move

import com.emberr.domain.model.CalloutBlock
import com.emberr.domain.model.ColumnBlock
import com.emberr.domain.model.ColumnsBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.PersonDetailBlock
import com.emberr.domain.model.TextBlock
import com.emberr.domain.model.ToggleBlock
import com.emberr.domain.model.columnMarkersAboveEachBlock
import com.emberr.domain.model.withIndentationLevel
import com.emberr.domain.model.withUpdatedAt
import com.emberr.presentation.shared.editor.columns.MAXIMUM_COLUMNS_IN_A_ROW
import com.emberr.presentation.shared.editor.columns.indexOfColumnHolding
import com.emberr.presentation.shared.editor.columns.indexOfColumnHoldingPlace
import com.emberr.presentation.shared.editor.columns.widthSharesWithNewColumn
import java.util.UUID

sealed interface BlockDropTarget {
    data class BetweenBlocks(val afterBlockId: String?) : BlockDropTarget
    data class IntoCollapsedBlock(val blockId: String) : BlockDropTarget
    data class IntoColumn(val columnId: String, val afterBlockId: String?) : BlockDropTarget
    data class BesideBlock(val blockId: String, val side: BlockSide) : BlockDropTarget
}

enum class BlockSide { Left, Right }

fun idsOfBlocksMovedTogether(blocks: List<NoteBlock>, draggedBlockIds: Set<String>): Set<String> =
    groupsOfMovedBlocks(blocks, draggedBlockIds).flatten().mapTo(HashSet()) { it.id }

fun indentationLevelForDrop(
    blocks: List<NoteBlock>,
    draggedBlockIds: Set<String>,
    target: BlockDropTarget
): Int? = plannedDropFor(blocks, draggedBlockIds, target)?.droppedIndentationLevel

fun blocksAfterDrop(
    blocks: List<NoteBlock>,
    draggedBlockIds: Set<String>,
    target: BlockDropTarget,
    now: Long,
    newBlockId: () -> String = { UUID.randomUUID().toString() }
): List<NoteBlock> {
    val newBlocks = plannedDropFor(blocks, draggedBlockIds, target)?.blocksAfterDrop(now, newBlockId) ?: return blocks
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
    val movesARow = blocks.any { it.id in movedBlockIds && it is ColumnsBlock && !it.isDeleted }
    val places = ColumnPlaces(blocks)
    return when (direction) {
        BlockMoveDirection.Up -> targetOneStepUp(shownBlocks, indexOfFirstMovedBlock, movesARow, places)
        BlockMoveDirection.Down -> targetOneStepDown(shownBlocks, indexOfLastMovedBlock, movesARow, places)
    }
}

private fun targetOneStepUp(
    shownBlocks: List<NoteBlock>,
    indexOfFirstMovedBlock: Int,
    movesARow: Boolean,
    places: ColumnPlaces
): BlockDropTarget? {
    if (indexOfFirstMovedBlock == 0) return null
    if (movesARow) {
        val indicesSteppedOver = indicesOfWholeRowAround(indexOfFirstMovedBlock - 1, shownBlocks, places)
        return BlockDropTarget.BetweenBlocks(afterBlockId = shownBlocks.getOrNull(indicesSteppedOver.first - 1)?.id)
    }
    val blockAbove = shownBlocks[indexOfFirstMovedBlock - 1]
    val blockTwoAbove = shownBlocks.getOrNull(indexOfFirstMovedBlock - 2)
    val columnAbove = places.columnIdOf(blockAbove) ?: return BlockDropTarget.BetweenBlocks(afterBlockId = blockTwoAbove?.id)
    val columnOfMovedBlocks = places.columnIdOf(shownBlocks[indexOfFirstMovedBlock])
    val crossesIntoColumnAbove = columnOfMovedBlocks != null && columnOfMovedBlocks != columnAbove
    val blockAboveStartsItsColumn = blockTwoAbove?.let { places.columnIdOf(it) } != columnAbove
    return when {
        crossesIntoColumnAbove -> BlockDropTarget.IntoColumn(columnAbove, afterBlockId = blockAbove.id)
        blockAboveStartsItsColumn -> BlockDropTarget.IntoColumn(columnAbove, afterBlockId = null)
        else -> BlockDropTarget.BetweenBlocks(afterBlockId = blockTwoAbove?.id)
    }
}

private fun targetOneStepDown(
    shownBlocks: List<NoteBlock>,
    indexOfLastMovedBlock: Int,
    movesARow: Boolean,
    places: ColumnPlaces
): BlockDropTarget? {
    val blockBelow = shownBlocks.getOrNull(indexOfLastMovedBlock + 1) ?: return null
    val isTrailingEmptyLine = blockBelow === shownBlocks.last() && blockBelow is TextBlock && blockBelow.text.isEmpty()
    if (isTrailingEmptyLine) return null
    if (movesARow) {
        val indicesSteppedOver = indicesOfWholeRowAround(indexOfLastMovedBlock + 1, shownBlocks, places)
        return BlockDropTarget.BetweenBlocks(afterBlockId = shownBlocks[indicesSteppedOver.last].id)
    }
    val columnBelow = places.columnIdOf(blockBelow)
    val columnOfMovedBlocks = places.columnIdOf(shownBlocks[indexOfLastMovedBlock])
    if (columnBelow != null && columnOfMovedBlocks != null && columnBelow != columnOfMovedBlocks) {
        return BlockDropTarget.IntoColumn(columnBelow, afterBlockId = null)
    }
    return BlockDropTarget.BetweenBlocks(afterBlockId = blockBelow.id)
}

private class ColumnPlaces(blocks: List<NoteBlock>) {
    private val markersAboveByBlockId = HashMap<String, List<NoteBlock>>()

    init {
        val markersAboveEachBlock = blocks.columnMarkersAboveEachBlock()
        blocks.forEachIndexed { index, block -> if (!block.isDeleted) markersAboveByBlockId[block.id] = markersAboveEachBlock[index] }
    }

    fun rowIdOf(block: NoteBlock): String? = markersAboveByBlockId[block.id]?.firstOrNull { it is ColumnsBlock }?.id

    fun columnIdOf(block: NoteBlock): String? = markersAboveByBlockId[block.id]?.lastOrNull { it is ColumnBlock }?.id
}

private fun indicesOfWholeRowAround(index: Int, shownBlocks: List<NoteBlock>, places: ColumnPlaces): IntRange {
    val rowId = places.rowIdOf(shownBlocks[index]) ?: return index..index
    return shownBlocks.indexOfFirst { places.rowIdOf(it) == rowId }..shownBlocks.indexOfLast { places.rowIdOf(it) == rowId }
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

private sealed interface PlannedDrop {
    val droppedIndentationLevel: Int
    fun blocksAfterDrop(now: Long, newBlockId: () -> String): List<NoteBlock>
}

private class DropPlace(val insertIndex: Int, val indentationLevel: Int)

private class DropAtPlace(
    private val blocksLeftBehind: List<NoteBlock>,
    private val movedGroups: List<List<NoteBlock>>,
    private val place: DropPlace
) : PlannedDrop {
    override val droppedIndentationLevel: Int get() = place.indentationLevel

    override fun blocksAfterDrop(now: Long, newBlockId: () -> String): List<NoteBlock> =
        blocksLeftBehind.subList(0, place.insertIndex) +
            movedGroups.droppedAt(place.indentationLevel, now) +
            blocksLeftBehind.subList(place.insertIndex, blocksLeftBehind.size)
}

private class NewRowBesideBlock(
    private val blocksLeftBehind: List<NoteBlock>,
    private val movedGroups: List<List<NoteBlock>>,
    private val targetIndex: Int,
    private val side: BlockSide
) : PlannedDrop {
    private val target = blocksLeftBehind[targetIndex]
    private val rowLevel = target.indentationLevel

    override val droppedIndentationLevel: Int get() = rowLevel + 2

    override fun blocksAfterDrop(now: Long, newBlockId: () -> String): List<NoteBlock> {
        val targetGroupEnd = targetIndex + 1 + childrenOfBlockAt(targetIndex, blocksLeftBehind).size
        val targetGroup = blocksLeftBehind.subList(targetIndex, targetGroupEnd).withFirstBlockAt(rowLevel + 2, now)
        val droppedBlocks = movedGroups.droppedAt(rowLevel + 2, now)
        val firstColumnBlocks = if (side == BlockSide.Left) droppedBlocks else targetGroup
        val secondColumnBlocks = if (side == BlockSide.Left) targetGroup else droppedBlocks
        fun newColumn() = ColumnBlock(id = newBlockId(), indentationLevel = rowLevel + 1, isPinned = target.isPinned, updatedAt = now)
        val row = ColumnsBlock(id = newBlockId(), indentationLevel = rowLevel, isPinned = target.isPinned, updatedAt = now)
        return blocksLeftBehind.subList(0, targetIndex) +
            row + newColumn() + firstColumnBlocks + newColumn() + secondColumnBlocks +
            blocksLeftBehind.subList(targetGroupEnd, blocksLeftBehind.size)
    }
}

private class NewColumnInRow(
    private val blocksLeftBehind: List<NoteBlock>,
    private val movedGroups: List<List<NoteBlock>>,
    private val columnIndicesOfRow: List<Int>,
    private val holdingColumnIndex: Int,
    private val side: BlockSide
) : PlannedDrop {
    private val holdingColumn = blocksLeftBehind[holdingColumnIndex]

    override val droppedIndentationLevel: Int get() = holdingColumn.indentationLevel + 1

    override fun blocksAfterDrop(now: Long, newBlockId: () -> String): List<NoteBlock> {
        val shares = widthSharesWithNewColumn(columnIndicesOfRow.map { (blocksLeftBehind[it] as ColumnBlock).widthShare })
        val shareByColumnIndex = columnIndicesOfRow.zip(shares.existingColumnShares).toMap()
        val blocksWithNewShares = if (shares.newColumnShare == null) blocksLeftBehind else blocksLeftBehind.withWidthShares(shareByColumnIndex, now)
        val newColumn = ColumnBlock(
            id = newBlockId(),
            widthShare = shares.newColumnShare,
            indentationLevel = holdingColumn.indentationLevel,
            isPinned = holdingColumn.isPinned,
            updatedAt = now
        )
        val insertIndex = when (side) {
            BlockSide.Left -> holdingColumnIndex
            BlockSide.Right -> holdingColumnIndex + 1 + childrenOfBlockAt(holdingColumnIndex, blocksLeftBehind).size
        }
        return blocksWithNewShares.subList(0, insertIndex) +
            newColumn + movedGroups.droppedAt(droppedIndentationLevel, now) +
            blocksWithNewShares.subList(insertIndex, blocksWithNewShares.size)
    }
}

private fun List<NoteBlock>.withWidthShares(shareByColumnIndex: Map<Int, Float?>, now: Long): List<NoteBlock> =
    mapIndexed { index, block ->
        if (block !is ColumnBlock || index !in shareByColumnIndex) return@mapIndexed block
        val share = shareByColumnIndex[index]
        if (block.widthShare == share) block else block.copy(widthShare = share, updatedAt = now)
    }

private fun plannedDropFor(
    blocks: List<NoteBlock>,
    draggedBlockIds: Set<String>,
    target: BlockDropTarget
): PlannedDrop? {
    val movedGroups = groupsOfMovedBlocks(blocks, draggedBlockIds)
    if (movedGroups.isEmpty()) return null
    val movedBlocks = movedGroups.flatten()
    val movedBlockIds = movedBlocks.mapTo(HashSet()) { it.id }
    val blocksLeftBehind = blocks.filter { it.id !in movedBlockIds }
    val place = when (target) {
        is BlockDropTarget.BesideBlock -> return dropBesideBlock(target, movedGroups, movedBlocks, blocksLeftBehind)
        is BlockDropTarget.BetweenBlocks -> {
            val place = placeBetweenBlocks(target.afterBlockId, movedBlockIds, blocks, blocksLeftBehind)
            if (place != null && movedBlocks.containsARow() && place.isInsideAColumn(blocksLeftBehind)) return null
            place
        }
        is BlockDropTarget.IntoCollapsedBlock -> placeInsideCollapsedBlock(target.blockId, movedBlockIds, blocksLeftBehind)
        is BlockDropTarget.IntoColumn -> {
            if (movedBlocks.containsARow()) return null
            placeInColumn(target, movedBlockIds, blocks, blocksLeftBehind)
        }
    } ?: return null
    return DropAtPlace(blocksLeftBehind, movedGroups, place)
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

private fun placeInColumn(
    target: BlockDropTarget.IntoColumn,
    movedBlockIds: Set<String>,
    blocks: List<NoteBlock>,
    blocksLeftBehind: List<NoteBlock>
): DropPlace? {
    if (target.afterBlockId in movedBlockIds) return null
    val columnBeforeMove = columnSpanOf(target.columnId, blocks) ?: return null
    val indexBelowBeforeMove = indexRightBelowInColumn(target.afterBlockId, columnBeforeMove, blocks) ?: return null
    val blocksUpToColumnEndBeforeMove = blocks.subList(0, columnBeforeMove.endIndex)
    val isRightAboveMovedBlocks = firstShownBlockFrom(indexBelowBeforeMove, blocksUpToColumnEndBeforeMove)?.id in movedBlockIds

    val column = columnSpanOf(target.columnId, blocksLeftBehind) ?: return null
    val insertIndex = indexRightBelowInColumn(target.afterBlockId, column, blocksLeftBehind) ?: return null
    val blockAbove = blocksLeftBehind.firstOrNull { it.id == target.afterBlockId }
    if (blockAbove != null && blockAbove.isOpenToggleOrCallout()) {
        return DropPlace(insertIndex, indentationLevel = blockAbove.indentationLevel + 1)
    }
    if (isRightAboveMovedBlocks) return null
    val blockBelowInColumn = firstShownBlockFrom(insertIndex, blocksLeftBehind.subList(0, column.endIndex))
    val columnBaseLevel = blocksLeftBehind[column.markerIndex].indentationLevel + 1
    return DropPlace(insertIndex, indentationLevel = blockBelowInColumn?.indentationLevel ?: columnBaseLevel)
}

private class ColumnSpan(val markerIndex: Int, val endIndex: Int)

private fun columnSpanOf(columnId: String, blocks: List<NoteBlock>): ColumnSpan? {
    val markerIndex = blocks.indexOfFirst { it.id == columnId && !it.isDeleted }.takeIf { it != -1 } ?: return null
    if (blocks[markerIndex] !is ColumnBlock) return null
    return ColumnSpan(markerIndex, endIndex = markerIndex + 1 + childrenOfBlockAt(markerIndex, blocks).size)
}

private fun indexRightBelowInColumn(afterBlockId: String?, column: ColumnSpan, blocks: List<NoteBlock>): Int? {
    val index = if (afterBlockId == null) column.markerIndex + 1 else indexRightBelow(afterBlockId, blocks) ?: return null
    return index.takeIf { it in column.markerIndex + 1..column.endIndex }
}

private fun dropBesideBlock(
    target: BlockDropTarget.BesideBlock,
    movedGroups: List<List<NoteBlock>>,
    movedBlocks: List<NoteBlock>,
    blocksLeftBehind: List<NoteBlock>
): PlannedDrop? {
    if (movedBlocks.any { it.id == target.blockId } || movedBlocks.containsARow()) return null
    val targetIndex = blocksLeftBehind.indexOfFirst { it.id == target.blockId && !it.isDeleted }.takeIf { it != -1 } ?: return null
    val holdingColumnIndex = indexOfColumnHolding(targetIndex, blocksLeftBehind)
    if (holdingColumnIndex == null) {
        val targetGroup = listOf(blocksLeftBehind[targetIndex]) + childrenOfBlockAt(targetIndex, blocksLeftBehind)
        if (targetGroup.containsARow()) return null
        return NewRowBesideBlock(blocksLeftBehind, movedGroups, targetIndex, target.side)
    }
    val rowIndex = parentIndexOf(holdingColumnIndex, blocksLeftBehind)?.takeIf { blocksLeftBehind[it] is ColumnsBlock } ?: return null
    val columnIndicesOfRow = columnIndicesOfRowAt(rowIndex, blocksLeftBehind)
    if (columnIndicesOfRow.size >= MAXIMUM_COLUMNS_IN_A_ROW) return null
    return NewColumnInRow(blocksLeftBehind, movedGroups, columnIndicesOfRow, holdingColumnIndex, target.side)
}

private fun List<NoteBlock>.containsARow(): Boolean = any { it is ColumnsBlock && !it.isDeleted }

private fun DropPlace.isInsideAColumn(blocksLeftBehind: List<NoteBlock>): Boolean =
    indexOfColumnHoldingPlace(insertIndex, indentationLevel, blocksLeftBehind) != null

private fun parentIndexOf(index: Int, blocks: List<NoteBlock>): Int? {
    val level = blocks[index].indentationLevel
    return (index - 1 downTo 0).firstOrNull { !blocks[it].isDeleted && blocks[it].indentationLevel < level }
}

private fun columnIndicesOfRowAt(rowIndex: Int, blocks: List<NoteBlock>): List<Int> {
    val columnLevel = blocks[rowIndex].indentationLevel + 1
    val rowEnd = rowIndex + 1 + childrenOfBlockAt(rowIndex, blocks).size
    return (rowIndex + 1 until rowEnd).filter { index ->
        val block = blocks[index]
        block is ColumnBlock && !block.isDeleted && block.indentationLevel == columnLevel
    }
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

private fun List<List<NoteBlock>>.droppedAt(indentationLevel: Int, now: Long): List<NoteBlock> =
    flatMap { group -> group.withFirstBlockAt(indentationLevel, now) }

private fun List<NoteBlock>.withFirstBlockAt(indentationLevel: Int, now: Long): List<NoteBlock> {
    val shift = indentationLevel - first().indentationLevel
    if (shift == 0) return this
    return map { it.withIndentationLevel(it.indentationLevel + shift).withUpdatedAt(now) }
}
