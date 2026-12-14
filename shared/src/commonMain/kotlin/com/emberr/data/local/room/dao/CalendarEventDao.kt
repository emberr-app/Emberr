package com.emberr.data.local.room.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.emberr.data.local.room.entity.CalendarEventEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CalendarEventDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(event: CalendarEventEntity)

    @Query("SELECT * FROM calendar_events WHERE eventId = :eventId AND isDeleted = 0 LIMIT 1")
    suspend fun getEvent(eventId: String): CalendarEventEntity?

    @Query("SELECT * FROM calendar_events WHERE eventId = :eventId LIMIT 1")
    suspend fun getEventIncludingDeleted(eventId: String): CalendarEventEntity?

    @Query("SELECT * FROM calendar_events WHERE isDeleted = 0")
    fun getAllEventsFlow(): Flow<List<CalendarEventEntity>>

    @Query("SELECT * FROM calendar_events WHERE isDeleted = 0")
    suspend fun getAllEvents(): List<CalendarEventEntity>

    @Query("SELECT * FROM calendar_events")
    suspend fun getAllEventsIncludingDeleted(): List<CalendarEventEntity>

    @Query("SELECT * FROM calendar_events WHERE updatedAt > :timestamp")
    suspend fun getEventsModifiedSinceIncludingDeleted(timestamp: Long): List<CalendarEventEntity>

    @Query(
        "SELECT * FROM calendar_events WHERE eventId IN (SELECT blockId FROM note_blocks WHERE isDeleted = 1 AND updatedAt > :timestamp) " +
            "OR (eventId GLOB :importedEventIdPrefix || '*' AND startDate IN " +
            "(SELECT dateString FROM self_host_deleted_notes WHERE isDaily = 1 AND deletedAt > :timestamp))"
    )
    suspend fun getEventsConvertedFromTasksDeletedSince(timestamp: Long, importedEventIdPrefix: String): List<CalendarEventEntity>

    @Query("SELECT eventId FROM calendar_events WHERE isDeleted = 1")
    suspend fun getDeletedEventIds(): List<String>

    @Query("UPDATE calendar_events SET isDeleted = 1, updatedAt = :updatedAt WHERE eventId = :eventId AND isDeleted = 0")
    suspend fun softDeleteEvent(eventId: String, updatedAt: Long)

    @Query("SELECT DISTINCT categoryId FROM calendar_events WHERE categoryId IN (:categoryIds) AND isDeleted = 0")
    suspend fun getCategoryIdsUsedBy(categoryIds: List<String>): List<String>

    @Query("UPDATE calendar_events SET categoryId = :newCategoryId, updatedAt = :updatedAt WHERE categoryId = :oldCategoryId AND isDeleted = 0")
    suspend fun replaceCategoryId(oldCategoryId: String, newCategoryId: String, updatedAt: Long): Int
}
