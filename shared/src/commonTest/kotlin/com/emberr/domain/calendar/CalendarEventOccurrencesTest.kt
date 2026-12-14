package com.emberr.domain.calendar

import com.emberr.data.local.room.entity.CalendarEventChangeEntity
import com.emberr.data.local.room.entity.CalendarEventEntity
import com.emberr.data.local.room.entity.withRecurrenceRule
import com.emberr.domain.model.RecurrenceFrequency
import com.emberr.domain.model.RecurrenceRule
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals

class CalendarEventOccurrencesTest {

    private fun at(year: Int, month: Int, day: Int, hour: Int): Long =
        LocalDateTime(year, month, day, hour, 0).toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()

    private val weeklyStandup = CalendarEventEntity(
        eventId = "standup",
        title = "Standup",
        startDate = "2026-10-05",
        startTimestamp = at(2026, 10, 5, 9),
        createdAt = 0L,
        updatedAt = 0L
    ).withRecurrenceRule(RecurrenceRule(frequency = RecurrenceFrequency.WEEKLY))

    @Test
    fun aWeeklyEventSkipsItsCancelledDayAndShowsItsMovedDayWithTheNewDetails() {
        val changes = listOf(
            CalendarEventChangeEntity(eventId = "standup", occurrenceDate = "2026-10-12", isCancelled = true, updatedAt = 0L),
            CalendarEventChangeEntity(
                eventId = "standup",
                occurrenceDate = "2026-10-19",
                overrideTimestamp = at(2026, 10, 21, 14),
                overrideTitle = "Moved standup",
                updatedAt = 0L
            )
        )

        val occurrences = expandEventOccurrences(listOf(weeklyStandup), changes, LocalDate(2026, 10, 5), LocalDate(2026, 10, 26))

        assertEquals(listOf("2026-10-05", "2026-10-21", "2026-10-26"), occurrences.map { it.dateString }.sorted())
        val moved = occurrences.single { it.dateString == "2026-10-21" }
        assertEquals("2026-10-19", moved.occurrenceDateString)
        assertEquals("Moved standup", moved.title)
        assertEquals(at(2026, 10, 21, 14), moved.startTimestamp)
    }

    @Test
    fun aDayMovedIntoTheRangeFromOutsideItIsShown() {
        val changes = listOf(
            CalendarEventChangeEntity(
                eventId = "standup",
                occurrenceDate = "2026-11-02",
                overrideTimestamp = at(2026, 10, 30, 9),
                updatedAt = 0L
            )
        )

        val occurrences = expandEventOccurrences(listOf(weeklyStandup), changes, LocalDate(2026, 10, 27), LocalDate(2026, 10, 31))

        assertEquals(listOf("2026-10-30"), occurrences.map { it.dateString })
        assertEquals("2026-11-02", occurrences.single().occurrenceDateString)
    }

    @Test
    fun aThreeDayWeeklyEventThatStartedTheDayBeforeTheRangeIsShown() {
        val weeklyRetreat = weeklyStandup.copy(eventId = "retreat", isAllDay = true, allDayLengthInDays = 3)

        val occurrences = expandEventOccurrences(listOf(weeklyRetreat), emptyList(), LocalDate(2026, 10, 13), LocalDate(2026, 10, 13))

        assertEquals(listOf("2026-10-12"), occurrences.map { it.dateString })
    }
}
