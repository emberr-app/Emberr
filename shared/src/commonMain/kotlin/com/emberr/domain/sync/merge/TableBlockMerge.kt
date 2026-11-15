package com.emberr.domain.sync.merge

import com.emberr.domain.model.InlineSpan
import com.emberr.domain.model.TableBlock
import com.emberr.domain.model.TableCellStyle
import com.emberr.domain.sync.merge.BlockTextMerge.TextWithSpans
import com.emberr.domain.table.effectiveColumnIds
import com.emberr.domain.table.effectiveRowIds
import com.emberr.domain.table.hasStoredIds

object TableBlockMerge {

    private data class Cell(val text: String, val spans: List<InlineSpan>)

    private val emptyCell = Cell(text = "", spans = emptyList())

    private class TableSide(val table: TableBlock) {
        val rowIds = table.effectiveRowIds()
        val columnIds = table.effectiveColumnIds()
        private val rowIndexById = rowIds.withIndex().associate { it.value to it.index }
        private val columnIndexById = columnIds.withIndex().associate { it.value to it.index }

        fun hasRow(rowId: String) = rowId in rowIndexById

        fun hasColumn(columnId: String) = columnId in columnIndexById

        fun hasCell(rowId: String, columnId: String) = hasRow(rowId) && hasColumn(columnId)

        fun cell(rowId: String, columnId: String): Cell? {
            val rowIndex = rowIndexById[rowId] ?: return null
            val columnIndex = columnIndexById[columnId] ?: return null
            return Cell(
                text = table.rows.getOrNull(rowIndex)?.getOrNull(columnIndex).orEmpty(),
                spans = table.cellSpans["$rowIndex:$columnIndex"].orEmpty()
            )
        }

        fun cellStyle(rowId: String, columnId: String): TableCellStyle? {
            val rowIndex = rowIndexById[rowId] ?: return null
            val columnIndex = columnIndexById[columnId] ?: return null
            return table.cellStyles["$rowIndex:$columnIndex"]
        }

        fun rowStyle(rowId: String): TableCellStyle? = rowIndexById[rowId]?.let { table.rowStyles["$it"] }

        fun columnStyle(columnId: String): TableCellStyle? = columnIndexById[columnId]?.let { table.columnStyles["$it"] }

        fun rowChangedSince(base: TableSide, rowId: String): Boolean {
            if (!base.hasRow(rowId)) return true
            if (rowStyle(rowId) != base.rowStyle(rowId)) return true
            return columnIds.any { columnId ->
                cell(rowId, columnId) != (base.cell(rowId, columnId) ?: emptyCell) ||
                    cellStyle(rowId, columnId) != base.cellStyle(rowId, columnId)
            }
        }

        fun columnChangedSince(base: TableSide, columnId: String): Boolean {
            if (!base.hasColumn(columnId)) return true
            if (columnStyle(columnId) != base.columnStyle(columnId)) return true
            return rowIds.any { rowId ->
                cell(rowId, columnId) != (base.cell(rowId, columnId) ?: emptyCell) ||
                    cellStyle(rowId, columnId) != base.cellStyle(rowId, columnId)
            }
        }
    }

    fun merge(base: TableBlock, local: TableBlock, remote: TableBlock): TableBlock? {
        if (local.isDeleted || remote.isDeleted) return null
        if (local.updatedAt <= base.updatedAt || remote.updatedAt <= base.updatedAt) return null
        if (!idsCanBeTrusted(base, local) || !idsCanBeTrusted(base, remote)) return null

        val localIsNewer = if (local.updatedAt != remote.updatedAt) {
            local.updatedAt > remote.updatedAt
        } else {
            local.rows.toString() > remote.rows.toString()
        }
        val baseSide = TableSide(base)
        val newerSide = TableSide(if (localIsNewer) local else remote)
        val olderSide = TableSide(if (localIsNewer) remote else local)

        val rowIds = mergedLineIds(
            baseIds = baseSide.rowIds,
            newerIds = newerSide.rowIds,
            olderIds = olderSide.rowIds,
            newerChanged = { newerSide.rowChangedSince(baseSide, it) },
            olderChanged = { olderSide.rowChangedSince(baseSide, it) }
        )
        val columnIds = mergedLineIds(
            baseIds = baseSide.columnIds,
            newerIds = newerSide.columnIds,
            olderIds = olderSide.columnIds,
            newerChanged = { newerSide.columnChangedSince(baseSide, it) },
            olderChanged = { olderSide.columnChangedSince(baseSide, it) }
        )

        val cells = rowIds.map { rowId ->
            columnIds.map { columnId -> mergedCell(rowId, columnId, baseSide, newerSide, olderSide) }
        }
        val cellStyles = HashMap<String, TableCellStyle>()
        val cellSpans = HashMap<String, List<InlineSpan>>()
        val rowStyles = HashMap<String, TableCellStyle>()
        val columnStyles = HashMap<String, TableCellStyle>()
        rowIds.forEachIndexed { rowIndex, rowId ->
            mergedStyle(
                hasInNewer = newerSide.hasRow(rowId),
                hasInOlder = olderSide.hasRow(rowId),
                base = baseSide.rowStyle(rowId),
                newer = newerSide.rowStyle(rowId),
                older = olderSide.rowStyle(rowId)
            )?.let { rowStyles["$rowIndex"] = it }
            columnIds.forEachIndexed { columnIndex, columnId ->
                val key = "$rowIndex:$columnIndex"
                mergedStyle(
                    hasInNewer = newerSide.hasCell(rowId, columnId),
                    hasInOlder = olderSide.hasCell(rowId, columnId),
                    base = baseSide.cellStyle(rowId, columnId),
                    newer = newerSide.cellStyle(rowId, columnId),
                    older = olderSide.cellStyle(rowId, columnId)
                )?.let { cellStyles[key] = it }
                val spans = cells[rowIndex][columnIndex].spans
                if (spans.isNotEmpty()) cellSpans[key] = spans
            }
        }
        columnIds.forEachIndexed { columnIndex, columnId ->
            mergedStyle(
                hasInNewer = newerSide.hasColumn(columnId),
                hasInOlder = olderSide.hasColumn(columnId),
                base = baseSide.columnStyle(columnId),
                newer = newerSide.columnStyle(columnId),
                older = olderSide.columnStyle(columnId)
            )?.let { columnStyles["$columnIndex"] = it }
        }

        val newerTable = newerSide.table
        val merged = newerTable.copy(
            rows = cells.map { row -> row.map { it.text } },
            rowIds = rowIds,
            columnIds = columnIds,
            cellStyles = cellStyles,
            cellSpans = cellSpans,
            rowStyles = rowStyles,
            columnStyles = columnStyles,
            updatedAt = maxOf(local.updatedAt, remote.updatedAt) + 1
        )
        if (merged.copy(updatedAt = newerTable.updatedAt) == newerTable) return null
        return merged
    }

