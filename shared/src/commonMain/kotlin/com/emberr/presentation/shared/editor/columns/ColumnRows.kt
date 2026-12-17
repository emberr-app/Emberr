// Finds the rows of columns to draw side by side, with the rows inside Callout 2 boxes in their columns.
package com.emberr.presentation.shared.editor.columns

import androidx.compose.runtime.Immutable
import com.emberr.domain.model.ColumnBlock
import com.emberr.domain.model.ColumnsBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.outermostColumnRowAboveEachBlock

/** A row of columns as saved, with its columns in order. */
@Immutable
data class ColumnRow(
    val id: String,
    val indentationLevel: Int,
    val columns: List<SavedColumn>
)

/** One column of a row: every block inside it, including those of the inner rows it holds. */
@Immutable
data class SavedColumn(
    val id: String,
    val widthShare: Float?,
    val baseIndentationLevel: Int,
    val blockIds: List<String>,
    val innerRows: List<ColumnRow>
)

/** Finds the rows on the page, each with the inner rows in its columns. */
fun outermostColumnRowsOf(blocks: List<NoteBlock>): List<ColumnRow> = columnRowsOf(blocks, findsInnerRows = true)

/** Finds the outermost rows in these blocks, and their inner rows only when asked, so rows are drawn at most two deep. */
private fun columnRowsOf(blocks: List<NoteBlock>, findsInnerRows: Boolean): List<ColumnRow> {
    val rows = mutableListOf<OpenColumnRow>()
    blocks.outermostColumnRowAboveEachBlock().forEachIndexed { index, outermostRowAbove ->
        val block = blocks[index]
        when {
            outermostRowAbove != null -> rows.last().add(block)
            block is ColumnsBlock && !block.isDeleted -> rows += OpenColumnRow(block)
        }
    }
    return rows.map { it.finished(findsInnerRows) }
}

/** A row being collected block by block, in the order the blocks are saved. */
private class OpenColumnRow(val marker: ColumnsBlock) {
    private val columnMarkers = mutableListOf<ColumnBlock>()
    private val blocksByColumn = mutableListOf<MutableList<NoteBlock>>()

    /** Starts a new column at a column marker of this row, or adds the block to the last column. */
    fun add(block: NoteBlock) {
        if (block is ColumnBlock && block.indentationLevel == marker.indentationLevel + 1) {
            columnMarkers += block
            blocksByColumn += mutableListOf<NoteBlock>()
        } else {
            blocksByColumn.lastOrNull()?.add(block)
        }
    }

    /** Builds the finished row, looking for inner rows in each column when asked. */
    fun finished(findsInnerRows: Boolean) = ColumnRow(
        id = marker.id,
        indentationLevel = marker.indentationLevel,
        columns = columnMarkers.mapIndexed { index, column ->
            val blocksInColumn = blocksByColumn[index]
            SavedColumn(
                id = column.id,
                widthShare = column.widthShare,
                baseIndentationLevel = column.indentationLevel + 1,
                blockIds = blocksInColumn.map { it.id },
                innerRows = if (findsInnerRows) columnRowsOf(blocksInColumn, findsInnerRows = false) else emptyList()
            )
        }
    )
}
