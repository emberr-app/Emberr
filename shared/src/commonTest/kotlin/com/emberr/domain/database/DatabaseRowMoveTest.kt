// Checks how a row's cells, or a note's properties, fit into a table: matched columns, added columns, and tags that follow.
package com.emberr.domain.database

import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DatabaseCustomProperty
import com.emberr.domain.model.PropertyBlock
import com.emberr.domain.model.PropertyType
import com.emberr.domain.model.PropertyValueType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

private const val ROW_ID = "row"
private const val NOW = 500L

/** Checks rowMovedToTable and noteMovedIntoTable. */
class DatabaseRowMoveTest {

    /** Builds a table with the given custom properties as its columns. */
    private fun table(databaseId: String, vararg properties: DatabaseCustomProperty) = DatabaseBlock(
        id = "$databaseId-block",
        databaseId = databaseId,
        customProperties = properties.toList(),
        columns = properties.map { DatabaseColumnTarget.CustomProperty(it.id) }
    )

    /** Builds the row's cell for a custom property. */
    private fun cellOf(property: DatabaseCustomProperty, text: String = "", tags: List<String> = emptyList()) = PropertyBlock(
        id = databaseCellBlockId(DatabaseColumnTarget.CustomProperty(property.id), ROW_ID),
        customPropertyId = property.id,
        customLabel = property.name,
        customValueType = property.valueType,
        text = text,
        tags = tags,
        updatedAt = 100L
    )

    @Test
    fun aCellMovesIntoTheSameNamedColumnOfTheSameTypeAndItsTagsFollow() {
        val sourceStage = DatabaseCustomProperty("source-stage", "Stage", PropertyValueType.TAGS)
        val targetStage = DatabaseCustomProperty("target-stage", "stage", PropertyValueType.TAGS)
        val target = table("target", targetStage)
        val cell = cellOf(sourceStage, tags = listOf("Done"))

        val move = rowMovedToTable(ROW_ID, listOf(cell), table("source", sourceStage), target, NOW) { fail("no property should be added") }

        val movedCellId = databaseCellBlockId(DatabaseColumnTarget.CustomProperty("target-stage"), ROW_ID)
        val expectedCell = cell.copy(id = movedCellId, customPropertyId = "target-stage", customLabel = "stage", updatedAt = NOW)
        assertEquals(target, move.targetSettings)
        assertEquals(listOf(cell.copy(isDeleted = true, updatedAt = NOW), expectedCell), move.rowBlocks)
        assertEquals(listOf(TagPoolCopy("source-stage", "target-stage", listOf("Done"))), move.tagPoolCopies)
    }

    @Test
    fun aSameNamedColumnOfAnotherTypeAddsANumberedColumnThatKeepsTheValueAndEmptyCellsAddNothing() {
        val sourceClient = DatabaseCustomProperty("source-client", "Client", PropertyValueType.TEXT)
        val emptyNotes = DatabaseCustomProperty("source-notes", "Notes", PropertyValueType.TEXT)
        val targetClient = DatabaseCustomProperty("target-client", "Client", PropertyValueType.NUMBER)
        val cell = cellOf(sourceClient, text = "Acme")

        val move = rowMovedToTable(
            ROW_ID,
            listOf(cell, cellOf(emptyNotes)),
            table("source", sourceClient, emptyNotes),
            table("target", targetClient),
            NOW
        ) { fail("the source id is free in the target") }

        val addedClient = DatabaseCustomProperty("source-client", "Client 2", PropertyValueType.TEXT)
        assertEquals(listOf(targetClient, addedClient), move.targetSettings.customProperties)
        assertTrue(DatabaseColumnTarget.CustomProperty("source-client") in move.targetSettings.columns)
        assertEquals(cell.copy(customLabel = "Client 2", updatedAt = NOW), move.rowBlocks.first())
        assertEquals(emptyList(), move.tagPoolCopies)
    }

    @Test
    fun aNotesPropertyBecomesItsCellAndASecondPropertyForTheSameColumnStaysAsItWas() {
        val firstPhone = PropertyBlock(id = "first-phone", propertyType = PropertyType.PHONE, text = "555", updatedAt = 100L)
        val secondPhone = PropertyBlock(id = "second-phone", propertyType = PropertyType.PHONE, text = "777", updatedAt = 100L)

        val move = noteMovedIntoTable(ROW_ID, listOf(firstPhone, secondPhone), table("target"), NOW) { fail("no property should be added") }

        val phoneColumn = DatabaseColumnTarget.Property(PropertyType.PHONE)
        val phoneCell = firstPhone.copy(id = databaseCellBlockId(phoneColumn, ROW_ID), updatedAt = NOW)
        assertEquals(listOf(firstPhone.copy(isDeleted = true, updatedAt = NOW), secondPhone, phoneCell), move.rowBlocks)
        assertEquals(listOf<DatabaseColumnTarget>(phoneColumn), move.targetSettings.columns)
    }
}
