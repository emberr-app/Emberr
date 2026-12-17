// Works out where dragged blocks land and builds the block list after a drop.
package com.emberr.presentation.shared.editor.move

import com.emberr.domain.model.CalloutBlock
import com.emberr.domain.model.CalloutBoxBlock
import com.emberr.domain.model.ColumnBlock
import com.emberr.domain.model.ColumnsBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.PersonDetailBlock
import com.emberr.domain.model.TextBlock
import com.emberr.domain.model.ToggleBlock
import com.emberr.domain.model.MAXIMUM_COLUMNS_IN_A_ROW
import com.emberr.domain.model.columnIndicesOfRowAt
import com.emberr.domain.model.columnMarkersAboveEachBlock
import com.emberr.domain.model.descendantIndexRangeOf
import com.emberr.domain.model.hasColumnRows
import com.emberr.domain.model.isColumnMarker
import com.emberr.domain.model.parentIndexOf
import com.emberr.domain.model.withIndentationLevel
import com.emberr.domain.model.withUpdatedAt
import com.emberr.presentation.shared.editor.blocksShownInEditor
import com.emberr.presentation.shared.editor.columns.indexOfColumnHolding
import com.emberr.presentation.shared.editor.columns.indexOfColumnHoldingPlace
import com.emberr.presentation.shared.editor.columns.widthSharesWithNewColumn
import com.emberr.presentation.shared.editor.hidesItsChildren
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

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

@OptIn(ExperimentalUuidApi::class)
fun blocksAfterDrop(
    blocks: List<NoteBlock>,
    draggedBlockIds: Set<String>,
    target: BlockDropTarget,
    now: Long,
    newBlockId: () -> String = { Uuid.random().toString() }
): List<NoteBlock> = plannedDropFor(blocks, draggedBlockIds, target)?.blocksAfterDrop(now, newBlockId) ?: blocks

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
        val targetGroupEnd = blocksLeftBehind.indexAfterChildrenOf(targetIndex)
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
            BlockSide.Right -> blocksLeftBehind.indexAfterChildrenOf(holdingColumnIndex)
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
    val movesARow = movedBlocks.hasColumnRows()
    fun dropAt(place: DropPlace?): PlannedDrop? {
        if (place == null || (movesARow && place.isInsideAColumn(blocksLeftBehind))) return null
        return DropAtPlace(blocksLeftBehind, movedGroups, place)
    }
    return when (target) {
        is BlockDropTarget.BesideBlock -> dropBesideBlock(target, movedGroups, movedBlocks, blocksLeftBehind)
        is BlockDropTarget.BetweenBlocks -> dropAt(placeBetweenBlocks(target.afterBlockId, movedBlockIds, blocks, blocksLeftBehind))
        is BlockDropTarget.IntoCollapsedBlock -> dropAt(placeInsideCollapsedBlock(target.blockId, movedBlockIds, blocksLeftBehind))
        is BlockDropTarget.IntoColumn -> dropAt(placeInColumn(target, movedBlockIds, blocks, blocksLeftBehind))
    }
}

private class GapInArea(val insertIndex: Int, val areaEndIndex: Int, val levelWhenNothingBelow: Int)

private fun placeBetweenBlocks(
    afterBlockId: String?,
    movedBlockIds: Set<String>,
    blocks: List<NoteBlock>,
    blocksLeftBehind: List<NoteBlock>
): DropPlace? = placeInGap(afterBlockId, movedBlockIds, blocks, blocksLeftBehind) { list ->
    indexRightBelow(afterBlockId, list)?.let { GapInArea(it, areaEndIndex = list.size, levelWhenNothingBelow = 0) }
}

private fun placeInsideCollapsedBlock(blockId: String, movedBlockIds: Set<String>, blocksLeftBehind: List<NoteBlock>): DropPlace? {
    if (blockId in movedBlockIds) return null
    val indexOfCollapsedBlock = blocksLeftBehind.indexOfFirst { it.id == blockId }.takeIf { it != -1 } ?: return null
    val collapsedBlock = blocksLeftBehind[indexOfCollapsedBlock]
    if (!collapsedBlock.hidesItsChildren()) return null
    val insertIndex = blocksLeftBehind.indexAfterChildrenOf(indexOfCollapsedBlock)
    return DropPlace(insertIndex, indentationLevel = collapsedBlock.indentationLevel + 1)
}

private fun placeInColumn(
    target: BlockDropTarget.IntoColumn,
    movedBlockIds: Set<String>,
    blocks: List<NoteBlock>,
    blocksLeftBehind: List<NoteBlock>
): DropPlace? = placeInGap(target.afterBlockId, movedBlockIds, blocks, blocksLeftBehind) { list ->
    val column = columnSpanOf(target.columnId, list) ?: return@placeInGap null
    val insertIndex = indexRightBelowInColumn(target.afterBlockId, column, list) ?: return@placeInGap null
    GapInArea(insertIndex, areaEndIndex = column.endIndex, levelWhenNothingBelow = list[column.markerIndex].indentationLevel + 1)
}

