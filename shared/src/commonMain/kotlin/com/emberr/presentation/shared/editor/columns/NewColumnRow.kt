package com.emberr.presentation.shared.editor.columns

import com.emberr.domain.model.ColumnBlock
import com.emberr.domain.model.ColumnsBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.TextBlock

class NewColumnRow(val blocks: List<NoteBlock>, val firstEmptyLineId: String)

fun newColumnRow(
    columnCount: Int,
    indentationLevel: Int,
    isPinned: Boolean,
    now: Long,
    newBlockId: () -> String
): NewColumnRow {
    val rowMarker = ColumnsBlock(id = newBlockId(), indentationLevel = indentationLevel, isPinned = isPinned, updatedAt = now)
    val columns = List(columnCount) {
        listOf(
            ColumnBlock(id = newBlockId(), indentationLevel = indentationLevel + 1, isPinned = isPinned, updatedAt = now),
            TextBlock(id = newBlockId(), text = "", indentationLevel = indentationLevel + 2, isPinned = isPinned, updatedAt = now)
        )
    }
    return NewColumnRow(
        blocks = listOf(rowMarker) + columns.flatten(),
        firstEmptyLineId = columns.first().last().id
    )
}
