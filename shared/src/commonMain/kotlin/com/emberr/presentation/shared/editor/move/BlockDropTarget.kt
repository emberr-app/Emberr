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
import com.emberr.domain.model.RowPlace
import com.emberr.domain.model.columnIndicesOfRowAt
import com.emberr.domain.model.columnMarkersAboveEachBlock
import com.emberr.domain.model.descendantIndexRangeOf
import com.emberr.domain.model.hasColumnRows
import com.emberr.domain.model.isColumnMarker
import com.emberr.domain.model.maximumColumnsOfRowAt
import com.emberr.domain.model.parentIndexOf
import com.emberr.domain.model.rowPlaceAt
import com.emberr.domain.model.withIndentationLevel
import com.emberr.domain.model.withUpdatedAt
import com.emberr.presentation.shared.editor.blocksShownInEditor
import com.emberr.presentation.shared.editor.columns.indexOfColumnHolding
import com.emberr.presentation.shared.editor.columns.widthSharesWithNewColumn
import com.emberr.presentation.shared.editor.hidesItsChildren
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** Any time works when a drop is only built to check where rows land, because the check ignores edit times. */
private const val TIME_FOR_CHECKING_ROWS_ONLY = 0L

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

/** Finds where the keyboard shortcut moves blocks one step up or down, or null when they can't move that way. */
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
    if (movesARow) {
        val columnHoldingTheRow = places.columnIdOf(blocks.first { it.id in movedBlockIds && !it.isDeleted })
        return when (direction) {
            BlockMoveDirection.Up -> targetForRowOneStepUp(shownBlocks, indexOfFirstMovedBlock, columnHoldingTheRow, places)
            BlockMoveDirection.Down -> targetForRowOneStepDown(shownBlocks, indexOfLastMovedBlock, columnHoldingTheRow, places)
        }
    }
    return when (direction) {
        BlockMoveDirection.Up -> targetForBlocksOneStepUp(shownBlocks, indexOfFirstMovedBlock, places)
        BlockMoveDirection.Down -> targetForBlocksOneStepDown(shownBlocks, indexOfLastMovedBlock, places)
    }
}

/** Moves blocks holding a row one step up, over the next block or the next whole row in the same column or on the page. */
private fun targetForRowOneStepUp(
    shownBlocks: List<NoteBlock>,
    indexOfFirstMovedBlock: Int,
    columnHoldingTheRow: String?,
    places: ColumnPlaces
): BlockDropTarget? {
    if (indexOfFirstMovedBlock == 0) return null
    val indicesSteppedOver = indicesOfWholeRowAround(indexOfFirstMovedBlock - 1, shownBlocks, places, columnHoldingTheRow)
    return BlockDropTarget.BetweenBlocks(afterBlockId = shownBlocks.getOrNull(indicesSteppedOver.first - 1)?.id)
}

/** Moves blocks holding a row one step down, over the next block or the next whole row in the same column or on the page. */
private fun targetForRowOneStepDown(
    shownBlocks: List<NoteBlock>,
    indexOfLastMovedBlock: Int,
    columnHoldingTheRow: String?,
    places: ColumnPlaces
): BlockDropTarget? {
    val blockBelow = shownBlocks.getOrNull(indexOfLastMovedBlock + 1) ?: return null
    if (shownBlocks.isTrailingEmptyLine(blockBelow)) return null
    val indicesSteppedOver = indicesOfWholeRowAround(indexOfLastMovedBlock + 1, shownBlocks, places, columnHoldingTheRow)
    return BlockDropTarget.BetweenBlocks(afterBlockId = shownBlocks[indicesSteppedOver.last].id)
}