private fun placeInGap(
    afterBlockId: String?,
    movedBlockIds: Set<String>,
    blocks: List<NoteBlock>,
    blocksLeftBehind: List<NoteBlock>,
    gapIn: (List<NoteBlock>) -> GapInArea?
): DropPlace? {
    if (afterBlockId in movedBlockIds) return null
    val gapBeforeMove = gapIn(blocks) ?: return null
    val isRightAboveMovedBlocks = blocks.firstShownBlockBelow(gapBeforeMove)?.id in movedBlockIds
    val gap = gapIn(blocksLeftBehind) ?: return null
    val blockAbove = blocksLeftBehind.firstOrNull { it.id == afterBlockId }
    if (blockAbove != null && blockAbove.isOpenToggleOrCallout()) {
        return DropPlace(gap.insertIndex, indentationLevel = blockAbove.indentationLevel + 1)
    }
    if (isRightAboveMovedBlocks) return null
    val rowBelow = blocksLeftBehind.subList(gap.insertIndex, gap.areaEndIndex).firstOrNull { !it.isDeleted } as? ColumnsBlock
    val levelBelow = rowBelow?.indentationLevel ?: blocksLeftBehind.firstShownBlockBelow(gap)?.indentationLevel
    return DropPlace(gap.insertIndex, indentationLevel = levelBelow ?: gap.levelWhenNothingBelow)
}

private class ColumnSpan(val markerIndex: Int, val endIndex: Int)

private fun columnSpanOf(columnId: String, blocks: List<NoteBlock>): ColumnSpan? {
    val markerIndex = blocks.indexOfFirst { it.id == columnId && !it.isDeleted }.takeIf { it != -1 } ?: return null
    if (blocks[markerIndex] !is ColumnBlock) return null
    return ColumnSpan(markerIndex, endIndex = blocks.indexAfterChildrenOf(markerIndex))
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
    if (movedBlocks.any { it.id == target.blockId } || movedBlocks.hasColumnRows()) return null
    val targetIndex = blocksLeftBehind.indexOfFirst { it.id == target.blockId && !it.isDeleted }.takeIf { it != -1 } ?: return null
    val holdingColumnIndex = blocksLeftBehind.indexOfColumnHolding(targetIndex)
    if (holdingColumnIndex == null) {
        val targetGroup = blocksLeftBehind.subList(targetIndex, blocksLeftBehind.indexAfterChildrenOf(targetIndex))
        if (targetGroup.hasColumnRows()) return null
        return NewRowBesideBlock(blocksLeftBehind, movedGroups, targetIndex, target.side)
    }
    val rowIndex = blocksLeftBehind.parentIndexOf(holdingColumnIndex)?.takeIf { blocksLeftBehind[it] is ColumnsBlock } ?: return null
    val columnIndicesOfRow = blocksLeftBehind.columnIndicesOfRowAt(rowIndex)
    if (columnIndicesOfRow.size >= MAXIMUM_COLUMNS_IN_A_ROW) return null
    return NewColumnInRow(blocksLeftBehind, movedGroups, columnIndicesOfRow, holdingColumnIndex, target.side)
}

private fun DropPlace.isInsideAColumn(blocksLeftBehind: List<NoteBlock>): Boolean =
    blocksLeftBehind.indexOfColumnHoldingPlace(insertIndex, indentationLevel) != null

private fun groupsOfMovedBlocks(blocks: List<NoteBlock>, draggedBlockIds: Set<String>): List<List<NoteBlock>> {
    val groups = mutableListOf<List<NoteBlock>>()
    var index = 0
    while (index < blocks.size) {
        if (blocks[index].id in draggedBlockIds) {
            val groupEnd = blocks.indexAfterChildrenOf(index)
            groups += blocks.subList(index, groupEnd)
            index = groupEnd
        } else {
            index++
        }
    }
    return groups
}

private fun List<NoteBlock>.indexAfterChildrenOf(parentIndex: Int): Int = descendantIndexRangeOf(parentIndex).last + 1

private fun indexRightBelow(afterBlockId: String?, blocks: List<NoteBlock>): Int? {
    if (afterBlockId == null) return 0
    val indexOfBlockAbove = blocks.indexOfFirst { it.id == afterBlockId }.takeIf { it != -1 } ?: return null
    return if (blocks[indexOfBlockAbove].hidesItsChildren()) blocks.indexAfterChildrenOf(indexOfBlockAbove) else indexOfBlockAbove + 1
}

private fun List<NoteBlock>.firstShownBlockBelow(gap: GapInArea): NoteBlock? =
    subList(gap.insertIndex, gap.areaEndIndex).firstOrNull { it.isShownInEditor() }

/** Whether a block dropped right below this one goes inside it as its first block. */
private fun NoteBlock.isOpenToggleOrCallout(): Boolean =
    (this is ToggleBlock && isExpanded) || (this is CalloutBlock && showsBody) || this is CalloutBoxBlock

private fun NoteBlock.isShownInEditor(): Boolean =
    !isDeleted && this !is PersonDetailBlock && !isColumnMarker()

private fun List<List<NoteBlock>>.droppedAt(indentationLevel: Int, now: Long): List<NoteBlock> =
    flatMap { group -> group.withFirstBlockAt(indentationLevel, now) }

private fun List<NoteBlock>.withFirstBlockAt(indentationLevel: Int, now: Long): List<NoteBlock> {
    val shift = indentationLevel - first().indentationLevel
    if (shift == 0) return this
    return map { it.withIndentationLevel(it.indentationLevel + shift).withUpdatedAt(now) }
}
