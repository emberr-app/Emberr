// Checks which reminder of a to-do rings next, and when a snoozed one stays silent.
package com.emberr.domain.reminders

import com.emberr.data.local.room.entity.CalendarTaskEntity
import com.emberr.data.local.room.entity.TaskOccurrenceChangeEntity
import com.emberr.data.local.room.entity.TaskSource
import com.emberr.domain.model.RecurrenceFrequency
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TaskRemindersTest {

    /** A time on the hour in November, in the device's time zone. */
    private fun timestampAt(day: Int, hour: Int, year: Int = 2026): Long =
        LocalDateTime(year, 11, day, hour, 0).toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()

    private val weeklyReportRemindingEightDaysBeforeToo = CalendarTaskEntity(
        blockId = "report",
        noteId = "work",
        text = "Send report",
        isChecked = false,
        targetDate = "2026-11-02",
        reminderTimestamp = timestampAt(day = 2, hour = 9),
        sourceType = TaskSource.NOTE,
        recurrenceFrequency = RecurrenceFrequency.WEEKLY,
        reminderMinutesBefore = "0,11520"
    )

    @Test
    fun anEarlyReminderOfALaterDayComesFirstUnlessThatDayHasItsOwnReminders() {
        val now = timestampAt(day = 3, hour = 12)
        val laterDayWithoutReminders = TaskOccurrenceChangeEntity(
            blockId = "report",
            occurrenceDate = "2026-11-16",
            overrideReminderMinutesBefore = "",
            updatedAt = 0L
        )

        val next = nextTaskReminder(weeklyReportRemindingEightDaysBeforeToo, emptyMap(), now)
        val nextWithChangedDay = nextTaskReminder(
            weeklyReportRemindingEightDaysBeforeToo,
            mapOf(("report" to "2026-11-16") to laterDayWithoutReminders),
            now
        )

        assertEquals(NextReminder(timestampAt(day = 8, hour = 9), startTimestamp = timestampAt(day = 16, hour = 9)), next?.nextReminder)
        assertEquals("2026-11-16", next?.repeatDay)
        assertEquals(NextReminder(timestampAt(day = 9, hour = 9), startTimestamp = timestampAt(day = 9, hour = 9)), nextWithChangedDay?.nextReminder)
    }

    @Test
    fun aTwoDayWeeklyTodoRemindsOnItsSecondDayAndThenOnTheNextWeek() {
        val twoDaysEveryWeek = weeklyReportRemindingEightDaysBeforeToo.copy(isAllDay = true, allDayLengthInDays = 2, reminderMinutesBefore = null)

        val nextOnSecondDay = nextTaskReminder(twoDaysEveryWeek, emptyMap(), nowMillis = timestampAt(day = 3, hour = 8))
        val nextAfterSecondDay = nextTaskReminder(twoDaysEveryWeek, emptyMap(), nowMillis = timestampAt(day = 3, hour = 10))

        assertEquals(timestampAt(day = 3, hour = 9), nextOnSecondDay?.nextReminder?.timestamp)
        assertEquals(timestampAt(day = 9, hour = 9), nextAfterSecondDay?.nextReminder?.timestamp)
    }

    @Test
    fun aYearlyTodoStillHasItsNextReminderWhenThatIsMonthsAway() {
        val yearlyReport = weeklyReportRemindingEightDaysBeforeToo.copy(recurrenceFrequency = RecurrenceFrequency.YEARLY, reminderMinutesBefore = null)

        val next = nextTaskReminder(yearlyReport, emptyMap(), nowMillis = timestampAt(day = 3, hour = 12))

        assertEquals(timestampAt(day = 2, hour = 9, year = 2027), next?.nextReminder?.timestamp)
    }

    @Test
    fun aSnoozedRepeatDayRingsOnlyWhileThatDayIsOpenAtTheSameTime() {
        val snoozedDay = RemindedItem(
            taskText = "Send report",
            startTimestamp = timestampAt(day = 9, hour = 9),
            isAllDay = false,
            repeatDay = "2026-11-09"
        )
        val untouchedDay = TaskOccurrenceChangeEntity(blockId = "report", occurrenceDate = "2026-11-09", updatedAt = 0L)

        assertTrue(isTaskOpenAtSameTime(weeklyReportRemindingEightDaysBeforeToo, change = null, snoozedDay))
        assertFalse(isTaskOpenAtSameTime(weeklyReportRemindingEightDaysBeforeToo, untouchedDay.copy(isChecked = true), snoozedDay))
        assertFalse(
            isTaskOpenAtSameTime(
                weeklyReportRemindingEightDaysBeforeToo,
                untouchedDay.copy(overrideTimestamp = timestampAt(day = 10, hour = 9)),
                snoozedDay
            )
        )
    }

    @Test
    fun aSnoozedTodoStaysSilentAfterItIsMoved() {
        val singleReport = weeklyReportRemindingEightDaysBeforeToo.copy(recurrenceFrequency = null)
        val snoozedReport = RemindedItem(
            taskText = "Send report",
            startTimestamp = timestampAt(day = 2, hour = 9),
            isAllDay = false,
            repeatDay = null
        )
        val movedReport = singleReport.copy(targetDate = "2026-11-03", reminderTimestamp = timestampAt(day = 3, hour = 9))

        assertTrue(isTaskOpenAtSameTime(singleReport, change = null, snoozedReport))
        assertFalse(isTaskOpenAtSameTime(movedReport, change = null, snoozedReport))
    }
}
