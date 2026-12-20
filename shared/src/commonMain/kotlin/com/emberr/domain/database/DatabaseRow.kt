// One row of a database block as views show it: its note, title, cells and formula results.
package com.emberr.domain.database

import androidx.compose.runtime.Immutable
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.PropertyBlock
import com.emberr.domain.model.valueAsText

/** One row of a database: its note's title, times, icon, cover and first image, and its cells. */
@Immutable
data class DatabaseRow(
    val noteId: String,
    val title: String,
    val createdAt: Long,
    val cellsByColumn: Map<DatabaseColumnTarget, PropertyBlock>,
    val lastEditedAt: Long = createdAt,
    val icon: String? = null,
    val coverImagePath: String? = null,
    val firstImagePath: String? = null,
    val formulaResults: Map<DatabaseColumnTarget, FormulaValue> = emptyMap(),
    val personNamesById: Map<String, String> = emptyMap()
) {
    fun cell(column: DatabaseColumnTarget): PropertyBlock? = cellsByColumn[column]

    fun cellText(column: DatabaseColumnTarget): String = cell(column)?.valueAsText { personNamesById[it] }.orEmpty()

    fun livePersonNoteIdsAt(column: DatabaseColumnTarget): List<String> =
        cell(column)?.personNoteIds.orEmpty().filter { it in personNamesById }

    fun formulaResult(column: DatabaseColumnTarget): FormulaValue? = formulaResults[column]
}

/** Returns the row whose note id is [noteId], or null when there is no id or no such row. */
fun List<DatabaseRow>.rowWithId(noteId: String?): DatabaseRow? {
    if (noteId == null) return null
    return firstOrNull { row -> row.noteId == noteId }
}

/** Returns these rows with [shownRow] in place of the row with the same note id, or unchanged when [shownRow] is null. */
fun List<DatabaseRow>.withRowShownAs(shownRow: DatabaseRow?): List<DatabaseRow> {
    if (shownRow == null) return this
    return map { row -> if (row.noteId == shownRow.noteId) shownRow else row }
}

/** Returns these rows with [row] placed at [index], taken out of its old place first if it was in the list. */
fun List<DatabaseRow>.withRowAt(row: DatabaseRow, index: Int): List<DatabaseRow> {
    val otherRows = filter { other -> other.noteId != row.noteId }.toMutableList()
    otherRows.add(index.coerceIn(0, otherRows.size), row)
    return otherRows
}

/** Builds a row from its note's details and blocks, keeping only the live cells of the database's columns. */
fun buildDatabaseRow(
    noteId: String,
    title: String,
    createdAt: Long,
    blocks: List<NoteBlock>,
    lastEditedAt: Long = createdAt,
    icon: String? = null,
    coverImagePath: String? = null,
    firstImagePath: String? = null,
    personNamesById: Map<String, String> = emptyMap()
): DatabaseRow {
    val liveCellsByColumn = blocks.mapNotNull { block ->
        val cell = block as? PropertyBlock ?: return@mapNotNull null
        if (cell.isDeleted) return@mapNotNull null
        val column = cell.databaseColumn() ?: return@mapNotNull null
        if (cell.id != databaseCellBlockId(column, noteId)) return@mapNotNull null
        column to cell
    }.toMap()
    return DatabaseRow(
        noteId = noteId,
        title = title,
        createdAt = createdAt,
        cellsByColumn = liveCellsByColumn,
        lastEditedAt = lastEditedAt,
        icon = icon,
        coverImagePath = coverImagePath,
        firstImagePath = firstImagePath,
        personNamesById = personNamesById
    )
}

fun PropertyBlock.databaseColumn(): DatabaseColumnTarget? {
    val builtInType = propertyType
    val customId = customPropertyId
    return when {
        builtInType != null -> DatabaseColumnTarget.Property(builtInType)
        customId != null -> DatabaseColumnTarget.CustomProperty(customId)
        else -> null
    }
}