    private fun idsCanBeTrusted(base: TableBlock, side: TableBlock): Boolean {
        if (side.hasStoredIds()) return true
        val gridIsTheSameShape = side.rows.size == base.rows.size &&
            (side.rows.firstOrNull()?.size ?: 0) == (base.rows.firstOrNull()?.size ?: 0)
        return !base.hasStoredIds() && gridIsTheSameShape
    }

    private fun mergedLineIds(
        baseIds: List<String>,
        newerIds: List<String>,
        olderIds: List<String>,
        newerChanged: (String) -> Boolean,
        olderChanged: (String) -> Boolean
    ): List<String> {
        val baseIdSet = baseIds.toSet()
        val newerIdSet = newerIds.toSet()
        val olderIdSet = olderIds.toSet()
        val keptNewerIds = newerIds.filter { it in olderIdSet || it !in baseIdSet || newerChanged(it) }
        val keptOlderIds = olderIds.filter { it in newerIdSet || it !in baseIdSet || olderChanged(it) }

        val newerWasReordered = newerIds.filter { it in baseIdSet } != baseIds.filter { it in newerIdSet }
        val olderWasReordered = olderIds.filter { it in baseIdSet } != baseIds.filter { it in olderIdSet }
        val (leadingIds, followingIds) = if (olderWasReordered && !newerWasReordered) {
            keptOlderIds to keptNewerIds
        } else {
            keptNewerIds to keptOlderIds
        }

        val result = leadingIds.toMutableList()
        val placedIds = leadingIds.toHashSet()
        followingIds.forEachIndexed { index, id ->
            if (id in placedIds) return@forEachIndexed
            val precedingId = followingIds.subList(0, index).lastOrNull { it in placedIds }
            val insertAt = if (precedingId == null) 0 else result.indexOf(precedingId) + 1
            result.add(insertAt, id)
            placedIds += id
        }
        return result
    }

    private fun mergedCell(rowId: String, columnId: String, base: TableSide, newer: TableSide, older: TableSide): Cell {
        val baseCell = base.cell(rowId, columnId)
        val newerCell = newer.cell(rowId, columnId)
        val olderCell = older.cell(rowId, columnId)
        return when {
            newerCell == null -> olderCell ?: emptyCell
            olderCell == null -> newerCell
            baseCell == null -> newerCell
            newerCell == olderCell -> newerCell
            newerCell == baseCell -> olderCell
            olderCell == baseCell -> newerCell
            newerCell.text == olderCell.text -> newerCell
            else -> BlockTextMerge.mergeText(
                base = TextWithSpans(baseCell.text, baseCell.spans),
                newer = TextWithSpans(newerCell.text, newerCell.spans),
                older = TextWithSpans(olderCell.text, olderCell.spans)
            )?.let { Cell(it.text, it.spans) } ?: newerCell
        }
    }

    private fun mergedStyle(
        hasInNewer: Boolean,
        hasInOlder: Boolean,
        base: TableCellStyle?,
        newer: TableCellStyle?,
        older: TableCellStyle?
    ): TableCellStyle? = when {
        !hasInNewer -> older
        !hasInOlder -> newer
        newer == older -> newer
        newer == base -> older
        older == base -> newer
        else -> newer
    }
}
