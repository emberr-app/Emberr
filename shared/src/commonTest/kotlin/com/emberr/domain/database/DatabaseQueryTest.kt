package com.emberr.domain.database

import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DEFAULT_VIEW_ID
import com.emberr.domain.model.DatabaseCustomProperty
import com.emberr.domain.model.DatabaseDateRange
import com.emberr.domain.model.DatabaseFilter
import com.emberr.domain.model.DatabaseFilterCondition
import com.emberr.domain.model.DatabaseRelativeDate
import com.emberr.domain.model.DatabaseSort
import com.emberr.domain.model.DatabaseView
import com.emberr.domain.model.DatabaseViewType
import com.emberr.domain.model.PropertyBlock
import com.emberr.domain.model.PropertyType
import com.emberr.domain.model.PropertyValueType
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class DatabaseQueryTest {

    private val nameColumn = DatabaseColumnTarget.Property(PropertyType.NAME)
    private val statusColumn = DatabaseColumnTarget.Property(PropertyType.STATUS)
    private val tagsColumn = DatabaseColumnTarget.Property(PropertyType.TAGS)
    private val dueDateColumn = DatabaseColumnTarget.Property(PropertyType.DUE_DATE)
    private val checkboxColumn = DatabaseColumnTarget.Property(PropertyType.CHECKBOX)
    private val numberColumn = DatabaseColumnTarget.Property(PropertyType.NUMBER)

    private val clientColumn = DatabaseColumnTarget.CustomProperty("client-id")
    private val kickoffColumn = DatabaseColumnTarget.CustomProperty("kickoff-id")

    private fun row(
        noteId: String,
        title: String = "",
        createdAt: Long = 0L,
        name: String? = null,
        status: String? = null,
        tags: List<String> = emptyList(),
        dueDate: LocalDate? = null,
        checked: Boolean? = null,
        number: String? = null,
        client: String? = null,
        kickoff: LocalDate? = null
    ): DatabaseRow {
        val cells = listOfNotNull(
            name?.let { nameColumn to PropertyBlock(id = "name-$noteId", propertyType = PropertyType.NAME, text = it) },
            status?.let { statusColumn to PropertyBlock(id = "status-$noteId", propertyType = PropertyType.STATUS, tags = listOf(it)) },
            tags.takeIf { it.isNotEmpty() }?.let {
                tagsColumn to PropertyBlock(id = "tags-$noteId", propertyType = PropertyType.TAGS, tags = it)
            },
            dueDate?.let { dueDateColumn to PropertyBlock(id = "due_date-$noteId", propertyType = PropertyType.DUE_DATE, date = it) },
            checked?.let {
                checkboxColumn to PropertyBlock(id = "checkbox-$noteId", propertyType = PropertyType.CHECKBOX, isChecked = it)
            },
            number?.let { numberColumn to PropertyBlock(id = "number-$noteId", propertyType = PropertyType.NUMBER, text = it) },
            client?.let {
                clientColumn to PropertyBlock(
                    id = "client-id-$noteId",
                    customPropertyId = "client-id",
                    customLabel = "Client",
                    customValueType = PropertyValueType.SINGLE_CHOICE,
                    tags = listOf(it)
                )
            },
            kickoff?.let {
                kickoffColumn to PropertyBlock(
                    id = "kickoff-id-$noteId",
                    customPropertyId = "kickoff-id",
                    customLabel = "Kickoff",
                    customValueType = PropertyValueType.DATE,
                    date = it
                )
            }
        )
        return DatabaseRow(noteId = noteId, title = title, createdAt = createdAt, cellsByColumn = cells.toMap())
    }

    private val wednesday = LocalDate(2026, 9, 30)

    private fun databaseShowing(filters: List<DatabaseFilter>, sorts: List<DatabaseSort>) = DatabaseBlock(
        id = "block-1",
        databaseId = "database-1",
        columns = listOf(nameColumn, statusColumn, tagsColumn, dueDateColumn, checkboxColumn, numberColumn, clientColumn, kickoffColumn),
        customProperties = listOf(
            DatabaseCustomProperty(id = "client-id", name = "Client", valueType = PropertyValueType.SINGLE_CHOICE),
            DatabaseCustomProperty(id = "kickoff-id", name = "Kickoff", valueType = PropertyValueType.DATE)
        ),
        views = listOf(DatabaseView(id = DEFAULT_VIEW_ID, name = "Table", type = DatabaseViewType.TABLE, filters = filters, sorts = sorts))
    )

    private fun query(rows: List<DatabaseRow>, filters: List<DatabaseFilter>, sort: DatabaseSort?): List<DatabaseRow> =
        query(rows, filters, listOfNotNull(sort))

    private fun query(rows: List<DatabaseRow>, filters: List<DatabaseFilter>, sorts: List<DatabaseSort>): List<DatabaseRow> =
        applyFiltersAndSort(rows, databaseShowing(filters, sorts), today = wednesday)

    private fun filter(
        target: DatabaseColumnTarget,
        condition: DatabaseFilterCondition,
        text: String = "",
        date: LocalDate? = null,
        relativeDate: DatabaseRelativeDate? = null,
        dateRange: DatabaseDateRange? = null,
        tagName: String? = null
    ) = DatabaseFilter(
        id = "filter",
        target = target,
        condition = condition,
        text = text,
        date = date,
        relativeDate = relativeDate,
        dateRange = dateRange,
        tagName = tagName
    )

    private fun noteIdsOf(rows: List<DatabaseRow>) = rows.map { it.noteId }

    @Test
    fun aFilterOnAColumnTheDatabaseNoLongerHasIsIgnored() {
        val rows = listOf(row("a", createdAt = 10L), row("b", createdAt = 20L, status = "Done"))
        val database = databaseShowing(listOf(filter(statusColumn, DatabaseFilterCondition.IS_NOT_EMPTY)), emptyList())

        val shownWithStatus = applyFiltersAndSort(rows, database, today = wednesday)
        val shownWithoutStatus = applyFiltersAndSort(rows, database.copy(columns = database.columns - statusColumn), today = wednesday)

        assertEquals(listOf("b"), noteIdsOf(shownWithStatus))
        assertEquals(listOf("a", "b"), noteIdsOf(shownWithoutStatus))
    }

    @Test
    fun aRowMarkedToShowDespiteFiltersIsShownEvenWhenItFailsThem() {
        val rows = listOf(row("old", createdAt = 10L, status = "Done"), row("new", createdAt = 20L), row("other", createdAt = 30L))
        val database = databaseShowing(listOf(filter(statusColumn, DatabaseFilterCondition.IS_NOT_EMPTY)), emptyList())

        val shown = applyFiltersAndSort(rows, database, today = wednesday, rowIdsShownDespiteFilters = setOf("new"))

        assertEquals(listOf("old", "new"), noteIdsOf(shown))
    }

    @Test
    fun isEmptyAndIsNotEmptyCheckWhetherACellHasAValue() {
        val rows = listOf(
            row("filled", name = "Ada"),
            row("blank", name = "   "),
            row("missing")
        )

        val emptyRows = query(rows, listOf(filter(nameColumn, DatabaseFilterCondition.IS_EMPTY)), null)
        val filledRows = query(rows, listOf(filter(nameColumn, DatabaseFilterCondition.IS_NOT_EMPTY)), null)

        assertEquals(listOf("blank", "missing"), noteIdsOf(emptyRows))
        assertEquals(listOf("filled"), noteIdsOf(filledRows))
    }

    @Test
    fun dateFiltersCompareWholeDaysAndSkipRowsWithoutADate() {
        val rows = listOf(
            row("early", dueDate = LocalDate(2026, 9, 1)),
            row("same", dueDate = LocalDate(2026, 9, 27)),
            row("late", dueDate = LocalDate(2026, 10, 5)),
            row("none")
        )
        val day = LocalDate(2026, 9, 27)

        fun matching(condition: DatabaseFilterCondition) =
            noteIdsOf(query(rows, listOf(filter(dueDateColumn, condition, date = day)), null))

        assertEquals(listOf("same"), matching(DatabaseFilterCondition.IS))
        assertEquals(listOf("early"), matching(DatabaseFilterCondition.IS_BEFORE))
        assertEquals(listOf("late"), matching(DatabaseFilterCondition.IS_AFTER))
        assertEquals(listOf("early", "same"), matching(DatabaseFilterCondition.IS_ON_OR_BEFORE))
        assertEquals(listOf("late", "same"), matching(DatabaseFilterCondition.IS_ON_OR_AFTER))
    }

    @Test
    fun aRelativeDateIsCountedFromToday() {
        val rows = listOf(
            row("yesterday", dueDate = LocalDate(2026, 9, 29)),
            row("today", dueDate = wednesday),
            row("tomorrow", dueDate = LocalDate(2026, 10, 1)),
            row("next-week", dueDate = LocalDate(2026, 10, 7)),
            row("last-month", dueDate = LocalDate(2026, 8, 30)),
            row("none")
        )

        fun matching(condition: DatabaseFilterCondition, relativeDate: DatabaseRelativeDate) =
            noteIdsOf(query(rows, listOf(filter(dueDateColumn, condition, relativeDate = relativeDate)), null))

        assertEquals(listOf("today"), matching(DatabaseFilterCondition.IS, DatabaseRelativeDate.TODAY))
        assertEquals(listOf("tomorrow"), matching(DatabaseFilterCondition.IS, DatabaseRelativeDate.TOMORROW))
        assertEquals(listOf("yesterday"), matching(DatabaseFilterCondition.IS, DatabaseRelativeDate.YESTERDAY))
        assertEquals(listOf("next-week"), matching(DatabaseFilterCondition.IS, DatabaseRelativeDate.ONE_WEEK_FROM_NOW))
        assertEquals(listOf("last-month"), matching(DatabaseFilterCondition.IS, DatabaseRelativeDate.ONE_MONTH_AGO))
        assertEquals(listOf("last-month", "yesterday"), matching(DatabaseFilterCondition.IS_BEFORE, DatabaseRelativeDate.TODAY))
        assertEquals(listOf("next-week", "today", "tomorrow"), matching(DatabaseFilterCondition.IS_ON_OR_AFTER, DatabaseRelativeDate.TODAY))
    }

    @Test
    fun isWithinMatchesDatesInsideTheChosenRangeIncludingItsEnds() {
        val rows = listOf(
            row("monday", dueDate = LocalDate(2026, 9, 28)),
            row("sunday", dueDate = LocalDate(2026, 10, 4)),
            row("week-ago", dueDate = LocalDate(2026, 9, 23)),
            row("in-a-week", dueDate = LocalDate(2026, 10, 7)),
            row("month-start", dueDate = LocalDate(2026, 9, 1)),
            row("new-year", dueDate = LocalDate(2026, 1, 1)),
            row("next-year", dueDate = LocalDate(2027, 1, 1)),
            row("none")
        )

        fun within(dateRange: DatabaseDateRange) =
            noteIdsOf(query(rows, listOf(filter(dueDateColumn, DatabaseFilterCondition.IS_WITHIN, dateRange = dateRange)), null))

        assertEquals(listOf("monday", "sunday"), within(DatabaseDateRange.THIS_WEEK))
        assertEquals(listOf("monday", "month-start", "week-ago"), within(DatabaseDateRange.THIS_MONTH))
        assertEquals(listOf("in-a-week", "monday", "month-start", "new-year", "sunday", "week-ago"), within(DatabaseDateRange.THIS_YEAR))
        assertEquals(listOf("monday", "week-ago"), within(DatabaseDateRange.PAST_7_DAYS))
        assertEquals(listOf("in-a-week", "sunday"), within(DatabaseDateRange.NEXT_7_DAYS))
        assertEquals(listOf("monday", "month-start", "week-ago"), within(DatabaseDateRange.PAST_30_DAYS))
        assertEquals(listOf("in-a-week", "sunday"), within(DatabaseDateRange.NEXT_30_DAYS))
    }

    @Test
    fun tagsContainsMatchesAnyOfTheRowsTags() {
        val rows = listOf(
            row("both", tags = listOf("Design", "Urgent")),
            row("design", tags = listOf("design")),
            row("other", tags = listOf("Later"))
        )

        val result = query(rows, listOf(filter(tagsColumn, DatabaseFilterCondition.CONTAINS, tagName = "DESIGN")), null)

        assertEquals(listOf("both", "design"), noteIdsOf(result))
    }

    @Test
    fun aRowMustMatchEveryFilter() {
        val rows = listOf(
            row("match", name = "Ada", status = "Reading"),
            row("wrong-status", name = "Ada", status = "Done"),
            row("wrong-name", name = "Alan", status = "Reading")
        )
        val filters = listOf(
            filter(nameColumn, DatabaseFilterCondition.CONTAINS, text = "ada"),
            filter(statusColumn, DatabaseFilterCondition.IS, tagName = "Reading")
        )

        assertEquals(listOf("match"), noteIdsOf(query(rows, filters, null)))
    }

    @Test
    fun emptyValuesStayLastInBothDirections() {
        val rows = listOf(row("empty", createdAt = 1L), row("b", name = "B", createdAt = 2L), row("a", name = "A", createdAt = 3L))

        val ascending = query(rows, emptyList(), DatabaseSort(nameColumn))
        val descending = query(rows, emptyList(), DatabaseSort(nameColumn, isDescending = true))

        assertEquals(listOf("a", "b", "empty"), noteIdsOf(ascending))
        assertEquals(listOf("b", "a", "empty"), noteIdsOf(descending))
    }

    @Test
    fun rowsWithTheSameValueKeepTheirCreationOrder() {
        val rows = listOf(
            row("second", status = "Done", createdAt = 20L),
            row("first", status = "Done", createdAt = 10L),
            row("third", status = "Done", createdAt = 30L)
        )

        val result = query(rows, emptyList(), DatabaseSort(statusColumn, isDescending = true))

        assertEquals(listOf("first", "second", "third"), noteIdsOf(result))
    }

    @Test
    fun numberFiltersCompareTheValueAsANumber() {
        val rows = listOf(row("nine", number = "9"), row("ten", number = "10.0"), row("eleven", number = "11"), row("none"))

        fun matching(condition: DatabaseFilterCondition) =
            noteIdsOf(query(rows, listOf(filter(numberColumn, condition, text = "10")), null))

        assertEquals(listOf("ten"), matching(DatabaseFilterCondition.IS))
        assertEquals(listOf("eleven", "nine", "none"), matching(DatabaseFilterCondition.IS_NOT))
        assertEquals(listOf("eleven"), matching(DatabaseFilterCondition.IS_GREATER_THAN))
        assertEquals(listOf("nine"), matching(DatabaseFilterCondition.IS_LESS_THAN))
    }

    @Test
    fun sortingByNumberIsNumericNotAlphabetical() {
        val rows = listOf(row("ten", number = "10"), row("nine", number = "9"), row("hundred", number = "100"), row("none"))

        val ascending = query(rows, emptyList(), DatabaseSort(numberColumn))

        assertEquals(listOf("nine", "ten", "hundred", "none"), noteIdsOf(ascending))
    }

    @Test
    fun aSecondSortOrdersRowsThatTieOnTheFirstSort() {
        val rows = listOf(
            row("done-late", status = "Done", dueDate = LocalDate(2026, 10, 9)),
            row("todo-early", status = "Todo", dueDate = LocalDate(2026, 10, 1)),
            row("done-early", status = "Done", dueDate = LocalDate(2026, 10, 2)),
            row("todo-late", status = "Todo", dueDate = LocalDate(2026, 10, 8))
        )

        val result = query(rows, emptyList(), listOf(DatabaseSort(statusColumn), DatabaseSort(dueDateColumn, isDescending = true)))

        assertEquals(listOf("done-late", "done-early", "todo-late", "todo-early"), noteIdsOf(result))
    }
}
