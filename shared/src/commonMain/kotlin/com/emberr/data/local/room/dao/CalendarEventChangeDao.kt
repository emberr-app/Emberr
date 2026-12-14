package com.emberr.data.local.room.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.emberr.data.local.room.entity.CalendarEventChangeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CalendarEventChangeDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(change: CalendarEventChangeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(changes: List<CalendarEventChangeEntity>)

    @Query("SELECT * FROM calendar_event_changes WHERE isDeleted = 0")
    fun getAllChangesFlow(): Flow<List<CalendarEventChangeEntity>>

    @Query("SELECT * FROM calendar_event_changes WHERE eventId = :eventId AND occurrenceDate = :occurrenceDate AND isDeleted = 0 LIMIT 1")
    suspend fun getChange(eventId: String, occurrenceDate: String): CalendarEventChangeEntity?

    @Query("SELECT * FROM calendar_event_changes WHERE eventId = :eventId AND occurrenceDate = :occurrenceDate LIMIT 1")
    suspend fun getChangeIncludingDeleted(eventId: String, occurrenceDate: String): CalendarEventChangeEntity?

    @Query("SELECT * FROM calendar_event_changes WHERE eventId = :eventId AND isDeleted = 0")
    suspend fun getChangesForEvent(eventId: String): List<CalendarEventChangeEntity>

    @Query("SELECT * FROM calendar_event_changes WHERE eventId = :eventId")
    suspend fun getChangesForEventIncludingDeleted(eventId: String): List<CalendarEventChangeEntity>

    @Query("SELECT * FROM calendar_event_changes")
    suspend fun getAllChangesIncludingDeleted(): List<CalendarEventChangeEntity>

    @Query("SELECT * FROM calendar_event_changes WHERE updatedAt > :timestamp")
    suspend fun getChangesModifiedSinceIncludingDeleted(timestamp: Long): List<CalendarEventChangeEntity>

    @Query("UPDATE calendar_event_changes SET isDeleted = 1, updatedAt = :updatedAt WHERE eventId = :eventId AND isDeleted = 0")
    suspend fun softDeleteChangesForEvent(eventId: String, updatedAt: Long)

    @Query("UPDATE calendar_event_changes SET isDeleted = 1, updatedAt = :updatedAt WHERE eventId = :eventId AND occurrenceDate >= :fromDateInclusive AND isDeleted = 0")
    suspend fun softDeleteChangesFrom(eventId: String, fromDateInclusive: String, updatedAt: Long)

    @Query("UPDATE calendar_event_changes SET isDeleted = 1, updatedAt = :updatedAt WHERE eventId = :eventId AND occurrenceDate <= :toDateInclusive AND isDeleted = 0")
    suspend fun softDeleteChangesUpTo(eventId: String, toDateInclusive: String, updatedAt: Long)

    @Query("SELECT DISTINCT overrideCategoryId FROM calendar_event_changes WHERE overrideCategoryId IN (:categoryIds) AND isDeleted = 0")
    suspend fun getOverrideCategoryIdsUsedBy(categoryIds: List<String>): List<String>

    @Query("UPDATE calendar_event_changes SET overrideCategoryId = :newCategoryId, updatedAt = :updatedAt WHERE overrideCategoryId = :oldCategoryId AND isDeleted = 0")
    suspend fun replaceOverrideCategoryId(oldCategoryId: String, newCategoryId: String, updatedAt: Long): Int
}
