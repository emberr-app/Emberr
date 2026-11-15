package com.emberr.domain.table

import com.emberr.domain.model.TableBlock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

private const val POSITION_ROW_ID_PREFIX = "row-"
private const val POSITION_COLUMN_ID_PREFIX = "column-"

fun TableBlock.effectiveRowIds(): List<String> =
    if (rowIds.size == rows.size && rowIds.distinct().size == rowIds.size) {
        rowIds
    } else {
        rows.indices.map { "$POSITION_ROW_ID_PREFIX$it" }
    }

fun TableBlock.columnCount(): Int = rows.firstOrNull()?.size ?: 0

fun TableBlock.effectiveColumnIds(): List<String> {
    val columnTotal = columnCount()
    return if (columnIds.size == columnTotal && columnIds.distinct().size == columnIds.size) {
        columnIds
    } else {
        (0 until columnTotal).map { "$POSITION_COLUMN_ID_PREFIX$it" }
    }
}

fun TableBlock.hasValidStoredIds(): Boolean = rowIds == effectiveRowIds() && columnIds == effectiveColumnIds()

@OptIn(ExperimentalUuidApi::class)
fun newTableLineId(): String = Uuid.random().toString()

fun <Item> List<Item>.withSwapped(firstIndex: Int, secondIndex: Int): List<Item> =
    toMutableList().also { swapped ->
        swapped[firstIndex] = this[secondIndex]
        swapped[secondIndex] = this[firstIndex]
    }

fun TableBlock.withShape(newRows: List<List<String>>, newRowIds: List<String>, newColumnIds: List<String>): TableBlock {
    val newIndexOfOldRow = effectiveRowIds().map { oldRowId -> newRowIds.indexOf(oldRowId) }
    val newIndexOfOldColumn = effectiveColumnIds().map { oldColumnId -> newColumnIds.indexOf(oldColumnId) }
    return copy(
        rows = newRows,
        rowIds = newRowIds,
        columnIds = newColumnIds,
        cellStyles = cellStyles.withCellKeysMoved(newIndexOfOldRow, newIndexOfOldColumn),
        cellSpans = cellSpans.withCellKeysMoved(newIndexOfOldRow, newIndexOfOldColumn),
        rowStyles = rowStyles.withLineKeysMoved(newIndexOfOldRow),
        columnStyles = columnStyles.withLineKeysMoved(newIndexOfOldColumn)
    )
}

private fun <Value> Map<String, Value>.withCellKeysMoved(
    newIndexOfOldRow: List<Int>,
    newIndexOfOldColumn: List<Int>
): Map<String, Value> =
    entries.mapNotNull { (cellKey, value) ->
        val oldRowIndex = cellKey.substringBefore(':').toIntOrNull() ?: return@mapNotNull cellKey to value
        val oldColumnIndex = cellKey.substringAfter(':').toIntOrNull() ?: return@mapNotNull cellKey to value
        val newRowIndex = newIndexOfOldRow.getOrNull(oldRowIndex)?.takeIf { it >= 0 } ?: return@mapNotNull null
        val newColumnIndex = newIndexOfOldColumn.getOrNull(oldColumnIndex)?.takeIf { it >= 0 } ?: return@mapNotNull null
        "$newRowIndex:$newColumnIndex" to value
    }.toMap()

private fun <Value> Map<String, Value>.withLineKeysMoved(newIndexOfOldLine: List<Int>): Map<String, Value> =
    entries.mapNotNull { (lineKey, value) ->
        val oldLineIndex = lineKey.toIntOrNull() ?: return@mapNotNull lineKey to value
        val newLineIndex = newIndexOfOldLine.getOrNull(oldLineIndex)?.takeIf { it >= 0 } ?: return@mapNotNull null
        "$newLineIndex" to value
    }.toMap()
