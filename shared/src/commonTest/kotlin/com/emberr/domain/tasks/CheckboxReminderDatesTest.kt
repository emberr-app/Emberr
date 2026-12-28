// Checks the date helpers for a to-do's reminder and repeat.
package com.emberr.domain.tasks

import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.NewItemDefaults
import com.emberr.domain.model.RecurrenceFrequency
import com.emberr.domain.model.RecurrenceRule
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

/** Moving a to-do's reminder, setting its repeat and giving it the defaults for new items. */
class CheckboxReminderDatesTest {

    private val saturday = LocalDate(2026, 12, 12)
    private val tuesday = LocalDate(2026, 12, 15)

    /** A to-do that repeats weekly on the given day, with a reminder that day at 8:00. */
    private fun weeklyTodoOn(date: LocalDate) = CheckboxBlock(
        id = "todo",
        reminderTimestamp = reminderTimestampAt(date, 8, 0),
        recurrenceRule = RecurrenceRule(RecurrenceFrequency.WEEKLY, daysOfWeek = setOf(date.dayOfWeek))
    )

    /** Moving the reminder to another weekday moves the weekly repeat day with it. */
    @Test
    fun movingAWeeklyTodoToAnotherDayMovesItsRepeatDayToo() {
        val rule = weeklyTodoOn(saturday).recurrenceRuleForReminderAt(reminderTimestampAt(tuesday, 8, 0))

        assertEquals(setOf(DayOfWeek.TUESDAY), rule?.daysOfWeek)
    }

    /** A to-do without a date that starts repeating gets an all-day reminder on its first repeat day, not on its page's day. */
    @Test
    fun aTodoWithoutADateThatStartsRepeatingGetsAnAllDayReminderOnItsFirstRepeatDay() {
        val mondays = RecurrenceRule(RecurrenceFrequency.WEEKLY, daysOfWeek = setOf(DayOfWeek.MONDAY))

        val repeating = CheckboxBlock(id = "todo").withRepeat(mondays, dailyPageDate = tuesday, newItemDefaults = NewItemDefaults())

        assertEquals(reminderTimestampAt(LocalDate(2026, 12, 21), 9, 0), repeating?.reminderTimestamp)
        assertEquals(AllDaySpan(), repeating?.allDay)
    }

    /** The first date brings the default reminders and duration, and moving the to-do later leaves what the person picked alone. */
    @Test
    fun onlyTheFirstDateGivesATodoTheDefaults() {
        val chosenDefaults = NewItemDefaults(timedReminderMinutesBefore = listOf(10), durationMinutes = 60)

        val dated = CheckboxBlock(id = "todo").withReminderDate(reminderTimestampAt(saturday, 8, 0), allDay = null, newItemDefaults = chosenDefaults)
        val moved = dated.copy(reminderMinutesBefore = listOf(60), durationMinutes = 45)
            .withReminderDate(reminderTimestampAt(tuesday, 8, 0), allDay = null, newItemDefaults = chosenDefaults)

        assertEquals(listOf(10), dated.reminderMinutesBefore)
        assertEquals(60, dated.durationMinutes)
        assertEquals(listOf(60), moved.reminderMinutesBefore)
        assertEquals(45, moved.durationMinutes)
    }

    /** Older app versions only read the all-day reminder switch, so "no reminder" by default has to turn it off. */
    @Test
    fun noDefaultAllDayRemindersAlsoTurnsOffTheSwitchOlderVersionsRead() {
        val noAllDayReminders = NewItemDefaults(allDayReminderMinutesBefore = emptyList())

        val dated = CheckboxBlock(id = "todo").withReminderDate(reminderTimestampAt(saturday, 9, 0), AllDaySpan(), noAllDayReminders)

        assertEquals(emptyList(), dated.reminderMinutesBefore)
        assertEquals(false, dated.allDay?.isReminderOn)
    }
}
