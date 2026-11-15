package com.emberr.domain.database

import com.emberr.domain.model.DEFAULT_VIEW_ID
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseCalculation
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DatabaseCustomProperty
import com.emberr.domain.model.DatabaseFilter
import com.emberr.domain.model.DatabaseFilterCondition
import com.emberr.domain.model.DatabaseSort
import com.emberr.domain.model.DatabaseView
import com.emberr.domain.model.DatabaseViewType
import com.emberr.domain.model.NOTES_COLUMN_KEY
import com.emberr.domain.model.PropertyType
import com.emberr.domain.model.PropertyValueType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DatabaseColumnsTest {

    private val statusColumn = DatabaseColumnTarget.Property(PropertyType.STATUS)
    private val dueDateColumn = DatabaseColumnTarget.Property(PropertyType.DUE_DATE)
    private val clientColumn = DatabaseColumnTarget.CustomProperty("client-id")
    private val client = DatabaseCustomProperty(id = "client-id", name = "Client", valueType = PropertyValueType.SINGLE_CHOICE)
    private val budget = DatabaseCustomProperty(id = "budget-id", name = "Budget", valueType = PropertyValueType.TEXT)

    private val database = DatabaseBlock(
        id = "block-1",
        databaseId = "database-1",
        columns = listOf(statusColumn, dueDateColumn, clientColumn),
        customProperties = listOf(client, budget),
        columnWidths = mapOf(PropertyType.STATUS.name to 200, NOTES_COLUMN_KEY to 300, "client-id" to 180),
        views = listOf(
            DatabaseView(
                id = DEFAULT_VIEW_ID,
                name = "Table",
                type = DatabaseViewType.TABLE,
                filters = listOf(
                    DatabaseFilter(id = "status-filter", target = statusColumn, condition = DatabaseFilterCondition.IS, tagName = "Done"),
                    DatabaseFilter(id = "client-filter", target = clientColumn, condition = DatabaseFilterCondition.IS, tagName = "Acme"),
                    DatabaseFilter(
                        id = "title-filter",
                        target = DatabaseColumnTarget.NotesTitle,
                        condition = DatabaseFilterCondition.CONTAINS,
                        text = "dune"
                    )
                ),
                sorts = listOf(DatabaseSort(target = statusColumn))
            )
        )
    )

    @Test
    fun theNotesColumnStartsFirstAndCanBeMovedAnywhere() {
        val notes = DatabaseColumnTarget.NotesTitle
        val notesBeforeClient = database.withColumnMovedBefore(notes, clientColumn)

        assertEquals(listOf(notes, statusColumn, dueDateColumn, clientColumn), database.columnsInTableOrder())
        assertEquals(listOf(statusColumn, dueDateColumn, notes, clientColumn), notesBeforeClient.columnsInTableOrder())
        assertEquals(listOf(statusColumn, dueDateColumn, clientColumn), notesBeforeClient.columns)
        assertEquals(listOf(statusColumn, dueDateColumn, clientColumn, notes), database.withColumnMovedBefore(notes, beforeColumn = null).columnsInTableOrder())
        assertEquals(database, notesBeforeClient.withColumnMovedBefore(notes, statusColumn))
    }

    @Test
    fun columnsCanBeMovedAndAddedAroundTheNotesColumn() {
        val notes = DatabaseColumnTarget.NotesTitle
        val tagsColumn = DatabaseColumnTarget.Property(PropertyType.TAGS)
        val notesInTheMiddle = database.withColumnMovedBefore(notes, dueDateColumn)

        assertEquals(
            listOf(clientColumn, statusColumn, notes, dueDateColumn),
            notesInTheMiddle.withColumnMovedBefore(clientColumn, statusColumn).columnsInTableOrder()
        )
        assertEquals(
            listOf(statusColumn, clientColumn, notes, dueDateColumn),
            notesInTheMiddle.withColumnMovedBefore(clientColumn, notes).columnsInTableOrder()
        )
        assertEquals(
            listOf(statusColumn, tagsColumn, notes, dueDateColumn, clientColumn),
            notesInTheMiddle.withColumnAdded(tagsColumn, beforeColumn = notes).columnsInTableOrder()
        )
    }

    @Test
    fun removingTheColumnInFrontOfNotesKeepsNotesWhereItWas() {
        val notesAfterDueDate = database.withColumnMovedBefore(DatabaseColumnTarget.NotesTitle, clientColumn)

        assertEquals(
            listOf(statusColumn, DatabaseColumnTarget.NotesTitle, clientColumn),
            notesAfterDueDate.withColumnRemoved(dueDateColumn).columnsInTableOrder()
        )
    }

    @Test
    fun removingAColumnAlsoDropsItsWidthFiltersAndSort() {
        val result = database.withColumnRemoved(statusColumn)

        assertEquals(listOf(dueDateColumn, clientColumn), result.columns)
        assertEquals(mapOf(NOTES_COLUMN_KEY to 300, "client-id" to 180), result.columnWidths)
        assertEquals(listOf("client-filter", "title-filter"), result.activeView().filters.map { it.id })
        assertEquals(emptyList(), result.activeView().sorts)
    }

    @Test
    fun removingAColumnDropsItsFiltersAndSortsFromEveryView() {
        val board = DatabaseView(
            id = "board",
            name = "Board",
            type = DatabaseViewType.BOARD,
            filters = listOf(DatabaseFilter(id = "board-filter", target = statusColumn, condition = DatabaseFilterCondition.IS_EMPTY)),
            sorts = listOf(DatabaseSort(target = statusColumn), DatabaseSort(target = dueDateColumn))
        )

        val result = database.withViewAdded(board).withColumnRemoved(statusColumn)

        val boardAfter = result.allViews().single { it.id == "board" }
        assertEquals(emptyList(), boardAfter.filters)
        assertEquals(listOf(DatabaseSort(target = dueDateColumn)), boardAfter.sorts)
    }

    @Test
    fun removingAColumnAlsoDropsItsCalculation() {
        val calculated = database.copy(
            calculations = mapOf(PropertyType.STATUS.name to DatabaseCalculation.COUNT_EMPTY, NOTES_COLUMN_KEY to DatabaseCalculation.COUNT_ALL)
        )

        val result = calculated.withColumnRemoved(statusColumn)

        assertEquals(mapOf(NOTES_COLUMN_KEY to DatabaseCalculation.COUNT_ALL), result.calculations)
    }

    @Test
    fun removingACustomColumnKeepsItsPropertyForLater() {
        val result = database.withColumnRemoved(clientColumn)

        assertEquals(listOf(statusColumn, dueDateColumn), result.columns)
        assertEquals(listOf(client, budget), result.customProperties)
        assertEquals(listOf(client, budget), result.customPropertiesNotShown())
    }

    @Test
    fun aNameIsTakenByABuiltInOrAnotherPropertyInThisDatabaseIgnoringCase() {
        assertTrue(database.isPropertyNameTaken(" status ", ignoringPropertyId = null))
        assertTrue(database.isPropertyNameTaken("CLIENT", ignoringPropertyId = null))
        assertFalse(database.isPropertyNameTaken("Client", ignoringPropertyId = "client-id"))
        assertFalse(database.isPropertyNameTaken("Kickoff", ignoringPropertyId = null))
    }
}
