package com.emberr.presentation.shared.editor.columns

import androidx.compose.runtime.Immutable
import com.emberr.domain.model.ColumnBlock
import com.emberr.domain.model.ColumnsBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.outermostColumnRowAboveEachBlock

@Immutable
data class ColumnRow(
    val id: String,
    val indentationLevel: Int,
    val columns: List<SavedColumn>
)

@Immutable
data class SavedColumn(
    val id: String,
    val widthShare: Float?,
    val baseIndentationLevel: Int,
    val blockIds: List<String>
)

fun outermostColumnRowsOf(blocks: List<NoteBlock>): List<ColumnRow> {
    val rows = mutableListOf<OpenColumnRow>()
    blocks.outermostColumnRowAboveEachBlock().forEachIndexed { index, outermostRowAbove ->
        val block = blocks[index]
        when {
            outermostRowAbove != null -> rows.last().add(block)
            block is ColumnsBlock && !block.isDeleted -> rows += OpenColumnRow(block)
        }
    }
    return rows.map { it.finished() }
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
        indentationLevel = marker.indentationLevel,
        columns = columnMarkers.mapIndexed { index, column ->
            SavedColumn(
                id = column.id,
                widthShare = column.widthShare,
                baseIndentationLevel = column.indentationLevel + 1,
                blockIds = blockIdsByColumn[index].toList()
            )
        }
    )
}
