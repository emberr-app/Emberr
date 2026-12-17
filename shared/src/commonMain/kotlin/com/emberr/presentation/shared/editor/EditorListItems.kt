// Groups the shown blocks into editor list rows and works out how each row looks.
package com.emberr.presentation.shared.editor

import com.emberr.domain.model.CalloutBlock
import com.emberr.domain.model.CalloutBoxBlock
import com.emberr.domain.model.ColumnsBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.ToggleBlock
import com.emberr.domain.model.withIndentationLevel
import com.emberr.presentation.shared.editor.blockViews.callout.CalloutFrame
import com.emberr.presentation.shared.editor.blockViews.callout.calloutFramesByRow
import com.emberr.presentation.shared.editor.blockViews.callout.displayedIndentationLevelOf
import com.emberr.presentation.shared.editor.blockViews.callout.isHiddenCalloutBoxRow
import com.emberr.presentation.shared.editor.columns.ColumnRow
import com.emberr.presentation.shared.editor.columns.weightsOfWidthShares
import com.emberr.presentation.shared.editor.text.BlockBackground
import com.emberr.presentation.shared.editor.text.blockBackgroundsByRow

class BlockLook(
    val displayedIndentationLevel: Int,
    val calloutFrames: List<CalloutFrame>,
    val background: BlockBackground?,
    val isFirstChildOfToggleOrCallout: Boolean
)

class ShownBlock(val index: Int, val block: NoteBlock, val look: BlockLook)

sealed interface EditorListItem {
    val key: String
    val shownBlocks: List<ShownBlock>
}

class SingleBlockItem(val shownBlock: ShownBlock) : EditorListItem {
    override val key: String get() = shownBlock.block.id
    override val shownBlocks: List<ShownBlock> get() = listOf(shownBlock)
}

class ColumnRowItem(
    val row: ColumnRow,
    val look: BlockLook,
    val columns: List<DrawnColumn>
) : EditorListItem {
    override val key: String get() = row.id
    override val shownBlocks: List<ShownBlock> = columns.flatMap { it.shownBlocks }
}

/** One drawn column: its blocks and inner rows in order, with every block inside them in shownBlocks. */
class DrawnColumn(val id: String, val weight: Float, val items: List<EditorListItem>) {
    val shownBlocks: List<ShownBlock> = items.flatMap { it.shownBlocks }
}

class EditorListItems(val items: List<EditorListItem>) {
    val itemIndexByKey: Map<String, Int> = items.withIndex().associate { (itemIndex, item) -> item.key to itemIndex }
    val itemIndexByBlockId: Map<String, Int> = buildMap {
        items.forEachIndexed { itemIndex, item -> item.shownBlocks.forEach { put(it.block.id, itemIndex) } }
    }

    fun itemHoldingBlock(blockId: String): EditorListItem? = itemIndexByBlockId[blockId]?.let { items[it] }
}

class CalloutSelectionTint(
    val idsOfBlocksDrawingTheTint: Set<String>,
    val idsOfBlocksInsideATintedCallout: Set<String>
)

/** Works out which blocks draw a selected callout's tint themselves and which sit inside a tint drawn by a row around them. */
fun calloutSelectionTintOf(listItems: EditorListItems, idsShownAsSelected: Set<String>): CalloutSelectionTint {
    fun List<CalloutFrame>.hasSelectedCallout() = any { it.calloutBlockId in idsShownAsSelected }
    val idsDrawingTheTint = HashSet<String>()
    val idsInsideATintedCallout = HashSet<String>()

    /** Sorts the blocks of these items, going into each row's columns; a tinted row tints everything inside it. */
    fun addTintsOf(items: List<EditorListItem>, isInsideATintedRow: Boolean) {
        items.forEach { item ->
            when (item) {
                is SingleBlockItem -> {
                    val shownBlock = item.shownBlock
                    val ownCalloutIsTinted = shownBlock.look.calloutFrames.hasSelectedCallout()
                    if (ownCalloutIsTinted && !isInsideATintedRow) idsDrawingTheTint += shownBlock.block.id
                    if (ownCalloutIsTinted || isInsideATintedRow) idsInsideATintedCallout += shownBlock.block.id
                }
                is ColumnRowItem -> {
                    val rowIsTinted = isInsideATintedRow || item.look.calloutFrames.hasSelectedCallout()
                    item.columns.forEach { column -> addTintsOf(column.items, rowIsTinted) }
                }
            }
        }
    }

    addTintsOf(listItems.items, isInsideATintedRow = false)
    return CalloutSelectionTint(idsDrawingTheTint, idsInsideATintedCallout)
}

/** Builds the editor's list rows, leaving out Callout 2 rows whose first block is drawn beside their icon. */
fun editorListItemsOf(
    shownBlocks: List<NoteBlock>,
    blocksWithColumnIndentsHidden: List<NoteBlock>,
    rowsDrawnSideBySide: List<ColumnRow>
): EditorListItems {
    val items = listItemsOf(shownBlocks, shownBlocks.indices.toList(), rowsDrawnSideBySide, baseIndentationLevel = 0) { index ->
        blocksWithColumnIndentsHidden[index]
    }
    return EditorListItems(items)
}

