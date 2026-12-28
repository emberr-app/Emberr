// Checks which day an all-day item reminds on next.
package com.emberr.domain.reminders

import com.emberr.domain.model.AllDaySpan
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NextReminderTest {

    private fun utcMillis(year: Int, month: Int, day: Int, hour: Int): Long =
        LocalDateTime(year, month, day, hour, 0).toInstant(TimeZone.UTC).toEpochMilliseconds()

    private fun nextRingTime(allDay: AllDaySpan, start: Long, now: Long): Long? =
        nextReminder(start, allDay, reminderMinutesBefore = null, nowMillis = now, timeZone = TimeZone.UTC)?.timestamp

    @Test
    fun threeDayEventRemindsOnEachDayItCoversAndThenStops() {
        val start = utcMillis(2026, 10, 30, 9)
        val threeDays = AllDaySpan(lengthInDays = 3)

        assertEquals(utcMillis(2026, 10, 30, 9), nextRingTime(threeDays, start, now = utcMillis(2026, 10, 30, 8)))
        assertEquals(utcMillis(2026, 10, 31, 9), nextRingTime(threeDays, start, now = utcMillis(2026, 10, 30, 10)))
        assertNull(nextRingTime(threeDays, start, now = utcMillis(2026, 11, 1, 10)))
        assertNull(nextRingTime(threeDays.copy(isReminderOn = false), start, now = utcMillis(2026, 10, 30, 8)))
    }
}
