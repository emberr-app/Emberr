// Checks the dates a row gets after its Timeline bar, or one end of it, is dragged.
package com.emberr.domain.database

import com.emberr.domain.model.PropertyDateRange
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals

/** New dates after dragging a Timeline bar. */
class DatabaseTimelineTest {
    private val nineAm = LocalTime(9, 0)
    private val fivePm = LocalTime(17, 0)

    /** Dragging the whole bar moves both dates by the same days and keeps the times. */
    @Test
    fun wholeBarDragMovesBothDatesAndKeepsTimes() {
        val trip = PropertyDateRange(start = LocalDate(2026, 12, 30), end = LocalDate(2027, 1, 2), startTime = nineAm, endTime = fivePm)

        val moved = trip.afterTimelineDrag(TimelineBarPart.WHOLE, dayShift = 3)

        assertEquals(PropertyDateRange(LocalDate(2027, 1, 2), LocalDate(2027, 1, 5), nineAm, fivePm), moved)
    }

    /** A dragged end stops at the other end, and a one-day row gets an end date when its start is dragged earlier. */
    @Test
    fun draggedEndNeverPassesTheOtherEnd() {
        val week = PropertyDateRange(start = LocalDate(2026, 12, 14), end = LocalDate(2026, 12, 18))
        val dentist = PropertyDateRange(start = LocalDate(2026, 12, 17))

        assertEquals(week.copy(end = LocalDate(2026, 12, 14)), week.afterTimelineDrag(TimelineBarPart.END, dayShift = -9))
        assertEquals(
            PropertyDateRange(start = LocalDate(2026, 12, 15), end = LocalDate(2026, 12, 17)),
            dentist.afterTimelineDrag(TimelineBarPart.START, dayShift = -2)
        )
    }
}
