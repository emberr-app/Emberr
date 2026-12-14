package com.emberr.domain.repository

import com.emberr.data.local.room.entity.CalendarEventChangeEntity
import com.emberr.data.local.room.entity.CalendarEventEntity
import com.emberr.domain.calendar.CalendarEventSyncPayload
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.RecurrenceEditScope
import kotlinx.coroutines.flow.Flow

interface CalendarEventRepository {
    fun observeEvents(): Flow<List<CalendarEventEntity>>
    fun observeEventChanges(): Flow<List<CalendarEventChangeEntity>>
    suspend fun getEvent(eventId: String): CalendarEventEntity?
    suspend fun getDeletedEventIds(): Set<String>
    suspend fun createEvent(event: CalendarEventEntity)
    suspend fun updateEvent(event: CalendarEventEntity)
    suspend fun deleteEvent(eventId: String)
    suspend fun countEventsInCategory(categoryId: String?): Int
    suspend fun clearEventsInCategory(categoryId: String?)
    suspend fun getCategoryIdsUsedByEvents(categoryIds: Collection<String>): Set<String>
    suspend fun replaceCategoryIdWhileSyncLockHeld(removedCategoryId: String, survivorCategoryId: String): Int
    suspend fun saveImportedEvents(importedEvents: List<CalendarEventEntity>, importedChanges: List<CalendarEventChangeEntity>)
    suspend fun saveConvertedEventsWhileSyncLockHeld(
        convertedEvents: List<CalendarEventEntity>,
        convertedChanges: List<CalendarEventChangeEntity>
    )
    suspend fun applyScopedDelete(eventId: String, occurrenceDate: String, scope: RecurrenceEditScope)
    suspend fun applyScopedEdit(eventId: String, occurrenceDate: String, scope: RecurrenceEditScope, editedEvent: CalendarEventEntity)
    suspend fun applyScopedMove(
        eventId: String,
        occurrenceDate: String,
        targetDate: String,
        scope: RecurrenceEditScope,
        timestamp: Long,
        allDay: AllDaySpan?
    )
    suspend fun getEventsModifiedSinceIncludingDeleted(timestamp: Long): List<CalendarEventEntity>
    suspend fun getEventChangesModifiedSinceIncludingDeleted(timestamp: Long): List<CalendarEventChangeEntity>
    suspend fun getEventSyncPayloadIncludingDeleted(eventId: String): CalendarEventSyncPayload?
    suspend fun getEventSyncPayloadsIncludingDeleted(): List<CalendarEventSyncPayload>
    suspend fun getEventSyncPayloadsConvertedFromTasksDeletedSince(timestamp: Long): List<CalendarEventSyncPayload>
    suspend fun applyIncomingEventsWhileSyncLockHeld(
        incomingEvents: List<CalendarEventEntity>,
        incomingChanges: List<CalendarEventChangeEntity>
    ): List<String>
}
