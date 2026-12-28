// Checks which reminders the Inbox lists.
package com.emberr.domain.inbox

import com.emberr.domain.calendar.CalendarItem
import com.emberr.domain.calendar.CalendarItemKind
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.people.BirthdayOnDate
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals

class InboxRemindersTest {

    private val timeZone = TimeZone.UTC

    private fun timestampAt(day: Int, hour: Int): Long =
        LocalDateTime(2026, 12, day, hour, 0).toInstant(timeZone).toEpochMilliseconds()

    private fun item(
        kind: CalendarItemKind,
        id: String,
        day: Int,
        hour: Int,
        allDay: AllDaySpan? = null,
        isDone: Boolean = false
    ) = CalendarItem(
        kind = kind,
        id = id,
        title = id,
        dateString = LocalDate(2026, 12, day).toString(),
        occurrenceDateString = LocalDate(2026, 12, day).toString(),
        startTimestamp = timestampAt(day, hour),
        durationMinutes = 30,
        allDay = allDay,
        recurrenceRule = null,
        categoryId = null,
        isDone = isDone
    )

    @Test
    fun eachReminderThatWentOffGetsAKeyThatIsTheSameOnEveryDevice() {
        val reminders = remindersThatWentOff(
            calendarItems = listOf(
                item(CalendarItemKind.Task, "call-bank", day = 10, hour = 9),
                item(CalendarItemKind.Event, "trip", day = 11, hour = 8, allDay = AllDaySpan(lengthInDays = 2, isReminderOn = true))
            ),
            birthdays = listOf(BirthdayOnDate("ana", "Ana", LocalDate(2026, 12, 12), turningAge = null)),
            birthdayReminderMinuteOfDay = 7 * 60,
            afterMillis = timestampAt(1, 0),
            nowMillis = timestampAt(14, 12),
            timeZone = timeZone
        )

        assertEquals(
            listOf(
                "event|trip|2026-12-11|2026-12-12" to timestampAt(12, 8),
                "birthday|ana|2026-12-12" to timestampAt(12, 7),
                "event|trip|2026-12-11|2026-12-11" to timestampAt(11, 8),
                "task|call-bank|2026-12-10" to timestampAt(10, 9)
            ),
            reminders.map { reminder -> reminder.key to reminder.timestamp }
        )
    }

    @Test
    fun onlyRemindersInsideTheWindowThatAreStillOpenAreListed() {
        val reminders = remindersThatWentOff(
            calendarItems = listOf(
                item(CalendarItemKind.Task, "too-old", day = 1, hour = 9),
                item(CalendarItemKind.Task, "done", day = 10, hour = 9, isDone = true),
                item(CalendarItemKind.Task, "later-today", day = 14, hour = 18),
                item(CalendarItemKind.Event, "no-reminder", day = 10, hour = 0, allDay = AllDaySpan(isReminderOn = false)),
                item(CalendarItemKind.Event, "lunch", day = 14, hour = 12)
            ),
            birthdays = listOf(BirthdayOnDate("ana", "Ana", LocalDate(2026, 12, 12), turningAge = null)),
            birthdayReminderMinuteOfDay = null,
            afterMillis = timestampAt(1, 12),
            nowMillis = timestampAt(14, 12),
            timeZone = timeZone
        )

        assertEquals(listOf("event|lunch|2026-12-14"), reminders.map { reminder -> reminder.key })
    }

    @Test
    fun anItemWithSeveralRemindersIsListedOnceAndOneWithoutRemindersIsNot() {
        val reminders = remindersThatWentOff(
            calendarItems = listOf(
                item(CalendarItemKind.Event, "flight", day = 10, hour = 9).copy(reminderMinutesBefore = listOf(10, 60, 1440)),
                item(CalendarItemKind.Event, "quiet", day = 10, hour = 10).copy(reminderMinutesBefore = emptyList()),
                item(CalendarItemKind.Event, "trip", day = 11, hour = 8, allDay = AllDaySpan(lengthInDays = 2)).copy(reminderMinutesBefore = listOf(1440))
            ),
            birthdays = emptyList(),
            birthdayReminderMinuteOfDay = null,
            afterMillis = timestampAt(1, 0),
            nowMillis = timestampAt(14, 12),
            timeZone = timeZone
        )

        assertEquals(listOf("event|trip|2026-12-11|2026-12-11", "event|flight|2026-12-10"), reminders.map { reminder -> reminder.key })
    }

    @Test
    fun comingUpTodayUsesTheSameKeysAsTheRemindersTheyWillBecome() {
        val today = LocalDate(2026, 12, 14)
        val comingUp = remindersComingUpToday(
            calendarItems = listOf(
                item(CalendarItemKind.Event, "standup", day = 14, hour = 9),
                item(CalendarItemKind.Event, "dinner", day = 14, hour = 19),
                item(CalendarItemKind.Event, "holiday", day = 14, hour = 8, allDay = AllDaySpan(isReminderOn = true)),
                item(CalendarItemKind.Event, "conference", day = 13, hour = 0, allDay = AllDaySpan(lengthInDays = 2, isReminderOn = false)),
                item(CalendarItemKind.Task, "groceries", day = 14, hour = 20),
                item(CalendarItemKind.Task, "laundry", day = 14, hour = 21, isDone = true)
            ),
            today = today,
            nowMillis = timestampAt(14, 12),
            timeZone = timeZone
        )

        assertEquals(
            listOf("event|conference|2026-12-13|2026-12-14", "event|dinner|2026-12-14", "task|groceries|2026-12-14"),
            comingUp.map { reminder -> reminder.key }
        )
    }
}
