// Turns saved events and their changed days into the calendar items shown on each date.
package com.emberr.domain.calendar

import com.emberr.data.local.room.entity.CalendarEventChangeEntity
import com.emberr.data.local.room.entity.CalendarEventEntity
import com.emberr.data.local.room.entity.personNoteIdsFromColumn
import com.emberr.data.local.room.entity.toRecurrenceRule
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.RecurrenceEngine
import com.emberr.domain.model.placeCoordinatesOrNull
import com.emberr.domain.model.reminderMinutesBeforeFromColumn
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

fun expandEventOccurrences(
    events: List<CalendarEventEntity>,
    changes: List<CalendarEventChangeEntity>,
    firstDate: LocalDate,
    lastDate: LocalDate
): List<CalendarItem> {
    val changesByEventAndDate = changes.associateBy { change -> change.eventId to change.occurrenceDate }
    val changesByEvent = changes.groupBy { change -> change.eventId }
    return events.flatMap { event ->
        val eventChanges = changesByEvent[event.eventId].orEmpty()
        occurrencesOf(event, eventChanges, changesByEventAndDate, firstDate, lastDate)
    }
}

fun nextOrLastEventOccurrences(
    events: List<CalendarEventEntity>,
    changes: List<CalendarEventChangeEntity>,
    today: LocalDate
): List<CalendarItem> {
    val changesByEventAndDate = changes.associateBy { change -> change.eventId to change.occurrenceDate }
    return events.mapNotNull { event ->
        val rule = event.toRecurrenceRule() ?: return@mapNotNull event.toCalendarItem()
        val anchor = event.startDateOrNull() ?: return@mapNotNull null
        val occurrenceDate = RecurrenceEngine.nextOrLastOccurrence(rule, anchor, today) { date ->
            changesByEventAndDate[event.eventId to date.toString()]?.isCancelled == true
        } ?: return@mapNotNull null
        event.occurrenceItem(occurrenceDate, changesByEventAndDate[event.eventId to occurrenceDate.toString()])
    }
}

/** This event as the calendar shows it on its first day. */
fun CalendarEventEntity.toCalendarItem(): CalendarItem = CalendarItem(
    kind = CalendarItemKind.Event,
    id = eventId,
    title = title,
    dateString = startDate,
    occurrenceDateString = startDate,
    startTimestamp = startTimestamp,
    durationMinutes = durationMinutes,
    allDay = allDaySpanOrNull(isAllDay, allDayLengthInDays, isAllDayReminderOn),
    recurrenceRule = toRecurrenceRule(),
    categoryId = categoryId,
    url = url,
    description = description,
    location = location,
    locationCoordinates = placeCoordinatesOrNull(locationLatitude, locationLongitude),
    personNoteIds = personNoteIdsFromColumn(personNoteIds),
    reminderMinutesBefore = reminderMinutesBeforeFromColumn(reminderMinutesBefore)
)

private fun occurrencesOf(
    event: CalendarEventEntity,
    eventChanges: List<CalendarEventChangeEntity>,
    changesByEventAndDate: Map<Pair<String, String>, CalendarEventChangeEntity>,
    firstDate: LocalDate,
    lastDate: LocalDate
): List<CalendarItem> {
    val rule = event.toRecurrenceRule()
    if (rule == null) return listOf(event.toCalendarItem()).filter { item -> item.isShownWithin(firstDate, lastDate) }
    val anchor = event.startDateOrNull() ?: return emptyList()

    val longestLengthInDays = longestAllDayLengthInDays(
        isAllDay = event.isAllDay,
        allDayLengthInDays = event.allDayLengthInDays,
        overriddenLengthsInDays = eventChanges.mapNotNull { change -> change.overrideAllDayLengthInDays }
    )
    val datesOfOccurrencesWithMovedTime = eventChanges
        .filter { change -> change.overrideTimestamp != null && !change.isCancelled }
        .mapNotNull { change -> runCatching { LocalDate.parse(change.occurrenceDate) }.getOrNull() }
    val occurrences = occurrenceDatesNearRange(rule, anchor, firstDate, lastDate, longestLengthInDays, datesOfOccurrencesWithMovedTime)
        .mapNotNull { date -> event.occurrenceItem(date, changesByEventAndDate[event.eventId to date.toString()]) }
    return occurrences.filter { item -> item.isShownWithin(firstDate, lastDate) }
}

/** One repeat day of the event with that day's own changes, or null when the day is cancelled. */
private fun CalendarEventEntity.occurrenceItem(occurrenceDate: LocalDate, change: CalendarEventChangeEntity?): CalendarItem? {
    if (change?.isCancelled == true) return null
    val timestamp = change?.overrideTimestamp ?: RecurrenceEngine.retargetTimestampToDate(startTimestamp, occurrenceDate)
    val shownOnDate = if (change?.overrideTimestamp != null) dateOf(timestamp) else occurrenceDate
    val hasLocationOverride = change?.overrideLocation != null
    return CalendarItem(
        kind = CalendarItemKind.Event,
        id = eventId,
        title = change?.overrideTitle ?: title,
        dateString = shownOnDate.toString(),
        occurrenceDateString = occurrenceDate.toString(),
        startTimestamp = timestamp,
        durationMinutes = change?.overrideDurationMinutes ?: durationMinutes,
        allDay = allDaySpanOrNull(
            isAllDay = change?.overrideIsAllDay ?: isAllDay,
            lengthInDays = change?.overrideAllDayLengthInDays ?: allDayLengthInDays,
            isReminderOn = change?.overrideIsAllDayReminderOn ?: isAllDayReminderOn
        ),
        recurrenceRule = toRecurrenceRule(),
        categoryId = change?.overrideCategoryId ?: categoryId,
        url = change?.overrideUrl ?: url,
        description = change?.overrideDescription ?: description,
        location = change?.overrideLocation ?: location,
        locationCoordinates = if (hasLocationOverride) {
            placeCoordinatesOrNull(change?.overrideLocationLatitude, change?.overrideLocationLongitude)
        } else {
            placeCoordinatesOrNull(locationLatitude, locationLongitude)
        },
        personNoteIds = personNoteIdsFromColumn(change?.overridePersonNoteIds ?: personNoteIds),
        reminderMinutesBefore = reminderMinutesBeforeFromColumn(change?.overrideReminderMinutesBefore ?: reminderMinutesBefore)
    )
}

private fun allDaySpanOrNull(isAllDay: Boolean, lengthInDays: Int, isReminderOn: Boolean): AllDaySpan? =
    if (isAllDay) AllDaySpan(lengthInDays = lengthInDays, isReminderOn = isReminderOn) else null

private fun CalendarEventEntity.startDateOrNull(): LocalDate? = runCatching { LocalDate.parse(startDate) }.getOrNull()

private fun dateOf(timestamp: Long): LocalDate =
    Instant.fromEpochMilliseconds(timestamp).toLocalDateTime(TimeZone.currentSystemDefault()).date
