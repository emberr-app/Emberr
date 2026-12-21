// Fits a row's cells, or a note's properties, into a table: the column each value moves into, the columns the table must add, and the tags that must follow.
package com.emberr.domain.database

import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DatabaseCustomProperty
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.PropertyBlock
import com.emberr.domain.model.PropertyValueType
import com.emberr.domain.model.customPropertyWithId

private const val FIRST_EXTRA_NAME_NUMBER = 2

/** A row or note fitted into a table: the table with the columns it had to add, the rewritten blocks, and tags to copy into new pools. */
data class RowMoveToTable(
    val targetSettings: DatabaseBlock,
    val rowBlocks: List<NoteBlock>,
    val tagPoolCopies: List<TagPoolCopy>
)

/** Tags a moved cell holds that must also exist in the tag pool of the column it moved into. */
data class TagPoolCopy(val fromPoolKey: String, val toPoolKey: String, val tagNames: List<String>)

/** The target table after it got the column a cell needs, and that column. */
private data class ColumnFit(val table: DatabaseBlock, val column: DatabaseColumnTarget)

/** Moves each cell with a value into the target's same column, or a same-named column of the same type, or a column added for it; empty cells stay as they are. */
fun rowMovedToTable(
    rowNoteId: String,
    rowBlocks: List<NoteBlock>,
    source: DatabaseBlock,
    target: DatabaseBlock,
    now: Long,
    newPropertyId: () -> String
): RowMoveToTable =
    valuesMovedIntoTable(rowNoteId, rowBlocks, cellsWithValuesOf(rowNoteId, rowBlocks, source), target, now, newPropertyId)

/** Turns each property of the note that holds a value into a cell of the target, matched or added like a moved row's cells; empty properties stay as they are. */
fun noteMovedIntoTable(
    noteId: String,
    noteBlocks: List<NoteBlock>,
    target: DatabaseBlock,
    now: Long,
    newPropertyId: () -> String
): RowMoveToTable =
    valuesMovedIntoTable(noteId, noteBlocks, propertiesWithValuesOf(noteBlocks), target, now, newPropertyId)

/** Puts each of the values into its fitted column of the target; a value whose cell another value already filled stays where it is. */
private fun valuesMovedIntoTable(
    rowNoteId: String,
    rowBlocks: List<NoteBlock>,
    values: List<PropertyBlock>,
    target: DatabaseBlock,
    now: Long,
    newPropertyId: () -> String
): RowMoveToTable {
    var table = target
    var blocks = rowBlocks
    val tagPoolCopies = mutableListOf<TagPoolCopy>()
    val filledCellIds = mutableSetOf<String>()
    for (cell in values) {
        val sourceColumn = cell.databaseColumn() ?: continue
        val fit = table.fitColumnFor(sourceColumn, cell, newPropertyId)
        table = fit.table
        val movedCell = cell.asCellOf(fit.column, table, rowNoteId)
        if (!filledCellIds.add(movedCell.id)) continue
        if (movedCell == cell) continue
        blocks = blocks.withCellMoved(cell, movedCell.copy(updatedAt = now), now)
        if (cell.valueType.holdsTags && cell.tagPoolKey != movedCell.tagPoolKey) {
            tagPoolCopies += TagPoolCopy(cell.tagPoolKey, movedCell.tagPoolKey, cell.tags)
        }
    }
    return RowMoveToTable(table, blocks, tagPoolCopies)
}

/** The row's live cells of the source table's columns that hold a value. */
private fun cellsWithValuesOf(rowNoteId: String, rowBlocks: List<NoteBlock>, source: DatabaseBlock): List<PropertyBlock> =
    rowBlocks.filterIsInstance<PropertyBlock>().filter { cell ->
        val column = cell.databaseColumn()
        !cell.isDeleted && column != null && column in source.columns &&
            cell.id == databaseCellBlockId(column, rowNoteId) && cell.holdsValue()
    }

/** The note's live properties that belong to a column and hold a value. */
private fun propertiesWithValuesOf(noteBlocks: List<NoteBlock>): List<PropertyBlock> =
    noteBlocks.filterIsInstance<PropertyBlock>().filter { property ->
        !property.isDeleted && property.databaseColumn() != null && property.holdsValue()
    }

/** Finds this table's column for a cell of sourceColumn, adding the column, and a property for it when needed. */
private fun DatabaseBlock.fitColumnFor(sourceColumn: DatabaseColumnTarget, cell: PropertyBlock, newPropertyId: () -> String): ColumnFit {
    if (sourceColumn !is DatabaseColumnTarget.CustomProperty) return ColumnFit(withColumnAdded(sourceColumn), sourceColumn)

    val sameProperty = customPropertyWithId(sourceColumn.propertyId)
    if (sameProperty != null && sameProperty.valueType == cell.customValueType) {
        return ColumnFit(withColumnAdded(sourceColumn), sourceColumn)
    }
    val sameNamedProperty = propertyNamed(cell.customLabel, cell.customValueType)
    if (sameNamedProperty != null) {
        val column = DatabaseColumnTarget.CustomProperty(sameNamedProperty.id)
        return ColumnFit(withColumnAdded(column), column)
    }
    val addedProperty = DatabaseCustomProperty(
        id = if (sameProperty == null) sourceColumn.propertyId else newPropertyId(),
        name = freePropertyName(cell.customLabel),
        valueType = cell.customValueType
    )
    return ColumnFit(withDatabasePropertyCreated(addedProperty), DatabaseColumnTarget.CustomProperty(addedProperty.id))
}

/** Finds the property whose name matches name, ignoring case and outer spaces, and that holds valueType. */
private fun DatabaseBlock.propertyNamed(name: String, valueType: PropertyValueType): DatabaseCustomProperty? =
    customProperties.firstOrNull { property ->
        property.name.trim().equals(name.trim(), ignoreCase = true) && property.valueType == valueType
    }

/** Returns name when no column uses it yet, otherwise the first free "name 2", "name 3" and so on. */
private fun DatabaseBlock.freePropertyName(name: String): String {
    if (!isPropertyNameTaken(name, ignoringPropertyId = null)) return name
    var number = FIRST_EXTRA_NAME_NUMBER
    while (isPropertyNameTaken("$name $number", ignoringPropertyId = null)) number++
    return "$name $number"
}

/** Rewrites the cell as the cell of column in table, keeping its value. */
private fun PropertyBlock.asCellOf(column: DatabaseColumnTarget, table: DatabaseBlock, rowNoteId: String): PropertyBlock {
    val cellId = databaseCellBlockId(column, rowNoteId)
    if (column !is DatabaseColumnTarget.CustomProperty) return copy(id = cellId)
    val property = table.customPropertyWithId(column.propertyId) ?: return copy(id = cellId)
    return copy(
        id = cellId,
        propertyType = null,
        customPropertyId = property.id,
        customLabel = property.name,
        customValueType = property.valueType
    )
}

/** Puts movedCell in place of cell, soft-deleting the old cell when its id changed so sync sees it go. */
private fun List<NoteBlock>.withCellMoved(cell: PropertyBlock, movedCell: PropertyBlock, now: Long): List<NoteBlock> {
    if (movedCell.id == cell.id) return withDatabaseCellPlaced(movedCell)
    val withOldCellDeleted = map { block -> if (block.id == cell.id) cell.copy(isDeleted = true, updatedAt = now) else block }
    return withOldCellDeleted.withDatabaseCellPlaced(movedCell)
}
