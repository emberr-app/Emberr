package com.emberr.domain.calendar

import com.emberr.data.local.room.entity.CalendarEventChangeEntity
import com.emberr.data.local.room.entity.CalendarEventEntity
import kotlinx.serialization.json.Json

private val tieBreakJson = Json { encodeDefaults = true }

fun incomingEventWins(localEvent: CalendarEventEntity?, incomingEvent: CalendarEventEntity): Boolean =
    localEvent == null || incomingEvent.updatedAt > localEvent.updatedAt ||
        (incomingEvent.updatedAt == localEvent.updatedAt && tieBreakTextOf(incomingEvent) > tieBreakTextOf(localEvent))

fun incomingEventChangeWins(localChange: CalendarEventChangeEntity?, incomingChange: CalendarEventChangeEntity): Boolean =
    localChange == null || incomingChange.updatedAt > localChange.updatedAt ||
        (incomingChange.updatedAt == localChange.updatedAt && tieBreakTextOf(incomingChange) > tieBreakTextOf(localChange))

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

fun serverPayloadHasEveryLocalRow(serverPayload: CalendarEventSyncPayload, localPayload: CalendarEventSyncPayload): Boolean {
    if (incomingEventWins(serverPayload.event, localPayload.event)) return false
    val serverChangesByDate = serverPayload.changes.associateBy { change -> change.occurrenceDate }
    return localPayload.changes.none { localChange -> incomingEventChangeWins(serverChangesByDate[localChange.occurrenceDate], localChange) }
}

private fun tieBreakTextOf(event: CalendarEventEntity): String = tieBreakJson.encodeToString(CalendarEventEntity.serializer(), event)

private fun tieBreakTextOf(change: CalendarEventChangeEntity): String =
    tieBreakJson.encodeToString(CalendarEventChangeEntity.serializer(), change)
