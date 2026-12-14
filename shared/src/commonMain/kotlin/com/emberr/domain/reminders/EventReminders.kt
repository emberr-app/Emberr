package com.emberr.domain.reminders

import com.emberr.data.local.room.entity.CalendarEventChangeEntity
import com.emberr.data.local.room.entity.CalendarEventEntity
import com.emberr.data.local.room.entity.toRecurrenceRule
import com.emberr.domain.calendar.CalendarItem
import com.emberr.domain.calendar.datesShownOn
import com.emberr.domain.calendar.expandEventOccurrences
import com.emberr.domain.calendar.toCalendarItem
import com.emberr.domain.model.RecurrenceEngine
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

private const val EVENT_REMINDER_ID_PREFIX = "event_"

data class EventReminder(
    val eventId: String,
    val title: String,
    val isAllDay: Boolean,
    val shownDateString: String,
    val timestamp: Long
)

fun eventReminderId(eventId: String): String = EVENT_REMINDER_ID_PREFIX + eventId

fun eventIdOfReminder(reminderId: String): String? =
    reminderId.takeIf { it.startsWith(EVENT_REMINDER_ID_PREFIX) }?.removePrefix(EVENT_REMINDER_ID_PREFIX)

fun nextEventReminder(event: CalendarEventEntity, changes: List<CalendarEventChangeEntity>, nowMillis: Long): EventReminder? {
    val today = dateOf(nowMillis)
    val lastDateLookedAt = firstOccurrenceAfterRescheduleHorizon(event, changes, today)
        ?: today.plus(RESCHEDULE_HORIZON_DAYS, DateTimeUnit.DAY)
    return remindersBetween(event, changes, today, lastDateLookedAt).firstOrNull { reminder -> reminder.timestamp > nowMillis }
}

fun latestPastEventReminder(event: CalendarEventEntity, changes: List<CalendarEventChangeEntity>, nowMillis: Long): EventReminder? {
    val today = dateOf(nowMillis)
    val firstDateLookedAt = today.minus(RESCHEDULE_HORIZON_DAYS, DateTimeUnit.DAY)
    return remindersBetween(event, changes, firstDateLookedAt, today).lastOrNull { reminder -> reminder.timestamp <= nowMillis }
}

private fun firstOccurrenceAfterRescheduleHorizon(
    event: CalendarEventEntity,
    changes: List<CalendarEventChangeEntity>,
    today: LocalDate
): LocalDate? {
    val rule = event.toRecurrenceRule() ?: return null
    val anchor = runCatching { LocalDate.parse(event.startDate) }.getOrNull() ?: return null
    val cancelledDates = changes.filter { change -> change.isCancelled }.map { change -> change.occurrenceDate }.toSet()
    var occurrence = RecurrenceEngine.nextOccurrence(rule, anchor, after = today.plus(RESCHEDULE_HORIZON_DAYS, DateTimeUnit.DAY))
    while (occurrence != null && occurrence.toString() in cancelledDates) {
        occurrence = RecurrenceEngine.nextOccurrence(rule, anchor, after = occurrence)
    }
    return occurrence
}

private fun remindersBetween(
    event: CalendarEventEntity,
    changes: List<CalendarEventChangeEntity>,
    firstDate: LocalDate,
    lastDate: LocalDate
): List<EventReminder> {
    val occurrences = if (event.toRecurrenceRule() == null) {
        listOf(event.toCalendarItem())
    } else {
        expandEventOccurrences(listOf(event), changes, firstDate, lastDate)
    }
    return occurrences.flatMap { occurrence -> occurrence.reminders() }.sortedBy { reminder -> reminder.timestamp }
}

private fun CalendarItem.reminders(): List<EventReminder> {
    val allDay = allDay ?: return listOf(reminderOn(dateString, startTimestamp))
    if (!allDay.isReminderOn) return emptyList()
    return datesShownOn().map { date -> reminderOn(date.toString(), RecurrenceEngine.retargetTimestampToDate(startTimestamp, date)) }
}

private fun CalendarItem.reminderOn(shownDateString: String, timestamp: Long): EventReminder =
    EventReminder(
        eventId = id,
        title = title,
        isAllDay = allDay != null,
        shownDateString = shownDateString,
        timestamp = timestamp
    )

private fun dateOf(timestamp: Long): LocalDate =
    Instant.fromEpochMilliseconds(timestamp).toLocalDateTime(TimeZone.currentSystemDefault()).date
