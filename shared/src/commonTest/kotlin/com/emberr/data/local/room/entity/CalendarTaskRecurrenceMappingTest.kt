package com.emberr.data.local.room.entity

import com.emberr.domain.model.RecurrenceFrequency
import com.emberr.domain.model.RecurrenceRule
import kotlinx.datetime.DayOfWeek
import kotlin.test.Test
import kotlin.test.assertEquals

class CalendarTaskRecurrenceMappingTest {

    private fun task(
        recurrenceFrequency: RecurrenceFrequency? = null,
        recurrenceInterval: Int = 1,
        recurrenceDaysOfWeek: String? = null,
        recurrenceUntil: String? = null
    ) = CalendarTaskEntity(
        blockId = "block-1",
        noteId = "note-1",
        text = "Call the plumber",
        isChecked = false,
        targetDate = "2026-01-05",
        reminderTimestamp = 1_700_000_000_000L,
        sourceType = TaskSource.NOTE,
        recurrenceFrequency = recurrenceFrequency,
        recurrenceInterval = recurrenceInterval,
        recurrenceDaysOfWeek = recurrenceDaysOfWeek,
        recurrenceUntil = recurrenceUntil
    )

    @Test
    fun aRepeatingRuleSurvivesARoundTripThroughTheDatabaseColumns() {
        val originals = listOf(
            RecurrenceRule(RecurrenceFrequency.DAILY, interval = 1),
            RecurrenceRule(RecurrenceFrequency.DAILY, interval = 5, untilDateString = "2026-06-30"),
            RecurrenceRule(
                frequency = RecurrenceFrequency.WEEKLY,
                interval = 2,
                daysOfWeek = setOf(DayOfWeek.TUESDAY, DayOfWeek.FRIDAY, DayOfWeek.SUNDAY),
                untilDateString = "2027-01-01"
            ),
            RecurrenceRule(RecurrenceFrequency.MONTHLY, interval = 3),
            RecurrenceRule(RecurrenceFrequency.YEARLY, interval = 1, untilDateString = "2030-12-31")
        )

        originals.forEach { original ->
            val (frequency, interval, daysOfWeek) = original.toEntityColumns()

            val restored = task(
                recurrenceFrequency = frequency,
                recurrenceInterval = interval,
                recurrenceDaysOfWeek = daysOfWeek,
                recurrenceUntil = original.untilDateString
            ).toRecurrenceRule()

            assertEquals(original, restored, "round trip changed $original")
        }
    }
}
