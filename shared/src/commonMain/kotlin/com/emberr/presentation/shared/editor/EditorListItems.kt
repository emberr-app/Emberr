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

class DrawnColumn(val id: String, val weight: Float, val shownBlocks: List<ShownBlock>)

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

fun calloutSelectionTintOf(listItems: EditorListItems, idsShownAsSelected: Set<String>): CalloutSelectionTint {
    fun List<CalloutFrame>.hasSelectedCallout() = any { it.calloutBlockId in idsShownAsSelected }
    val idsDrawingTheTint = HashSet<String>()
    val idsInsideATintedCallout = HashSet<String>()
    listItems.items.forEach { item ->
        val wholeRowIsTinted = item is ColumnRowItem && item.look.calloutFrames.hasSelectedCallout()
        item.shownBlocks.forEach { shownBlock ->
            val ownCalloutIsTinted = shownBlock.look.calloutFrames.hasSelectedCallout()
            if (ownCalloutIsTinted && !wholeRowIsTinted) idsDrawingTheTint += shownBlock.block.id
            if (ownCalloutIsTinted || wholeRowIsTinted) idsInsideATintedCallout += shownBlock.block.id
        }
    }
    return CalloutSelectionTint(idsDrawingTheTint, idsInsideATintedCallout)
}

/** Builds the editor's list rows, leaving out Callout 2 rows whose first block is drawn beside their icon. */
fun editorListItemsOf(
    shownBlocks: List<NoteBlock>,
    blocksWithColumnIndentsHidden: List<NoteBlock>,
    rowsDrawnSideBySide: List<ColumnRow>
): EditorListItems {
    val groups = shownBlockGroupsOf(shownBlocks, rowsDrawnSideBySide)
    val blocksUsedForOuterLooks = groups.map { group -> group.blockUsedForOuterLook(blocksWithColumnIndentsHidden) }
    val outerLooks = blockLooksOf(blocksUsedForOuterLooks)
    val items = groups.mapIndexedNotNull { groupIndex, group ->
        if (isHiddenCalloutBoxRow(blocksUsedForOuterLooks, groupIndex)) return@mapIndexedNotNull null
        when (group) {
            is OneShownBlock -> SingleBlockItem(ShownBlock(group.index, shownBlocks[group.index], outerLooks[groupIndex]))
            is ShownColumnRow -> ColumnRowItem(group.row, outerLooks[groupIndex], drawnColumnsOf(group, shownBlocks))
        }
    }
    return EditorListItems(items)
}

private sealed interface ShownBlockGroup {
    fun blockUsedForOuterLook(blocksWithColumnIndentsHidden: List<NoteBlock>): NoteBlock
}

private class OneShownBlock(val index: Int) : ShownBlockGroup {
    override fun blockUsedForOuterLook(blocksWithColumnIndentsHidden: List<NoteBlock>) = blocksWithColumnIndentsHidden[index]
}

private class ShownColumnRow(val row: ColumnRow) : ShownBlockGroup {
    val shownIndicesByColumn: List<MutableList<Int>> = row.columns.map { mutableListOf() }

    fun addShownBlock(index: Int, columnIndex: Int) {
        shownIndicesByColumn[columnIndex].add(index)
    }

    override fun blockUsedForOuterLook(blocksWithColumnIndentsHidden: List<NoteBlock>) =
        ColumnsBlock(id = row.id, indentationLevel = row.indentationLevel)
}

private class PlaceInRow(val row: ColumnRow, val columnIndex: Int)

private fun shownBlockGroupsOf(shownBlocks: List<NoteBlock>, rows: List<ColumnRow>): List<ShownBlockGroup> {
    val placeOfBlockId = HashMap<String, PlaceInRow>()
    rows.forEach { row ->
        row.columns.forEachIndexed { columnIndex, column ->
            column.blockIds.forEach { blockId -> placeOfBlockId[blockId] = PlaceInRow(row, columnIndex) }
        }
    }
    val groups = mutableListOf<ShownBlockGroup>()
    val idsOfRowsAlreadyStarted = HashSet<String>()
    shownBlocks.forEachIndexed { index, block ->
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

/** Builds the columns of a row, leaving out Callout 2 rows whose first block is drawn beside their icon. */
private fun drawnColumnsOf(group: ShownColumnRow, shownBlocks: List<NoteBlock>): List<DrawnColumn> {
    val weights = weightsOfWidthShares(group.row.columns.map { it.widthShare })
    return group.row.columns.mapIndexed { columnIndex, column ->
        val shownIndices = group.shownIndicesByColumn[columnIndex]
        val blocksAtTheirIndentInColumn = shownIndices.map { index ->
            val block = shownBlocks[index]
            block.withIndentationLevel((block.indentationLevel - column.baseIndentationLevel).coerceAtLeast(0))
        }
        val looks = blockLooksOf(blocksAtTheirIndentInColumn)
        val shownBlocksInColumn = shownIndices.mapIndexedNotNull { position, index ->
            if (isHiddenCalloutBoxRow(blocksAtTheirIndentInColumn, position)) null else ShownBlock(index, shownBlocks[index], looks[position])
        }
        DrawnColumn(id = column.id, weight = weights[columnIndex], shownBlocks = shownBlocksInColumn)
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
