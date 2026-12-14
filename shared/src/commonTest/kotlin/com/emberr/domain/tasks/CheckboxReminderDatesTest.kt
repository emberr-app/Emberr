package com.emberr.domain.tasks

import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.RecurrenceFrequency
import com.emberr.domain.model.RecurrenceRule
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class CheckboxReminderDatesTest {

    private val saturday = LocalDate(2026, 12, 12)
    private val tuesday = LocalDate(2026, 12, 15)

    private fun weeklyTodoOn(date: LocalDate) = CheckboxBlock(
        id = "todo",
        reminderTimestamp = reminderTimestampAt(date, 8, 0),
        recurrenceRule = RecurrenceRule(RecurrenceFrequency.WEEKLY, daysOfWeek = setOf(date.dayOfWeek))
    )

    @Test
    fun movingAWeeklyTodoToAnotherDayMovesItsRepeatDayToo() {
        val rule = weeklyTodoOn(saturday).recurrenceRuleForReminderAt(reminderTimestampAt(tuesday, 8, 0))

        assertEquals(setOf(DayOfWeek.TUESDAY), rule?.daysOfWeek)
    }
}
