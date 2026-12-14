package com.emberr.presentation.calendar

import com.emberr.domain.calendar.CalendarItem
import com.emberr.domain.calendar.CalendarItemKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate

class ItemResizeTest {

    private val tenToTenThirty = ItemTimeRange(startMinuteOfDay = 10 * 60, durationMinutes = 30)

    @Test
    fun draggingTheBottomEdgeSnapsToFiveMinutesAndNeverGoesBelowFifteenMinutes() {
        assertEquals(
            ItemTimeRange(startMinuteOfDay = 10 * 60, durationMinutes = 40),
            resizeItemTimeRange(tenToTenThirty, ItemResizeEdge.BOTTOM, draggedMinutes = 8.4f)
        )
        assertEquals(
            ItemTimeRange(startMinuteOfDay = 10 * 60, durationMinutes = 15),
            resizeItemTimeRange(tenToTenThirty, ItemResizeEdge.BOTTOM, draggedMinutes = -120f)
        )
    }

    @Test
    fun draggingTheTopEdgeKeepsTheEndTimeAndStopsAtMidnight() {
        assertEquals(
            ItemTimeRange(startMinuteOfDay = 9 * 60 + 45, durationMinutes = 45),
            resizeItemTimeRange(tenToTenThirty, ItemResizeEdge.TOP, draggedMinutes = -14f)
        )
        assertEquals(
            ItemTimeRange(startMinuteOfDay = 0, durationMinutes = 10 * 60 + 30),
            resizeItemTimeRange(tenToTenThirty, ItemResizeEdge.TOP, draggedMinutes = -2000f)
        )
    }

    @Test
    fun resizingAnEventThatRunsPastMidnightKeepsTheStartAValidTimeOfDay() {
        val elevenFiftyToTwelveTwenty = ItemTimeRange(startMinuteOfDay = 23 * 60 + 50, durationMinutes = 30)

        val topDraggedDown = resizeItemTimeRange(elevenFiftyToTwelveTwenty, ItemResizeEdge.TOP, draggedMinutes = 120f)
        val bottomDraggedUp = resizeItemTimeRange(elevenFiftyToTwelveTwenty, ItemResizeEdge.BOTTOM, draggedMinutes = -120f)

        assertEquals(ItemTimeRange(startMinuteOfDay = 23 * 60 + 45, durationMinutes = 35), topDraggedDown)
        assertEquals(ItemTimeRange(startMinuteOfDay = 23 * 60 + 50, durationMinutes = 15), bottomDraggedUp)
        timestampOnDate("2026-10-20", topDraggedDown.startMinuteOfDay)
        timestampOnDate("2026-10-20", bottomDraggedUp.startMinuteOfDay)
    }

    @Test
    fun anOvernightEventIsSplitIntoTheEveningOfItsFirstDayAndTheMorningOfTheNextDay() {
        val elevenPmToSixAm = CalendarItem(
            kind = CalendarItemKind.Event,
            id = "sleep",
            title = "Night shift",
            dateString = "2026-11-02",
            occurrenceDateString = "2026-11-02",
            startTimestamp = timestampOnDate("2026-11-02", 23 * 60),
            durationMinutes = 7 * 60,
            allDay = null,
            recurrenceRule = null,
            categoryId = null
        )

        val firstDay = LocalDate.parse("2026-11-02")
        val nextDay = LocalDate.parse("2026-11-03")

        assertTrue(elevenPmToSixAm.crossesMidnight())
        assertEquals(
            ItemTimeRange(startMinuteOfDay = 23 * 60, durationMinutes = 60),
            elevenPmToSixAm.timeRange().partOnDay(elevenPmToSixAm.daysAfterStart(firstDay))
        )
        assertTrue(elevenPmToSixAm.continuesInto(nextDay))
        assertEquals(
            ItemTimeRange(startMinuteOfDay = 0, durationMinutes = 6 * 60),
            elevenPmToSixAm.timeRange().partOnDay(elevenPmToSixAm.daysAfterStart(nextDay))
        )
        assertFalse(elevenPmToSixAm.continuesInto(LocalDate.parse("2026-11-04")))
    }

    @Test
    fun draggingAnOvernightEventKeepsItsStartWhenResizingTheEndAndCarriesItIntoTheNextDayWhenMoving() {
        val elevenPmToSixAm = ItemTimeRange(startMinuteOfDay = 23 * 60, durationMinutes = 7 * 60)

        assertEquals(
            ItemTimeRange(startMinuteOfDay = 23 * 60, durationMinutes = 8 * 60),
            resizeOvernightItemEnd(elevenPmToSixAm, draggedMinutes = 61f)
        )
        assertEquals(
            ItemTimeRange(startMinuteOfDay = 23 * 60, durationMinutes = 60 + MinimumItemDurationMinutes),
            resizeOvernightItemEnd(elevenPmToSixAm, draggedMinutes = -2000f)
        )
        assertEquals(
            MovedOvernightItem(daysLater = 1, timeRange = ItemTimeRange(startMinuteOfDay = 60, durationMinutes = 7 * 60)),
            moveOvernightItem(elevenPmToSixAm, draggedMinutes = 120f)
        )
    }
}
