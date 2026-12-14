package com.emberr.domain.calendar

import com.emberr.data.local.room.entity.CalendarEventChangeEntity
import com.emberr.data.local.room.entity.CalendarEventEntity
import kotlinx.serialization.Serializable

@Serializable
data class CalendarEventSyncPayload(
    val event: CalendarEventEntity,
    val changes: List<CalendarEventChangeEntity> = emptyList()
) {
    fun newestUpdatedAt(): Long = maxOf(event.updatedAt, changes.maxOfOrNull { change -> change.updatedAt } ?: 0L)

    fun withEventId(eventId: String): CalendarEventSyncPayload =
        CalendarEventSyncPayload(
            event = event.copy(eventId = eventId),
            changes = changes.map { change -> change.copy(eventId = eventId) }
        )
}

fun calendarEventSyncPayloadOf(event: CalendarEventEntity, changes: List<CalendarEventChangeEntity>): CalendarEventSyncPayload =
    CalendarEventSyncPayload(event = event, changes = changes.sortedBy { change -> change.occurrenceDate })

fun calendarEventSyncPayloadsOf(
    events: List<CalendarEventEntity>,
    changes: List<CalendarEventChangeEntity>
): List<CalendarEventSyncPayload> {
    val changesByEventId = changes.groupBy { change -> change.eventId }
    return events.map { event -> calendarEventSyncPayloadOf(event, changesByEventId[event.eventId].orEmpty()) }
}
