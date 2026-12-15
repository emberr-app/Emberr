// Checks the date helpers for a to-do's reminder and repeat.
package com.emberr.domain.tasks

import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.RecurrenceFrequency
import com.emberr.domain.model.RecurrenceRule
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

/** Moving a to-do's reminder and setting its repeat. */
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

        val repeating = CheckboxBlock(id = "todo").withRepeat(mondays, dailyPageDate = tuesday)

        assertEquals(reminderTimestampAt(LocalDate(2026, 12, 21), 9, 0), repeating?.reminderTimestamp)
        assertEquals(AllDaySpan(), repeating?.allDay)
    }
}
