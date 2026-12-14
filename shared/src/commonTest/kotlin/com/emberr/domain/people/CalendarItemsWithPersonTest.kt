package com.emberr.domain.people

import com.emberr.domain.calendar.CalendarItem
import com.emberr.domain.calendar.CalendarItemKind
import com.emberr.domain.model.RecurrenceFrequency
import com.emberr.domain.model.RecurrenceRule
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals

class CalendarItemsWithPersonTest {

    private val timeZone = TimeZone.UTC
    private val now = LocalDateTime(2026, 11, 1, 12, 0).toInstant(timeZone)

    private fun item(
        id: String,
        startsAt: LocalDateTime,
        kind: CalendarItemKind = CalendarItemKind.Event,
        durationMinutes: Int = 30,
        repeatsWeekly: Boolean = false,
        personNoteIds: List<String> = listOf("maya")
    ) = CalendarItem(
        kind = kind,
        id = id,
        title = id,
        dateString = startsAt.date.toString(),
        occurrenceDateString = startsAt.date.toString(),
        startTimestamp = startsAt.toInstant(timeZone).toEpochMilliseconds(),
        durationMinutes = durationMinutes,
        allDay = null,
        recurrenceRule = if (repeatsWeekly) RecurrenceRule(frequency = RecurrenceFrequency.WEEKLY) else null,
        categoryId = null,
        personNoteIds = personNoteIds
    )

    @Test
    fun itemsAreSplitIntoUpcomingSoonestFirstAndPastNewestFirstWithOneRowPerRepeatingItemAhead() {
        val items = listOf(
            item("next week", LocalDateTime(2026, 11, 8, 9, 0)),
            item("ended this morning", LocalDateTime(2026, 11, 1, 9, 0)),
            item("still going", LocalDateTime(2026, 11, 1, 11, 45), kind = CalendarItemKind.Task),
            item("last month", LocalDateTime(2026, 10, 1, 9, 0)),
            item("weekly", LocalDateTime(2026, 11, 3, 9, 0), repeatsWeekly = true),
            item("weekly", LocalDateTime(2026, 11, 10, 9, 0), repeatsWeekly = true),
            item("weekly", LocalDateTime(2026, 10, 27, 9, 0), repeatsWeekly = true),
            item("someone else", LocalDateTime(2026, 11, 2, 9, 0), personNoteIds = listOf("sam"))
        )

        val split = calendarItemsWithPerson("maya", items, now, timeZone)

        assertEquals(listOf("still going", "weekly", "next week"), split.upcoming.map { it.id })
        assertEquals("2026-11-03", split.upcoming.single { it.id == "weekly" }.dateString)
        assertEquals(listOf("ended this morning", "weekly", "last month"), split.past.map { it.id })
    }
}
