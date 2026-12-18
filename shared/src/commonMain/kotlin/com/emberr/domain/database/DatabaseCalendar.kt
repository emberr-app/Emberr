// Places database rows on a month calendar: which date column it uses and how rows stack in each week line.
package com.emberr.domain.database

import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DatabaseView
import com.emberr.domain.model.PropertyValueType
import com.emberr.domain.model.columnKey
import com.emberr.domain.model.valueTypeOf
import com.emberr.domain.util.time.DAYS_IN_WEEK
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus

/** One row drawn across one week line, from its first to its last day in that week (0 = first day of the week). */
data class CalendarBar(
    val row: DatabaseRow,
    val firstDayIndex: Int,
    val lastDayIndex: Int,
    val lane: Int,
    val startsBeforeWeek: Boolean,
    val endsAfterWeek: Boolean
)

/** The property types a Calendar view can place rows by. */
val calendarDateValueTypes: List<PropertyValueType> = listOf(PropertyValueType.DATE)

/** Returns the date columns a Calendar view can place rows by. */
fun DatabaseBlock.calendarDateColumns(): List<DatabaseColumnTarget> =
    columns.filter { column ->
        val valueType = valueTypeOf(column)
        valueType != null && valueType in calendarDateValueTypes
    }

/** Returns the date column a Calendar view places rows by: the one it saved, else the first date column. */
fun DatabaseBlock.calendarDateColumn(view: DatabaseView): DatabaseColumnTarget? {
    val dateColumns = calendarDateColumns()
    return dateColumns.firstOrNull { it.columnKey == view.groupByColumnKey } ?: dateColumns.firstOrNull()
}

/** Returns the days a row covers in [column], from its start date to its end date, or null when it has no date. */
fun DatabaseRow.calendarDays(column: DatabaseColumnTarget): ClosedRange<LocalDate>? {
    val cell = cell(column) ?: return null
    val start = cell.date ?: return null
    val end = cell.endDate
    if (end == null || end < start) return start..start
    return start..end
}

/** Returns the rows whose dates in [column] cover [day]. */
fun List<DatabaseRow>.coveringDay(day: LocalDate, column: DatabaseColumnTarget): List<DatabaseRow> =
    filter { row -> row.calendarDays(column)?.contains(day) == true }

/** Returns the rows that have no date in [column], so the calendar can't place them. */
fun List<DatabaseRow>.withoutDateIn(column: DatabaseColumnTarget): List<DatabaseRow> =
    filter { row -> row.calendarDays(column) == null }

/** Returns [day] moved by as many days as a row was dragged, from [grabbedDay] to [droppedDay]. */
fun dayAfterMove(day: LocalDate, grabbedDay: LocalDate, droppedDay: LocalDate): LocalDate =
    day.plus(grabbedDay.daysUntil(droppedDay), DateTimeUnit.DAY)

/** Returns the bars of the week starting on [weekStart], each in the lowest lane that is free on all of its days. */
fun calendarBarsInWeek(rows: List<DatabaseRow>, column: DatabaseColumnTarget, weekStart: LocalDate): List<CalendarBar> {
    val weekEnd = weekStart.plus(DAYS_IN_WEEK - 1, DateTimeUnit.DAY)
    val barsInWeek = rows.mapNotNull { row ->
        val days = row.calendarDays(column) ?: return@mapNotNull null
        if (days.endInclusive < weekStart || days.start > weekEnd) return@mapNotNull null
        CalendarBar(
            row = row,
            firstDayIndex = weekStart.daysUntil(maxOf(days.start, weekStart)),
            lastDayIndex = weekStart.daysUntil(minOf(days.endInclusive, weekEnd)),
            lane = 0,
            startsBeforeWeek = days.start < weekStart,
            endsAfterWeek = days.endInclusive > weekEnd
        )
    }
    val earliestFirst = barsInWeek.sortedWith(
        compareBy<CalendarBar> { it.firstDayIndex }.thenByDescending { it.lastDayIndex - it.firstDayIndex }
    )
    val lastBusyDayByLane = mutableListOf<Int>()
    return earliestFirst.map { bar ->
        val freeLane = lastBusyDayByLane.indexOfFirst { lastBusyDay -> lastBusyDay < bar.firstDayIndex }
        val lane = if (freeLane == -1) lastBusyDayByLane.size else freeLane
        if (lane == lastBusyDayByLane.size) {
            lastBusyDayByLane += bar.lastDayIndex
        } else {
            lastBusyDayByLane[lane] = bar.lastDayIndex
        }
        bar.copy(lane = lane)
    }
}
