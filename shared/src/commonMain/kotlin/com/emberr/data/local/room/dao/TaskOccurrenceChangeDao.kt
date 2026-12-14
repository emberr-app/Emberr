package com.emberr.data.local.room.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.emberr.data.local.room.entity.TaskOccurrenceChangeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskOccurrenceChangeDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(change: TaskOccurrenceChangeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(changes: List<TaskOccurrenceChangeEntity>)

    @Query("SELECT * FROM task_occurrence_changes WHERE isDeleted = 0")
    suspend fun getAllChanges(): List<TaskOccurrenceChangeEntity>

    @Query("SELECT * FROM task_occurrence_changes WHERE isDeleted = 0")
    fun getAllChangesFlow(): Flow<List<TaskOccurrenceChangeEntity>>

    @Query("SELECT * FROM task_occurrence_changes WHERE blockId = :blockId AND occurrenceDate = :occurrenceDate AND isDeleted = 0 LIMIT 1")
    suspend fun getChange(blockId: String, occurrenceDate: String): TaskOccurrenceChangeEntity?

    @Query("SELECT * FROM task_occurrence_changes WHERE blockId = :blockId AND occurrenceDate = :occurrenceDate LIMIT 1")
    suspend fun getChangeIncludingDeleted(blockId: String, occurrenceDate: String): TaskOccurrenceChangeEntity?

    @Query(
        "SELECT task_occurrence_changes.* FROM task_occurrence_changes " +
            "INNER JOIN calendar_tasks ON calendar_tasks.blockId = task_occurrence_changes.blockId " +
            "WHERE task_occurrence_changes.isDeleted = 0 AND calendar_tasks.recurrenceFrequency IS NOT NULL " +
            "AND task_occurrence_changes.occurrenceDate = calendar_tasks.targetDate"
    )
    suspend fun getChangesOnRepeatingTaskFirstDays(): List<TaskOccurrenceChangeEntity>

    @Query("SELECT * FROM task_occurrence_changes WHERE blockId = :blockId AND isDeleted = 0")
    suspend fun getChangesForBlock(blockId: String): List<TaskOccurrenceChangeEntity>

    @Query("SELECT * FROM task_occurrence_changes WHERE blockId IN (:blockIds)")
    suspend fun getChangesForBlocksIncludingDeleted(blockIds: List<String>): List<TaskOccurrenceChangeEntity>

    @Query("SELECT * FROM task_occurrence_changes WHERE updatedAt > :timestamp")
    suspend fun getChangesModifiedSinceIncludingDeleted(timestamp: Long): List<TaskOccurrenceChangeEntity>

    @Query("UPDATE task_occurrence_changes SET isDeleted = 1, updatedAt = :updatedAt WHERE blockId = :blockId AND isDeleted = 0")
    suspend fun softDeleteChangesForBlock(blockId: String, updatedAt: Long)

    @Query("UPDATE task_occurrence_changes SET isDeleted = 1, updatedAt = :updatedAt WHERE blockId = :blockId AND occurrenceDate >= :fromDateInclusive AND isDeleted = 0")
    suspend fun softDeleteChangesFrom(blockId: String, fromDateInclusive: String, updatedAt: Long)

    @Query("UPDATE task_occurrence_changes SET isDeleted = 1, updatedAt = :updatedAt WHERE blockId = :blockId AND occurrenceDate <= :toDateInclusive AND isDeleted = 0")
    suspend fun softDeleteChangesUpTo(blockId: String, toDateInclusive: String, updatedAt: Long)

    @Query("SELECT DISTINCT overrideCategoryId FROM task_occurrence_changes WHERE overrideCategoryId IN (:categoryIds) AND isDeleted = 0")
    suspend fun getOverrideCategoryIdsUsedBy(categoryIds: List<String>): List<String>

    @Query("UPDATE task_occurrence_changes SET overrideCategoryId = :newCategoryId, updatedAt = :updatedAt WHERE overrideCategoryId = :oldCategoryId AND isDeleted = 0")
    suspend fun replaceOverrideCategoryId(oldCategoryId: String, newCategoryId: String, updatedAt: Long): Int
}
