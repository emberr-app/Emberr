// Checks which reminder of a calendar event rings next.
package com.emberr.domain.reminders

import com.emberr.data.local.room.entity.CalendarEventChangeEntity
import com.emberr.data.local.room.entity.CalendarEventEntity
import com.emberr.data.local.room.entity.withRecurrenceRule
import com.emberr.domain.model.RecurrenceFrequency
import com.emberr.domain.model.RecurrenceRule
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals

class EventRemindersTest {

    private fun timestampAt(year: Int, month: Int, day: Int, hour: Int): Long =
        LocalDateTime(year, month, day, hour, 0).toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()

    private val weeklyStandupOnMondays = CalendarEventEntity(
        eventId = "standup",
        title = "Standup",
        startDate = "2026-11-02",
        startTimestamp = timestampAt(2026, 11, 2, 9),
        createdAt = 0L,
        updatedAt = 0L
    ).withRecurrenceRule(RecurrenceRule(RecurrenceFrequency.WEEKLY))

    @Test
    fun aRepeatingEventSkipsACancelledDayAndRemindsOnTheNextOne() {
        val cancelledDay = CalendarEventChangeEntity(eventId = "standup", occurrenceDate = "2026-11-16", isCancelled = true, updatedAt = 0L)

        val reminder = nextEventReminder(weeklyStandupOnMondays, listOf(cancelledDay), nowMillis = timestampAt(2026, 11, 10, 12))

        assertEquals(timestampAt(2026, 11, 23, 9), reminder?.timestamp)
        assertEquals("2026-11-23", reminder?.shownDateString)
    }

    @Test
    fun aRepeatingEventDayMovedToAnotherTimeRemindsAtTheMovedTimeWithItsOwnTitle() {
        val movedDay = CalendarEventChangeEntity(
            eventId = "standup",
            occurrenceDate = "2026-11-16",
            overrideTimestamp = timestampAt(2026, 11, 17, 14),
            overrideTitle = "Late standup",
            updatedAt = 0L
        )

        val reminder = nextEventReminder(weeklyStandupOnMondays, listOf(movedDay), nowMillis = timestampAt(2026, 11, 16, 12))

        assertEquals(timestampAt(2026, 11, 17, 14), reminder?.timestamp)
        assertEquals("Late standup", reminder?.title)
        assertEquals("2026-11-17", reminder?.shownDateString)
    }

    @Test
    fun anEarlyReminderOfALaterDayComesBeforeTheNextDaysOwnReminder() {
        val remindsEightDaysBeforeToo = weeklyStandupOnMondays.copy(reminderMinutesBefore = "0,11520")

        val reminder = nextEventReminder(remindsEightDaysBeforeToo, emptyList(), nowMillis = timestampAt(2026, 11, 3, 12))

        assertEquals(timestampAt(2026, 11, 8, 9), reminder?.timestamp)
        assertEquals(timestampAt(2026, 11, 16, 9), reminder?.startTimestamp)
        assertEquals("2026-11-16", reminder?.shownDateString)
    }
}
