package com.emberr.presentation.shared.editor.columns

import androidx.compose.runtime.Immutable
import com.emberr.domain.model.ColumnBlock
import com.emberr.domain.model.ColumnsBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.withIndentationLevel

private const val HIDDEN_INDENT_STEPS_PER_ROW = 2

@Immutable
data class ColumnRowsOnScreen(
    val hiddenIndentStepsByBlockId: Map<String, Int> = emptyMap(),
    val idsOfBlocksAfterTheFirstInTheirRow: Set<String> = emptySet(),
    val rows: List<ColumnRow> = emptyList()
)

val NoColumnRowsOnScreen = ColumnRowsOnScreen()

fun columnRowsOnScreenOf(blocks: List<NoteBlock>): ColumnRowsOnScreen {
    if (blocks.none { it is ColumnsBlock && !it.isDeleted }) return NoColumnRowsOnScreen
    val hiddenIndentStepsByBlockId = HashMap<String, Int>()
    val idsOfBlocksAfterTheFirstInTheirRow = HashSet<String>()
    val idsOfRowsWithTheirFirstBlockFound = HashSet<String>()
    val rowsAroundCurrentBlock = ArrayDeque<NoteBlock>()
    for (block in blocks) {
        if (block.isDeleted) continue
        while (rowsAroundCurrentBlock.isNotEmpty() && block.indentationLevel <= rowsAroundCurrentBlock.last().indentationLevel) {
            rowsAroundCurrentBlock.removeLast()
        }
        if (block is ColumnsBlock) rowsAroundCurrentBlock.addLast(block)
        val outermostRow = rowsAroundCurrentBlock.firstOrNull()
        if (outermostRow == null || block is ColumnsBlock || block is ColumnBlock) continue
        hiddenIndentStepsByBlockId[block.id] = HIDDEN_INDENT_STEPS_PER_ROW * rowsAroundCurrentBlock.size
        val isFirstBlockOfRow = idsOfRowsWithTheirFirstBlockFound.add(outermostRow.id)
        if (!isFirstBlockOfRow) idsOfBlocksAfterTheFirstInTheirRow += block.id
    }
    return ColumnRowsOnScreen(hiddenIndentStepsByBlockId, idsOfBlocksAfterTheFirstInTheirRow, outermostColumnRowsOf(blocks))
}

fun List<NoteBlock>.atTheirIndentOnScreen(columnRows: ColumnRowsOnScreen): List<NoteBlock> {
    if (columnRows.hiddenIndentStepsByBlockId.isEmpty()) return this
    return map { block ->
        val hiddenSteps = columnRows.hiddenIndentStepsByBlockId[block.id] ?: return@map block
        block.withIndentationLevel(block.indentationLevel - hiddenSteps)
    }
}
