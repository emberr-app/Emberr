package com.emberr.presentation.shared.editor.columns

import androidx.compose.runtime.Immutable
import com.emberr.domain.model.ColumnsBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.columnMarkersAboveEachBlock
import com.emberr.domain.model.hasColumnRows
import com.emberr.domain.model.isColumnMarker
import com.emberr.domain.model.withIndentationLevel

@Immutable
data class NoteColumnLayout(
    val columnIndentStepsByBlockId: Map<String, Int> = emptyMap(),
    val idsOfBlocksWithoutPinIcon: Set<String> = emptySet(),
    val rows: List<ColumnRow> = emptyList()
)

val EmptyNoteColumnLayout = NoteColumnLayout()

fun noteColumnLayoutOf(blocks: List<NoteBlock>, drawsRowsSideBySide: Boolean): NoteColumnLayout {
    if (!blocks.hasColumnRows()) return EmptyNoteColumnLayout
    val columnIndentStepsByBlockId = HashMap<String, Int>()
    val idsOfBlocksWithoutPinIcon = HashSet<String>()
    val idsOfRowsWithTheirFirstBlockFound = HashSet<String>()
    blocks.columnMarkersAboveEachBlock().forEachIndexed { index, markersAbove ->
        val block = blocks[index]
        val outermostRow = markersAbove.firstOrNull { it is ColumnsBlock }
        if (outermostRow == null || block.isColumnMarker()) return@forEachIndexed
        columnIndentStepsByBlockId[block.id] = markersAbove.size
        val isFirstBlockOfRow = idsOfRowsWithTheirFirstBlockFound.add(outermostRow.id)
        if (!isFirstBlockOfRow) idsOfBlocksWithoutPinIcon += block.id
    }
    val rows = if (drawsRowsSideBySide) outermostColumnRowsOf(blocks) else emptyList()
    return NoteColumnLayout(columnIndentStepsByBlockId, idsOfBlocksWithoutPinIcon, rows)
}

fun List<NoteBlock>.withColumnIndentsHidden(layout: NoteColumnLayout): List<NoteBlock> {
    if (layout.columnIndentStepsByBlockId.isEmpty()) return this
    return map { block ->
        val hiddenSteps = layout.columnIndentStepsByBlockId[block.id] ?: return@map block
        block.withIndentationLevel(block.indentationLevel - hiddenSteps)
    }
}
