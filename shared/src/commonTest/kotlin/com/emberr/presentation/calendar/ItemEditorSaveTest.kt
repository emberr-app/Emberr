// Checks what the event and to-do sheet saves and shows after an edit.
package com.emberr.presentation.calendar

import com.emberr.data.local.room.entity.TaskSource
import com.emberr.domain.calendar.CalendarItem
import com.emberr.domain.calendar.CalendarItemKind
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.RecurrenceEditScope
import com.emberr.domain.model.RecurrenceFrequency
import com.emberr.domain.model.RecurrenceRule
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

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
}
