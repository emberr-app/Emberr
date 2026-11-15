package com.emberr.domain.database

import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DatabaseDateGrouping
import com.emberr.domain.model.DatabaseView
import com.emberr.domain.model.DatabaseViewType
import com.emberr.domain.model.PropertyBlock
import com.emberr.domain.model.PropertyType
import com.emberr.domain.model.PropertyValueType
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class DatabaseBoardTest {
    private val statusColumn = DatabaseColumnTarget.Property(PropertyType.STATUS)
    private val tagsColumn = DatabaseColumnTarget.Property(PropertyType.TAGS)
    private val dueDateColumn = DatabaseColumnTarget.Property(PropertyType.DUE_DATE)
    private val checkboxColumn = DatabaseColumnTarget.Property(PropertyType.CHECKBOX)

    private val board = DatabaseView(id = "board", name = "Board", type = DatabaseViewType.BOARD)

    private fun row(
        noteId: String,
        status: String? = null,
        tags: List<String> = emptyList(),
        dueDate: LocalDate? = null,
        checked: Boolean? = null
    ): DatabaseRow {
        val cells = listOfNotNull(
            status?.let { statusColumn to PropertyBlock(id = "status-$noteId", propertyType = PropertyType.STATUS, tags = listOf(it)) },
            tags.takeIf { it.isNotEmpty() }?.let { tagsColumn to PropertyBlock(id = "tags-$noteId", propertyType = PropertyType.TAGS, tags = it) },
            dueDate?.let { dueDateColumn to PropertyBlock(id = "due_date-$noteId", propertyType = PropertyType.DUE_DATE, date = it) },
            checked?.let { checkboxColumn to PropertyBlock(id = "checkbox-$noteId", propertyType = PropertyType.CHECKBOX, isChecked = it) }
        )
        return DatabaseRow(noteId = noteId, title = noteId, createdAt = 0L, cellsByColumn = cells.toMap())
    }

    private fun List<DatabaseBoardGroup>.summary(): List<Pair<String, List<String>>> = map { group -> group.key to group.rows.map { it.noteId } }

    @Test
    fun statusGroupsFollowTheSavedOptionsThenOptionsOnlyRowsUseThenNoValue() {
        val rows = listOf(row("a", status = "Done"), row("b", status = "Blocked"), row("c"), row("d", status = "done"))

        val groups = boardGroups(rows, statusColumn, PropertyValueType.SINGLE_CHOICE, listOf("To do", "Done"), DatabaseDateGrouping.MONTH)

        assertEquals(
            listOf("to do" to emptyList(), "done" to listOf("a", "d"), "blocked" to listOf("b"), NO_VALUE_GROUP_KEY to listOf("c")),
            groups.summary()
        )
    }

    @Test
    fun peopleGroupsAreSortedByNameSkipPeopleWhoAreGoneAndMovingSwapsThePerson() {
        val peopleColumn = DatabaseColumnTarget.Property(PropertyType.PEOPLE)
        val personNamesById = mapOf("ada-id" to "Ada", "bob-id" to "Bob")
        fun peopleRow(noteId: String, vararg personNoteIds: String) = DatabaseRow(
            noteId = noteId,
            title = noteId,
            createdAt = 0L,
            cellsByColumn = mapOf(
                peopleColumn to PropertyBlock(id = "people-$noteId", propertyType = PropertyType.PEOPLE, personNoteIds = personNoteIds.toList())
            ),
            personNamesById = personNamesById
        )
        val rows = listOf(peopleRow("both", "bob-id", "ada-id"), peopleRow("gone", "trashed-id"), peopleRow("bob", "bob-id"))

        val groups = boardGroups(rows, peopleColumn, PropertyValueType.PERSON, emptyList(), DatabaseDateGrouping.MONTH)

        assertEquals(
            listOf("person-ada-id" to listOf("both"), "person-bob-id" to listOf("both", "bob"), NO_VALUE_GROUP_KEY to listOf("gone")),
            groups.summary()
        )
        val movedCell = rows[0].cell(peopleColumn)!!.movedBetweenGroups(from = groups[1].value, to = DatabaseBoardGroupValue.Person("carl-id", "Carl"))
        assertEquals(listOf("ada-id", "carl-id"), movedCell.personNoteIds)
    }

    @Test
    fun aRowWithTwoTagsShowsInBothTagGroups() {
        val rows = listOf(row("a", tags = listOf("Design", "Urgent")), row("b", tags = listOf("Design")))

        val groups = boardGroups(rows, tagsColumn, PropertyValueType.TAGS, emptyList(), DatabaseDateGrouping.MONTH)

        assertEquals(
            listOf("design" to listOf("a", "b"), "urgent" to listOf("a"), NO_VALUE_GROUP_KEY to emptyList()),
            groups.summary()
        )
    }

    @Test
    fun eachDateGroupingStartsAtTheBeginningOfItsPeriod() {
        val wednesday = LocalDate(2026, 9, 30)

        assertEquals(wednesday, periodStartOf(wednesday, DatabaseDateGrouping.DAY))
        assertEquals(LocalDate(2026, 9, 28), periodStartOf(wednesday, DatabaseDateGrouping.WEEK))
        assertEquals(LocalDate(2026, 9, 1), periodStartOf(wednesday, DatabaseDateGrouping.MONTH))
        assertEquals(LocalDate(2026, 1, 1), periodStartOf(wednesday, DatabaseDateGrouping.YEAR))
    }

    @Test
    fun movingAStatusCardReplacesItsStatusOrClearsIt() {
        val cell = PropertyBlock(id = "status-a", propertyType = PropertyType.STATUS, tags = listOf("To do"))

        val moved = cell.movedBetweenGroups(DatabaseBoardGroupValue.Option("To do"), DatabaseBoardGroupValue.Option("Done"))
        val cleared = cell.movedBetweenGroups(DatabaseBoardGroupValue.Option("To do"), DatabaseBoardGroupValue.NoValue)

        assertEquals(listOf("Done"), moved.tags)
        assertEquals(emptyList(), cleared.tags)
    }

    @Test
    fun movingATagsCardSwapsOnlyTheTagOfTheColumnItLeft() {
        val cell = PropertyBlock(id = "tags-a", propertyType = PropertyType.TAGS, tags = listOf("Design", "Urgent"))

        val moved = cell.movedBetweenGroups(DatabaseBoardGroupValue.Option("design"), DatabaseBoardGroupValue.Option("Later"))
        val removed = cell.movedBetweenGroups(DatabaseBoardGroupValue.Option("Urgent"), DatabaseBoardGroupValue.NoValue)
        val addedFromNoValue = PropertyBlock(id = "tags-b", propertyType = PropertyType.TAGS)
            .movedBetweenGroups(DatabaseBoardGroupValue.NoValue, DatabaseBoardGroupValue.Option("Design"))

        assertEquals(listOf("Urgent", "Later"), moved.tags)
        assertEquals(listOf("Design"), removed.tags)
        assertEquals(listOf("Design"), addedFromNoValue.tags)
    }

    @Test
    fun movingADateCardToAnotherPeriodSetsItsStartButKeepsADateAlreadyInThatPeriod() {
        val september = DatabaseBoardGroupValue.DatePeriod(LocalDate(2026, 9, 1), DatabaseDateGrouping.MONTH)
        val october = DatabaseBoardGroupValue.DatePeriod(LocalDate(2026, 10, 1), DatabaseDateGrouping.MONTH)
        val cell = PropertyBlock(id = "due_date-a", propertyType = PropertyType.DUE_DATE, date = LocalDate(2026, 9, 27))

        assertEquals(LocalDate(2026, 10, 1), cell.movedBetweenGroups(september, october).date)
        assertSame(cell, cell.movedBetweenGroups(DatabaseBoardGroupValue.NoValue, september))
        assertNull(cell.movedBetweenGroups(september, DatabaseBoardGroupValue.NoValue).date)
    }

    @Test
    fun droppingACardBeforeAnotherPlacesItThere() {
        val order = manualRowOrderAfterDrop(
            shownRowIds = listOf("a", "b", "c", "d"),
            previousManualOrder = emptyList(),
            draggedRowId = "d",
            beforeRowId = "b",
            lastOtherRowIdInTargetColumn = "c"
        )

        assertEquals(listOf("a", "d", "b", "c"), order)
    }

    @Test
    fun droppingACardAtTheEndOfAColumnPlacesItAfterThatColumnsLastCard() {
        val order = manualRowOrderAfterDrop(
            shownRowIds = listOf("a", "b", "c", "d"),
            previousManualOrder = emptyList(),
            draggedRowId = "a",
            beforeRowId = null,
            lastOtherRowIdInTargetColumn = "c"
        )

        assertEquals(listOf("b", "c", "a", "d"), order)
    }

    @Test
    fun droppingIntoAnEmptyColumnKeepsTheCardsPlace() {
        val order = manualRowOrderAfterDrop(
            shownRowIds = listOf("a", "b"),
            previousManualOrder = emptyList(),
            draggedRowId = "b",
            beforeRowId = null,
            lastOtherRowIdInTargetColumn = null
        )

        assertEquals(listOf("a", "b"), order)
    }

    @Test
    fun rowsHiddenByAFilterKeepTheirSavedPlaceAfterTheShownRows() {
        val order = manualRowOrderAfterDrop(
            shownRowIds = listOf("a", "b"),
            previousManualOrder = listOf("hidden", "a", "b"),
            draggedRowId = "b",
            beforeRowId = "a",
            lastOtherRowIdInTargetColumn = "a"
        )

        assertEquals(listOf("b", "a", "hidden"), order)
    }

    @Test
    fun droppingACardNextToItselfOrBackInItsOwnGapDoesNotMoveIt() {
        val shownRowIds = listOf("a", "b", "c")

        assertFalse(dropMovesRow(shownRowIds, draggedRowId = "b", nextToRowId = "b", isAfter = false))
        assertFalse(dropMovesRow(shownRowIds, draggedRowId = "b", nextToRowId = "b", isAfter = true))
        assertFalse(dropMovesRow(shownRowIds, draggedRowId = "b", nextToRowId = "a", isAfter = true))
        assertFalse(dropMovesRow(shownRowIds, draggedRowId = "b", nextToRowId = "c", isAfter = false))
    }

    @Test
    fun droppingACardInAnotherGapMovesIt() {
        val shownRowIds = listOf("a", "b", "c")

        assertTrue(dropMovesRow(shownRowIds, draggedRowId = "b", nextToRowId = "a", isAfter = false))
        assertTrue(dropMovesRow(shownRowIds, draggedRowId = "b", nextToRowId = "c", isAfter = true))
        assertFalse(dropMovesRow(shownRowIds, draggedRowId = "b", nextToRowId = "missing", isAfter = true))
    }

    @Test
    fun eachCopyIsPlacedRightAfterItsOwnSourceRow() {
        val order = manualRowOrderWithCopiesPlaced(
            shownRowIds = listOf("a", "b", "c"),
            previousManualOrder = emptyList(),
            sourceAndCopyRowIds = listOf("a" to "a-copy", "c" to "c-copy", "hidden" to "hidden-copy")
        )

        assertEquals(listOf("a", "a-copy", "b", "c", "c-copy"), order)
    }
}
