package com.emberr.presentation.shared.editor.columns

import androidx.compose.runtime.Immutable
import com.emberr.domain.model.CalloutBlock
import com.emberr.domain.model.ColumnBlock
import com.emberr.domain.model.ColumnsBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.ToggleBlock
import com.emberr.domain.model.withIndentationLevel
import com.emberr.presentation.shared.editor.blockViews.callout.CalloutFrame
import com.emberr.presentation.shared.editor.blockViews.callout.calloutFramesByRow
import com.emberr.presentation.shared.editor.blockViews.callout.displayedIndentationLevelOf
import com.emberr.presentation.shared.editor.text.BlockBackground
import com.emberr.presentation.shared.editor.text.blockBackgroundsByRow

@Immutable
data class ColumnRow(
    val id: String,
    val indentationLevelOnScreen: Int,
    val columns: List<ColumnInRow>
)

@Immutable
data class ColumnInRow(
    val id: String,
    val widthShare: Float?,
    val baseIndentationLevel: Int,
    val blockIds: List<String>
)

fun outermostColumnRowsOf(blocks: List<NoteBlock>): List<ColumnRow> {
    val rows = mutableListOf<ColumnRow>()
    var openRow: OpenColumnRow? = null
    for (block in blocks) {
        if (block.isDeleted) continue
        val rowStillOpen = openRow?.takeIf { block.indentationLevel > it.marker.indentationLevel }
        if (rowStillOpen == null) openRow?.let { rows += it.finished() }
        openRow = when {
            rowStillOpen != null -> rowStillOpen.also { it.add(block) }
            block is ColumnsBlock -> OpenColumnRow(block)
            else -> null
        }
    }
    openRow?.let { rows += it.finished() }
    return rows
}

private class OpenColumnRow(val marker: ColumnsBlock) {
    private val columnMarkers = mutableListOf<ColumnBlock>()
    private val blockIdsByColumn = mutableListOf<MutableList<String>>()

    fun add(block: NoteBlock) {
        if (block is ColumnBlock && block.indentationLevel == marker.indentationLevel + 1) {
            columnMarkers += block
            blockIdsByColumn += mutableListOf<String>()
        } else {
            blockIdsByColumn.lastOrNull()?.add(block.id)
        }
    }

    fun finished() = ColumnRow(
        id = marker.id,
        indentationLevelOnScreen = marker.indentationLevel,
        columns = columnMarkers.mapIndexed { index, column ->
            ColumnInRow(
                id = column.id,
                widthShare = column.widthShare,
                baseIndentationLevel = column.indentationLevel + 1,
                blockIds = blockIdsByColumn[index].toList()
            )
        }
    )
}

fun columnWeightsOf(columns: List<ColumnInRow>): List<Float> {
    val equalShare = 1f / columns.size
    val shares = columns.map { it.widthShare ?: equalShare }
    val totalShare = shares.sum()
    val sharesAreUsable = totalShare.isFinite() && totalShare > 0f && shares.all { it > 0f }
    return if (sharesAreUsable) shares.map { it / totalShare } else List(columns.size) { equalShare }
}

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
    val columns: List<ColumnOnScreen>
) : EditorListItem {
    override val key: String get() = row.id
    override val shownBlocks: List<ShownBlock> = columns.flatMap { it.shownBlocks }
}

class ColumnOnScreen(val id: String, val weight: Float, val shownBlocks: List<ShownBlock>)

class EditorListItems(val items: List<EditorListItem>) {
    val itemIndexByKey: Map<String, Int> = items.withIndex().associate { (itemIndex, item) -> item.key to itemIndex }
    val itemIndexByBlockId: Map<String, Int> = buildMap {
        items.forEachIndexed { itemIndex, item -> item.shownBlocks.forEach { put(it.block.id, itemIndex) } }
    }

    fun itemHoldingBlock(blockId: String): EditorListItem? = itemIndexByBlockId[blockId]?.let { items[it] }
}

fun editorListItemsOf(
    shownBlocks: List<NoteBlock>,
    blocksAtTheirIndentOnScreen: List<NoteBlock>,
    rowsDrawnSideBySide: List<ColumnRow>
): EditorListItems {
    val groups = shownBlockGroupsOf(shownBlocks, rowsDrawnSideBySide)
    val outerLooks = blockLooksOf(groups.map { group -> group.blockStandingForGroup(blocksAtTheirIndentOnScreen) })
    val items = groups.mapIndexed { groupIndex, group ->
        when (group) {
            is OneShownBlock -> SingleBlockItem(ShownBlock(group.index, shownBlocks[group.index], outerLooks[groupIndex]))
            is ShownColumnRow -> ColumnRowItem(group.row, outerLooks[groupIndex], columnsOnScreenOf(group, shownBlocks))
        }
    }
    return EditorListItems(items)
}

private sealed interface ShownBlockGroup {
    fun blockStandingForGroup(blocksAtTheirIndentOnScreen: List<NoteBlock>): NoteBlock
}

private class OneShownBlock(val index: Int) : ShownBlockGroup {
    override fun blockStandingForGroup(blocksAtTheirIndentOnScreen: List<NoteBlock>) = blocksAtTheirIndentOnScreen[index]
}

private class ShownColumnRow(val row: ColumnRow) : ShownBlockGroup {
    val shownIndicesByColumn: List<MutableList<Int>> = row.columns.map { mutableListOf() }

    fun addShownBlock(index: Int, columnIndex: Int) {
        shownIndicesByColumn[columnIndex].add(index)
    }

    override fun blockStandingForGroup(blocksAtTheirIndentOnScreen: List<NoteBlock>) =
        ColumnsBlock(id = row.id, indentationLevel = row.indentationLevelOnScreen)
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

private fun columnsOnScreenOf(group: ShownColumnRow, shownBlocks: List<NoteBlock>): List<ColumnOnScreen> {
    val weights = columnWeightsOf(group.row.columns)
    return group.row.columns.mapIndexed { columnIndex, column ->
        val shownIndices = group.shownIndicesByColumn[columnIndex]
        val blocksAtTheirIndentInColumn = shownIndices.map { index ->
            val block = shownBlocks[index]
            block.withIndentationLevel((block.indentationLevel - column.baseIndentationLevel).coerceAtLeast(0))
        }
        val looks = blockLooksOf(blocksAtTheirIndentInColumn)
        ColumnOnScreen(
            id = column.id,
            weight = weights[columnIndex],
            shownBlocks = shownIndices.mapIndexed { position, index -> ShownBlock(index, shownBlocks[index], looks[position]) }
        )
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

private fun isFirstChildOfToggleOrCallout(block: NoteBlock, blockAbove: NoteBlock?): Boolean =
    (blockAbove is ToggleBlock || blockAbove is CalloutBlock) && block.indentationLevel == blockAbove.indentationLevel + 1
