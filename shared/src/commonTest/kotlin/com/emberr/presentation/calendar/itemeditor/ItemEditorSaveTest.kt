// Checks what the event and to-do sheet saves and shows after an edit.
package com.emberr.presentation.calendar.itemeditor

import com.emberr.data.local.room.entity.TaskSource
import com.emberr.domain.calendar.CalendarItem
import com.emberr.domain.calendar.CalendarItemKind
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.NewItemDefaults
import com.emberr.domain.model.RecurrenceEditScope
import com.emberr.domain.model.RecurrenceFrequency
import com.emberr.domain.model.RecurrenceRule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

/** Edits a weekly to-do whose shown day was moved, and checks the saved and shown values. */
class ItemEditorSaveTest {

    private val movedWeeklyOccurrence = CalendarItem(
        kind = CalendarItemKind.Task,
        id = "block-1",
        title = "Standup",
        dateString = "2026-10-23",
        occurrenceDateString = "2026-10-22",
        startTimestamp = LocalDateTime(2026, 10, 23, 9, 0).toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds(),
        durationMinutes = 30,
        allDay = null,
        recurrenceRule = RecurrenceRule(frequency = RecurrenceFrequency.WEEKLY),
        categoryId = null,
        taskNoteId = "note-1",
        taskSource = TaskSource.DAILY
    )

    /** The moved day keeps pointing at the day it was moved from. */
    @Test
    fun savingOneOccurrenceShowsTheNewValuesButKeepsItsOccurrenceDate() {
        val editedState = movedWeeklyOccurrence.toEditorState().copy(
            name = "Team standup",
            isEditing = true,
            editScope = RecurrenceEditScope.THIS_OCCURRENCE
        )

        val viewState = editedState.viewAfterSaving()!!

        assertFalse(viewState.isEditing)
        assertEquals("Team standup", viewState.name)
        assertEquals(LocalDate(2026, 10, 23), viewState.date)
        assertEquals("2026-10-22", viewState.original?.occurrenceDateString)
    }

    /** Older app versions only read the all-day reminder switch, so it has to match the list. */
    @Test
    fun removingEveryReminderOfAnAllDayItemAlsoTurnsOffTheSwitchOlderVersionsRead() {
        val allDayState = movedWeeklyOccurrence.toEditorState().copy(allDay = AllDaySpan())

        val withoutReminders = allDayState.withReminders(emptyList())
        val withTwoAgain = withoutReminders.withReminders(listOf(1440, 0))
        val backToDefault = withTwoAgain.withReminders(listOf(0))

        assertEquals(false, withoutReminders.toItemChanges().allDay?.isReminderOn)
        assertEquals(listOf(0, 1440), withTwoAgain.shownReminderMinutesBefore())
        assertEquals(AllDaySpan(), backToDefault.allDay)
        assertEquals(null, backToDefault.reminderMinutesBefore)
    }

    /** Ending at 01:30 after a 23:00 start lasts two and a half hours. */
    @Test
    fun anEndTimeBeforeTheStartMeansTheNextDay() {
        val lateState = movedWeeklyOccurrence.toEditorState().copy(hour = 23, minute = 0)

        val sameDay = lateState.copy(durationMinutes = lateState.durationUntil(endHour = 23, endMinute = 45))
        val overnight = lateState.copy(durationMinutes = lateState.durationUntil(endHour = 1, endMinute = 30))

        assertEquals(45, sameDay.durationMinutes)
        assertEquals(LocalDate(2026, 10, 23), sameDay.endDate())
        assertEquals(150, overnight.durationMinutes)
        assertEquals(LocalDate(2026, 10, 24), overnight.endDate())
    }

    /** Trying all day and going back must not lose the start time or the reminders the person picked. */
    @Test
    fun switchingAllDayOnAndOffBringsBackTheTimeAndReminders() {
        val afternoonState = movedWeeklyOccurrence.toEditorState().copy(hour = 14, minute = 30, reminderMinutesBefore = listOf(60))

        val allDayState = afternoonState.withAllDay(AllDaySpan(), NewItemDefaults())
        val timedAgain = allDayState.withAllDay(null, NewItemDefaults())

        assertEquals(9, allDayState.hour)
        assertEquals(null, allDayState.reminderMinutesBefore)
        assertEquals(14, timedAgain.hour)
        assertEquals(30, timedAgain.minute)
        assertEquals(listOf(60), timedAgain.reminderMinutesBefore)
    }
}
