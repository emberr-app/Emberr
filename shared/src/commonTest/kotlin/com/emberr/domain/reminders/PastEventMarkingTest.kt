package com.emberr.domain.reminders

import com.emberr.data.local.room.entity.CalendarEventExceptionEntity
import com.emberr.data.local.room.entity.CalendarTaskEntity
import com.emberr.data.local.room.entity.TaskSource
import com.emberr.domain.model.RecurrenceFrequency
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals

class PastEventMarkingTest {

    private val berlin = TimeZone.of("Europe/Berlin")
    private val now = LocalDateTime(2026, 11, 14, 12, 0).toInstant(berlin)

    private fun event(blockId: String, day: Int, hour: Int, isChecked: Boolean = false, repeatsDaily: Boolean = false) = CalendarTaskEntity(
        blockId = blockId,
        noteId = "2026-11-$day",
        text = blockId,
        isChecked = isChecked,
        targetDate = LocalDate(2026, 11, day).toString(),
        reminderTimestamp = LocalDateTime(2026, 11, day, hour, 0).toInstant(berlin).toEpochMilliseconds(),
        sourceType = TaskSource.DAILY,
        recurrenceFrequency = if (repeatsDaily) RecurrenceFrequency.DAILY else null
    )

    private val pastLunch = event("past-lunch", day = 3, hour = 12)
    private val futureDentist = event("future-dentist", day = 20, hour = 9)
    private val tickedCall = event("ticked-call", day = 5, hour = 16, isChecked = true)
    private val dailyStandup = event("standup", day = 10, hour = 9, repeatsDaily = true)
    private val tasks = listOf(pastLunch, futureDentist, tickedCall, dailyStandup)
    private val exceptions = listOf(
        CalendarEventExceptionEntity(blockId = "standup", occurrenceDate = "2026-11-12", isCancelled = true, updatedAt = 1L),
        CalendarEventExceptionEntity(blockId = "standup", occurrenceDate = "2026-11-11", isChecked = true, updatedAt = 1L)
    )

    @Test
    fun markingAsDoneTicksOnlyEndedEventsAndEndedRepeatingDaysThatAreNotTickedYet() {
        val marks = PastEventMarking.plan(tasks, exceptions, markAsDone = true, now = now, timeZone = berlin)

        assertEquals(listOf("past-lunch"), marks.singleEvents.map { it.blockId })
        assertEquals(
            listOf(LocalDate(2026, 11, 10), LocalDate(2026, 11, 13), LocalDate(2026, 11, 14)),
            marks.repeatingDays.map { (_, date) -> date }
        )
        assertEquals(4, marks.count)
    }

    @Test
    fun markingAsNotDoneOnlyUnticksWhatIsTicked() {
        val marks = PastEventMarking.plan(tasks, exceptions, markAsDone = false, now = now, timeZone = berlin)

        assertEquals(listOf("ticked-call"), marks.singleEvents.map { it.blockId })
        assertEquals(listOf(LocalDate(2026, 11, 11)), marks.repeatingDays.map { (_, date) -> date })
    }
}