/** Groups these shown blocks into single blocks and rows and works out how each looks, measuring indents from the base level. */
private fun listItemsOf(
    shownBlocks: List<NoteBlock>,
    shownIndices: List<Int>,
    rows: List<ColumnRow>,
    baseIndentationLevel: Int,
    blockAtItsIndent: (index: Int) -> NoteBlock
): List<EditorListItem> {
    val groups = shownBlockGroupsOf(shownBlocks, shownIndices, rows)
    val blocksUsedForLooks = groups.map { group ->
        when (group) {
            is OneShownBlock -> blockAtItsIndent(group.index)
            is ShownColumnRow -> ColumnsBlock(id = group.row.id, indentationLevel = group.row.indentationLevel - baseIndentationLevel)
        }
    }
    val looks = blockLooksOf(blocksUsedForLooks)
    return groups.mapIndexedNotNull { groupIndex, group ->
        if (isHiddenCalloutBoxRow(blocksUsedForLooks, groupIndex)) return@mapIndexedNotNull null
        when (group) {
            is OneShownBlock -> SingleBlockItem(ShownBlock(group.index, shownBlocks[group.index], looks[groupIndex]))
            is ShownColumnRow -> ColumnRowItem(group.row, looks[groupIndex], drawnColumnsOf(group, shownBlocks))
        }
    }
}

/** A run of shown blocks that becomes one list item: a single block or a whole row. */
private sealed interface ShownBlockGroup

/** A shown block drawn on its own, by its index in the shown blocks. */
private class OneShownBlock(val index: Int) : ShownBlockGroup

/** A row drawn side by side, collecting the indices of the shown blocks in each of its columns. */
private class ShownColumnRow(val row: ColumnRow) : ShownBlockGroup {
    val shownIndicesByColumn: List<MutableList<Int>> = row.columns.map { mutableListOf() }

    /** Puts the shown block at this index into the column at this position. */
    fun addShownBlock(index: Int, columnIndex: Int) {
        shownIndicesByColumn[columnIndex].add(index)
    }
}

private class PlaceInRow(val row: ColumnRow, val columnIndex: Int)

/** Splits the shown blocks at these indices into single blocks and the rows they belong to, in order. */
private fun shownBlockGroupsOf(shownBlocks: List<NoteBlock>, shownIndices: List<Int>, rows: List<ColumnRow>): List<ShownBlockGroup> {
    val placeOfBlockId = HashMap<String, PlaceInRow>()
    rows.forEach { row ->
        row.columns.forEachIndexed { columnIndex, column ->
            column.blockIds.forEach { blockId -> placeOfBlockId[blockId] = PlaceInRow(row, columnIndex) }
        }
    }
    val groups = mutableListOf<ShownBlockGroup>()
    val idsOfRowsAlreadyStarted = HashSet<String>()
    shownIndices.forEach { index ->
        val block = shownBlocks[index]
        val place = placeOfBlockId[block.id]
        val rowOfPreviousGroup = groups.lastOrNull() as? ShownColumnRow
        when {
            place == null -> groups += OneShownBlock(index)
            rowOfPreviousGroup != null && rowOfPreviousGroup.row === place.row -> rowOfPreviousGroup.addShownBlock(index, place.columnIndex)
            idsOfRowsAlreadyStarted.add(place.row.id) -> groups += ShownColumnRow(place.row).apply { addShownBlock(index, place.columnIndex) }
            else -> groups += OneShownBlock(index)
        }
    }
    return groups
}

/** Builds the columns of a row, with each column's blocks and inner rows measured from the column's own indent. */
private fun drawnColumnsOf(group: ShownColumnRow, shownBlocks: List<NoteBlock>): List<DrawnColumn> {
    val weights = weightsOfWidthShares(group.row.columns.map { it.widthShare })
    return group.row.columns.mapIndexed { columnIndex, column ->
        val baseIndentationLevel = column.baseIndentationLevel
        val items = listItemsOf(shownBlocks, group.shownIndicesByColumn[columnIndex], column.innerRows, baseIndentationLevel) { index ->
            val block = shownBlocks[index]
            block.withIndentationLevel((block.indentationLevel - baseIndentationLevel).coerceAtLeast(0))
        }
        DrawnColumn(id = column.id, weight = weights[columnIndex], items = items)
    }
}

private fun blockLooksOf(blocksAtTheirIndent: List<NoteBlock>): List<BlockLook> {
    val calloutFrames = calloutFramesByRow(blocksAtTheirIndent)
    val backgrounds = blockBackgroundsByRow(blocksAtTheirIndent)
    return blocksAtTheirIndent.mapIndexed { index, block ->
        BlockLook(
            displayedIndentationLevel = displayedIndentationLevelOf(block, calloutFrames[index]),
            calloutFrames = calloutFrames[index],
            background = backgrounds[index],
            isFirstChildOfToggleOrCallout = isFirstChildOfToggleOrCallout(block, blockAbove = blocksAtTheirIndent.getOrNull(index - 1))
        )
    }
}

/** Whether the block is the first line inside a toggle or either kind of callout, which shows a typing hint when empty. */
private fun isFirstChildOfToggleOrCallout(block: NoteBlock, blockAbove: NoteBlock?): Boolean =
    (blockAbove is ToggleBlock || blockAbove is CalloutBlock || blockAbove is CalloutBoxBlock) && block.indentationLevel == blockAbove.indentationLevel + 1
