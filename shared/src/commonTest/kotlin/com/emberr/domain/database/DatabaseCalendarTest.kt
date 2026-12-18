// Checks how the Calendar view splits rows into week lines and stacks them in lanes.
package com.emberr.domain.database

import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.PropertyBlock
import com.emberr.domain.model.PropertyType
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

/** Week splitting and lane stacking for Calendar view bars. */
class DatabaseCalendarTest {
    private val dateColumn = DatabaseColumnTarget.Property(PropertyType.DATE)
    private val sundayWeekStart = LocalDate(2026, 12, 13)
    private val nextSundayWeekStart = LocalDate(2026, 12, 20)

    /** Builds a row whose Date cell runs from [start] to [end]. */
    private fun row(noteId: String, start: LocalDate, end: LocalDate? = null) = DatabaseRow(
        noteId = noteId,
        title = noteId,
        createdAt = 0L,
        cellsByColumn = mapOf(dateColumn to PropertyBlock(id = "date-$noteId", propertyType = PropertyType.DATE, date = start, endDate = end))
    )

    /** Shortens bars to "id: first-last lane" so a whole week reads on one line. */
    private fun List<CalendarBar>.summary(): List<String> =
        map { bar -> "${bar.row.noteId}: ${bar.firstDayIndex}-${bar.lastDayIndex} lane ${bar.lane}" }

    /** A row from Wednesday to the next Tuesday shows as two bars, cut at the week line. */
    @Test
    fun aRowThatRunsIntoTheNextWeekIsSplitAtTheWeekLine() {
        val trip = row("trip", start = LocalDate(2026, 12, 16), end = LocalDate(2026, 12, 22))

        val firstWeek = calendarBarsInWeek(listOf(trip), dateColumn, sundayWeekStart).single()
        val secondWeek = calendarBarsInWeek(listOf(trip), dateColumn, nextSundayWeekStart).single()

        assertEquals(listOf(3, 6, 0), listOf(firstWeek.firstDayIndex, firstWeek.lastDayIndex, firstWeek.lane))
        assertEquals(listOf(false, true), listOf(firstWeek.startsBeforeShownDays, firstWeek.endsAfterShownDays))
        assertEquals(listOf(0, 2), listOf(secondWeek.firstDayIndex, secondWeek.lastDayIndex))
        assertEquals(listOf(true, false), listOf(secondWeek.startsBeforeShownDays, secondWeek.endsAfterShownDays))
    }

    /** Longer bars go on top, rows outside the week are left out, and a later bar reuses the first free lane. */
    @Test
    fun longerBarsTakeTheTopLaneAndLaterBarsReuseTheFirstLaneThatIsFree() {
        val rows = listOf(
            row("dentist", start = LocalDate(2026, 12, 14)),
            row("tax", start = LocalDate(2026, 12, 15), end = LocalDate(2026, 12, 17)),
            row("paint", start = LocalDate(2026, 12, 14), end = LocalDate(2026, 12, 16)),
            row("bike", start = LocalDate(2026, 12, 18)),
            row("no-date-in-week", start = LocalDate(2027, 1, 5))
        )

        val bars = calendarBarsInWeek(rows, dateColumn, sundayWeekStart)

        assertEquals(listOf("paint: 1-3 lane 0", "dentist: 1-1 lane 1", "tax: 2-4 lane 1", "bike: 5-5 lane 0"), bars.summary())
    }
}
