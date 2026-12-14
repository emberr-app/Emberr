package com.emberr.domain.people

import com.emberr.domain.calendar.CalendarItem
import com.emberr.domain.calendar.lastShownDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

private const val MILLIS_PER_MINUTE = 60_000L

data class CalendarItemsWithPerson(
    val upcoming: List<CalendarItem>,
    val past: List<CalendarItem>
)

fun calendarItemsWithPerson(
    personNoteId: String,
    itemsAndOccurrences: List<CalendarItem>,
    now: Instant,
    timeZone: TimeZone
): CalendarItemsWithPerson {
    val itemsWithThisPerson = itemsAndOccurrences.filter { item -> personNoteId in item.personNoteIds }
    val (upcoming, past) = itemsWithThisPerson.partition { item -> isStillAhead(item, now, timeZone) }
    return CalendarItemsWithPerson(
        upcoming = upcoming
            .sortedBy { item -> item.startTimestamp }
            .distinctBy { item -> item.kind to item.id },
        past = past.sortedByDescending { item -> item.startTimestamp }
    )
}

private fun isStillAhead(item: CalendarItem, now: Instant, timeZone: TimeZone): Boolean {
    if (item.allDay != null) return item.lastShownDate() >= now.toLocalDateTime(timeZone).date
    return item.startTimestamp + item.durationMinutes * MILLIS_PER_MINUTE > now.toEpochMilliseconds()
}
