package com.emberr.domain.database

import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DatabaseCustomProperty
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.PropertyBlock
import com.emberr.domain.model.PropertyType
import com.emberr.domain.model.PropertyValueType
import com.emberr.domain.model.TextBlock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class DatabaseCellsTest {

    private val rowNoteId = "row-1"
    private val statusColumn = DatabaseColumnTarget.Property(PropertyType.STATUS)
    private val nameColumn = DatabaseColumnTarget.Property(PropertyType.NAME)
    private val phoneColumn = DatabaseColumnTarget.Property(PropertyType.PHONE)
    private val clientColumn = DatabaseColumnTarget.CustomProperty("client-id")

    private val database = DatabaseBlock(
        id = "block-1",
        databaseId = "database-1",
        columns = listOf(statusColumn, clientColumn, nameColumn),
        customProperties = listOf(DatabaseCustomProperty(id = "client-id", name = "Client", valueType = PropertyValueType.TEXT))
    )

    private fun cell(column: DatabaseColumnTarget.Property, text: String = "", isDeleted: Boolean = false, updatedAt: Long = 100L) =
        PropertyBlock(
            id = databaseCellBlockId(column, rowNoteId),
            propertyType = column.propertyType,
            text = text,
            isDeleted = isDeleted,
            updatedAt = updatedAt
        )

    private fun clientCell(text: String = "", label: String = "Client", isDeleted: Boolean = false, updatedAt: Long = 100L) =
        PropertyBlock(
            id = "client-id-row-1",
            customPropertyId = "client-id",
            customLabel = label,
            customValueType = PropertyValueType.TEXT,
            text = text,
            isDeleted = isDeleted,
            updatedAt = updatedAt
        )

    @Test
    fun aCellBlockIdIsBuiltFromTheColumnAndTheRow() {
        assertEquals("status-row-1", databaseCellBlockId(statusColumn, rowNoteId))
        assertEquals("due_date-row-1", databaseCellBlockId(DatabaseColumnTarget.Property(PropertyType.DUE_DATE), rowNoteId))
        assertEquals("client-id-row-1", databaseCellBlockId(clientColumn, rowNoteId))
    }

    @Test
    fun showingAColumnKeepsACellThatIsAlreadyThere() {
        val blocks = listOf<NoteBlock>(cell(nameColumn, text = "Ada"))

        assertSame(blocks, blocks.withDatabaseColumnShown(database, nameColumn, rowNoteId, now = 500L))
    }

    @Test
    fun showingAColumnAgainAfterItWasRemovedStartsEmptyInTheSamePlace() {
        val body = TextBlock(id = "body", updatedAt = 100L)
        val blocks = listOf(clientCell(text = "Acme", isDeleted = true), body)

        val result = blocks.withDatabaseColumnShown(database, clientColumn, rowNoteId, now = 500L)

        assertEquals(listOf(clientCell(updatedAt = 500L), body), result)
    }

    @Test
    fun aRowShowsOnlyItsLiveCellsIncludingCustomOnes() {
        val liveName = cell(nameColumn, text = "Ada")
        val liveClient = clientCell(text = "Acme")
        val blocks = listOf(
            liveName,
            liveClient,
            cell(phoneColumn, text = "555", isDeleted = true),
            PropertyBlock(id = "added-by-hand", propertyType = PropertyType.STATUS, tags = listOf("Done")),
            PropertyBlock(id = "global-custom", customPropertyId = "global-id", customLabel = "Budget", text = "10"),
            TextBlock(id = "body", text = "hello")
        )

        val row = buildDatabaseRow(noteId = rowNoteId, title = "Dune", createdAt = 42L, blocks = blocks)

        assertEquals(DatabaseRow(rowNoteId, "Dune", 42L, mapOf(nameColumn to liveName, clientColumn to liveClient)), row)
    }
}