/** Moves blocks one step up, crossing into the column above at its bottom edge, or up out of an inner row into its column. */
private fun targetForBlocksOneStepUp(
    shownBlocks: List<NoteBlock>,
    indexOfFirstMovedBlock: Int,
    places: ColumnPlaces
): BlockDropTarget? {
    if (indexOfFirstMovedBlock == 0) return null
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

/** Moves blocks one step down, crossing into the next column at its top edge, or out of an inner row below it. */
private fun targetForBlocksOneStepDown(
    shownBlocks: List<NoteBlock>,
    indexOfLastMovedBlock: Int,
    places: ColumnPlaces
): BlockDropTarget? {
    val blockBelow = shownBlocks.getOrNull(indexOfLastMovedBlock + 1) ?: return null
    if (shownBlocks.isTrailingEmptyLine(blockBelow)) return null
    val lastMovedBlock = shownBlocks[indexOfLastMovedBlock]
    val columnBelow = places.columnIdOf(blockBelow)
    val columnOfMovedBlocks = places.columnIdOf(lastMovedBlock)
    val leavesAnInnerRowIntoItsColumn = columnBelow != null && places.isInsideColumn(lastMovedBlock, columnBelow)
    val crossesIntoTheNextColumn = columnBelow != null && columnOfMovedBlocks != null &&
        columnBelow != columnOfMovedBlocks && !leavesAnInnerRowIntoItsColumn
    if (crossesIntoTheNextColumn) return BlockDropTarget.IntoColumn(columnBelow, afterBlockId = null)
    return BlockDropTarget.BetweenBlocks(afterBlockId = blockBelow.id)
}

/** Whether the block is the empty line every note ends with, which blocks never move below. */
private fun List<NoteBlock>.isTrailingEmptyLine(block: NoteBlock): Boolean =
    block === last() && block is TextBlock && block.text.isEmpty()

/** The column markers above each live block, to tell which row and column a block sits in. */
private class ColumnPlaces(blocks: List<NoteBlock>) {
    private val markersAboveByBlockId = HashMap<String, List<NoteBlock>>()

    init {
        val markersAboveEachBlock = blocks.columnMarkersAboveEachBlock()
        blocks.forEachIndexed { index, block -> if (!block.isDeleted) markersAboveByBlockId[block.id] = markersAboveEachBlock[index] }
    }

    /** Finds the row holding the block among the rows inside this column, or among the rows on the page when no column is given. */
    fun rowIdOf(block: NoteBlock, insideColumnId: String?): String? {
        val markersAbove = markersAboveByBlockId[block.id] ?: return null
        var markersInside = markersAbove
        if (insideColumnId != null) {
            val columnPosition = markersAbove.indexOfFirst { it.id == insideColumnId }
            if (columnPosition == -1) return null
            markersInside = markersAbove.subList(columnPosition + 1, markersAbove.size)
        }
        return markersInside.firstOrNull { it is ColumnsBlock }?.id
    }

    /** Finds the innermost column holding the block. */
    fun columnIdOf(block: NoteBlock): String? = markersAboveByBlockId[block.id]?.lastOrNull { it is ColumnBlock }?.id

    /** Whether the block sits inside this column, directly or through an inner row. */
    fun isInsideColumn(block: NoteBlock, columnId: String): Boolean = markersAboveByBlockId[block.id]?.any { it.id == columnId } == true
}

/** Finds the shown blocks of the whole row around the block at this index, among rows inside the given column or on the page, or just that block. */
private fun indicesOfWholeRowAround(index: Int, shownBlocks: List<NoteBlock>, places: ColumnPlaces, insideColumnId: String?): IntRange {
    val rowId = places.rowIdOf(shownBlocks[index], insideColumnId) ?: return index..index
    val firstIndex = shownBlocks.indexOfFirst { places.rowIdOf(it, insideColumnId) == rowId }
    val lastIndex = shownBlocks.indexOfLast { places.rowIdOf(it, insideColumnId) == rowId }
    return firstIndex..lastIndex
}

private sealed interface PlannedDrop {
    val droppedIndentationLevel: Int
    fun blocksAfterDrop(now: Long, newBlockId: () -> String): List<NoteBlock>
}

private class DropPlace(val insertIndex: Int, val indentationLevel: Int)

/** A drop that puts the moved blocks at one place in the note. */
private class DropAtPlace(
    private val blocksLeftBehind: List<NoteBlock>,
    private val movedGroups: List<List<NoteBlock>>,
    private val place: DropPlace
) : PlannedDrop {
    override val droppedIndentationLevel: Int get() = place.indentationLevel

    /** Whether every moved row lands where a row may sit, with no more columns than allowed there. */
    fun keepsMovedRowsWhereAllowed(): Boolean {
        val droppedBlocks = movedGroups.droppedAt(place.indentationLevel, TIME_FOR_CHECKING_ROWS_ONLY)
        val blocksUpToTheDroppedOnes = blocksLeftBehind.subList(0, place.insertIndex) + droppedBlocks
        return (place.insertIndex until blocksUpToTheDroppedOnes.size).all { index -> blocksUpToTheDroppedOnes.rowFitsAt(index) }
    }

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

/** Whether the block at this index is no row, or a row that may sit where it is with no more columns than allowed there. */
private fun List<NoteBlock>.rowFitsAt(index: Int): Boolean {
    val block = this[index]
    if (block !is ColumnsBlock || block.isDeleted) return true
    val maximumColumns = maximumColumnsOfRowAt(index) ?: return false
    return columnIndicesOfRowAt(index).size <= maximumColumns
}

/** Plans how the dragged blocks land on the target, or null when they can't land there. */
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
    /** Plans a drop at this place, refusing one that would put a moved row where rows may not sit. */
    fun dropAt(place: DropPlace?): PlannedDrop? {
        if (place == null) return null
        val drop = DropAtPlace(blocksLeftBehind, movedGroups, place)
        if (movesARow && !drop.keepsMovedRowsWhereAllowed()) return null
        return drop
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

/** Plans a drop beside a block: a new row around it on the page or in a Callout 2 box in a column, else a new column in the row holding it. */
private fun dropBesideBlock(
    target: BlockDropTarget.BesideBlock,
    movedGroups: List<List<NoteBlock>>,
    movedBlocks: List<NoteBlock>,
    blocksLeftBehind: List<NoteBlock>
): PlannedDrop? {
    if (movedBlocks.any { it.id == target.blockId } || movedBlocks.hasColumnRows()) return null
    val targetIndex = blocksLeftBehind.indexOfFirst { it.id == target.blockId && !it.isDeleted }.takeIf { it != -1 } ?: return null
    val holdingColumnIndex = blocksLeftBehind.indexOfColumnHolding(targetIndex)
    val rowPlaceOfTarget = blocksLeftBehind.rowPlaceAt(targetIndex, blocksLeftBehind[targetIndex].indentationLevel)
    if (holdingColumnIndex == null || rowPlaceOfTarget == RowPlace.InsideABoxInAColumn) {
        val targetGroup = blocksLeftBehind.subList(targetIndex, blocksLeftBehind.indexAfterChildrenOf(targetIndex))
        if (targetGroup.hasColumnRows()) return null
        return NewRowBesideBlock(blocksLeftBehind, movedGroups, targetIndex, target.side)
    }
    val rowIndex = blocksLeftBehind.parentIndexOf(holdingColumnIndex)?.takeIf { blocksLeftBehind[it] is ColumnsBlock } ?: return null
    val columnIndicesOfRow = blocksLeftBehind.columnIndicesOfRowAt(rowIndex)
    val maximumColumns = blocksLeftBehind.maximumColumnsOfRowAt(rowIndex) ?: return null
    if (columnIndicesOfRow.size >= maximumColumns) return null
    return NewColumnInRow(blocksLeftBehind, movedGroups, columnIndicesOfRow, holdingColumnIndex, target.side)
}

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
