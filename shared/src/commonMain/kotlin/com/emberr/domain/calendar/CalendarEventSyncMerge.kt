// Decides which copy of a calendar event wins when two devices both have it.
package com.emberr.domain.calendar

import com.emberr.data.local.room.entity.CalendarEventChangeEntity
import com.emberr.data.local.room.entity.CalendarEventEntity
import kotlinx.serialization.json.Json

private val tieBreakJson = Json { encodeDefaults = true }

/** True when the incoming event is newer; on a tie, the larger saved text wins so every device keeps the same copy. */
fun incomingEventWins(localEvent: CalendarEventEntity?, incomingEvent: CalendarEventEntity): Boolean {
    if (localEvent == null) return true
    if (incomingEvent.updatedAt != localEvent.updatedAt) return incomingEvent.updatedAt > localEvent.updatedAt
    return incomingWinsTie(
        localText = tieBreakTextOf(localEvent.copy(reminderMinutesBefore = null)),
        incomingText = tieBreakTextOf(incomingEvent.copy(reminderMinutesBefore = null)),
        localReminders = localEvent.reminderMinutesBefore,
        incomingReminders = incomingEvent.reminderMinutesBefore
    )
}

/** True when the incoming changed day is newer; on a tie, the larger saved text wins so every device keeps the same copy. */
fun incomingEventChangeWins(localChange: CalendarEventChangeEntity?, incomingChange: CalendarEventChangeEntity): Boolean {
    if (localChange == null) return true
    if (incomingChange.updatedAt != localChange.updatedAt) return incomingChange.updatedAt > localChange.updatedAt
    return incomingWinsTie(
        localText = tieBreakTextOf(localChange.copy(overrideReminderMinutesBefore = null)),
        incomingText = tieBreakTextOf(incomingChange.copy(overrideReminderMinutesBefore = null)),
        localReminders = localChange.overrideReminderMinutesBefore,
        incomingReminders = incomingChange.overrideReminderMinutesBefore
    )
}

/** Compares the rest of the row first, then the reminder list, where a missing list loses because older app versions drop it. */
private fun incomingWinsTie(localText: String, incomingText: String, localReminders: String?, incomingReminders: String?): Boolean {
    if (localText != incomingText) return incomingText > localText
    if (incomingReminders == null) return false
    return localReminders == null || incomingReminders > localReminders
}

/** One event and its changed days from both sides, keeping the winning copy of each row. */
fun mergeCalendarEventSyncPayloads(
    localPayload: CalendarEventSyncPayload,
    serverPayload: CalendarEventSyncPayload
): CalendarEventSyncPayload {
    val mergedEvent = if (incomingEventWins(localPayload.event, serverPayload.event)) serverPayload.event else localPayload.event
    val mergedChangesByDate = localPayload.changes.associateByTo(LinkedHashMap()) { change -> change.occurrenceDate }
    serverPayload.changes.forEach { serverChange ->
        if (incomingEventChangeWins(mergedChangesByDate[serverChange.occurrenceDate], serverChange)) {
            mergedChangesByDate[serverChange.occurrenceDate] = serverChange
        }
    }
    return calendarEventSyncPayloadOf(mergedEvent, mergedChangesByDate.values.toList())
}

/** True when uploading the local rows would change nothing on the server. */
fun serverPayloadHasEveryLocalRow(serverPayload: CalendarEventSyncPayload, localPayload: CalendarEventSyncPayload): Boolean {
    if (incomingEventWins(serverPayload.event, localPayload.event)) return false
    val serverChangesByDate = serverPayload.changes.associateBy { change -> change.occurrenceDate }
    return localPayload.changes.none { localChange -> incomingEventChangeWins(serverChangesByDate[localChange.occurrenceDate], localChange) }
}

/** The event as text, for comparing two copies saved at the same moment. */
private fun tieBreakTextOf(event: CalendarEventEntity): String = tieBreakJson.encodeToString(CalendarEventEntity.serializer(), event)

/** The changed day as text, for comparing two copies saved at the same moment. */
private fun tieBreakTextOf(change: CalendarEventChangeEntity): String =
    tieBreakJson.encodeToString(CalendarEventChangeEntity.serializer(), change)
