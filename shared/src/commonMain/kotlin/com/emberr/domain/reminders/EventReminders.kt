// Finds the next and the latest reminder of a calendar event, and checks when it starts.
package com.emberr.domain.reminders

import com.emberr.data.local.room.entity.CalendarEventChangeEntity
import com.emberr.data.local.room.entity.CalendarEventEntity
import com.emberr.data.local.room.entity.toRecurrenceRule
import com.emberr.domain.calendar.CalendarItem
import com.emberr.domain.calendar.expandEventOccurrences
import com.emberr.domain.calendar.toCalendarItem
import com.emberr.domain.model.RecurrenceEngine
import com.emberr.domain.model.longestReminderLeadInDays
import com.emberr.domain.model.reminderMinutesBeforeFromColumn
import com.emberr.domain.model.reminderTimesOf
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

private const val EVENT_REMINDER_ID_PREFIX = "event_"

/** One reminder of an event, and the start of the event day it is about. */
data class EventReminder(
    val eventId: String,
    val title: String,
    val isAllDay: Boolean,
    val shownDateString: String,
    val timestamp: Long,
    val startTimestamp: Long
)

/** The alarm id of an event. */
fun eventReminderId(eventId: String): String = EVENT_REMINDER_ID_PREFIX + eventId

/** The event an alarm id belongs to, or null when the alarm is not for an event. */
fun eventIdOfReminder(reminderId: String): String? =
    reminderId.takeIf { it.startsWith(EVENT_REMINDER_ID_PREFIX) }?.removePrefix(EVENT_REMINDER_ID_PREFIX)

/** The first reminder of an event that rings after now, or null when none is left. */
fun nextEventReminder(event: CalendarEventEntity, changes: List<CalendarEventChangeEntity>, nowMillis: Long): EventReminder? {
    val today = dateOf(nowMillis)
    val lastDateLookedAt = firstOccurrenceAfterRescheduleHorizon(event, changes, today)
        ?: today.plus(RESCHEDULE_HORIZON_DAYS + longestLeadInDays(event, changes), DateTimeUnit.DAY)
    return remindersBetween(event, changes, today, lastDateLookedAt).firstOrNull { reminder -> reminder.timestamp > nowMillis }
}

/** The reminder of an event that rang last, or null when none has. */
fun latestPastEventReminder(event: CalendarEventEntity, changes: List<CalendarEventChangeEntity>, nowMillis: Long): EventReminder? {
    val today = dateOf(nowMillis)
    val firstDateLookedAt = today.minus(RESCHEDULE_HORIZON_DAYS, DateTimeUnit.DAY)
    val lastDateLookedAt = today.plus(longestLeadInDays(event, changes), DateTimeUnit.DAY)
    return remindersBetween(event, changes, firstDateLookedAt, lastDateLookedAt).lastOrNull { reminder -> reminder.timestamp <= nowMillis }
}

/** True when the event, or one of its repeat days, starts at exactly this time. */
fun isEventStartingAt(event: CalendarEventEntity, changes: List<CalendarEventChangeEntity>, startTimestamp: Long): Boolean {
    val startDate = dateOf(startTimestamp)
    return occurrencesBetween(event, changes, startDate, startDate).any { occurrence -> occurrence.startTimestamp == startTimestamp }
}

/** How many days ahead any day of the event can remind. */
private fun longestLeadInDays(event: CalendarEventEntity, changes: List<CalendarEventChangeEntity>): Int =
    (changes.map { change -> change.overrideReminderMinutesBefore } + event.reminderMinutesBefore)
        .maxOf { column -> longestReminderLeadInDays(reminderMinutesBeforeFromColumn(column)) }

/** The first repeat day after the days normally searched, so an event that repeats rarely still gets its reminder. */
private fun firstOccurrenceAfterRescheduleHorizon(
    event: CalendarEventEntity,
    changes: List<CalendarEventChangeEntity>,
    today: LocalDate
): LocalDate? {
    val rule = event.toRecurrenceRule() ?: return null
    val anchor = runCatching { LocalDate.parse(event.startDate) }.getOrNull() ?: return null
    val cancelledDates = changes.filter { change -> change.isCancelled }.map { change -> change.occurrenceDate }.toSet()
    var occurrence = RecurrenceEngine.nextOccurrence(rule, anchor, after = today.plus(RESCHEDULE_HORIZON_DAYS + longestLeadInDays(event, changes), DateTimeUnit.DAY))
    while (occurrence != null && occurrence.toString() in cancelledDates) {
        occurrence = RecurrenceEngine.nextOccurrence(rule, anchor, after = occurrence)
    }
    return occurrence
}

/** Every reminder of the event days between two dates, earliest first. */
private fun remindersBetween(
    event: CalendarEventEntity,
    changes: List<CalendarEventChangeEntity>,
    firstDate: LocalDate,
    lastDate: LocalDate
): List<EventReminder> =
    occurrencesBetween(event, changes, firstDate, lastDate)
        .flatMap { occurrence -> occurrence.reminders() }
        .sortedBy { reminder -> reminder.timestamp }

/** The event's repeat days between two dates; an event that doesn't repeat is always included. */
private fun occurrencesBetween(
    event: CalendarEventEntity,
    changes: List<CalendarEventChangeEntity>,
    firstDate: LocalDate,
    lastDate: LocalDate
): List<CalendarItem> =
    if (event.toRecurrenceRule() == null) {
        listOf(event.toCalendarItem())
    } else {
        expandEventOccurrences(listOf(event), changes, firstDate, lastDate)
    }

/** Every reminder of one event day. */
private fun CalendarItem.reminders(): List<EventReminder> =
    reminderTimesOf(startTimestamp, allDay, reminderMinutesBefore).map { reminderTime ->
        EventReminder(
            eventId = id,
            title = title,
            isAllDay = allDay != null,
            shownDateString = reminderTime.shownDate.toString(),
            timestamp = reminderTime.timestamp,
            startTimestamp = startTimestamp
        )
    }

/** The day of a timestamp in the device's time zone. */
private fun dateOf(timestamp: Long): LocalDate =
    Instant.fromEpochMilliseconds(timestamp).toLocalDateTime(TimeZone.currentSystemDefault()).date
