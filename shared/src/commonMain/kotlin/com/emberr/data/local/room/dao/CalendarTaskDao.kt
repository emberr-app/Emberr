package com.emberr.data.local.room.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.emberr.data.local.room.entity.CalendarTaskEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CalendarTaskDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTasks(tasks: List<CalendarTaskEntity>)

    @Query("SELECT * FROM calendar_tasks WHERE blockId = :blockId LIMIT 1")
    suspend fun getTaskById(blockId: String): CalendarTaskEntity?

    @Query("SELECT DISTINCT categoryId FROM calendar_tasks WHERE categoryId IN (:categoryIds)")
    suspend fun getCategoryIdsUsedByTasks(categoryIds: List<String>): List<String>

    // Used by the NoteEditorViewModel/DailyEditorViewModel to clear old tasks before saving new ones.
    @Query("SELECT * FROM calendar_tasks WHERE spaceId = :spaceId AND noteId = :noteId")
    suspend fun getTasksForNote(spaceId: String, noteId: String): List<CalendarTaskEntity>

    @Query("DELETE FROM calendar_tasks WHERE spaceId = :spaceId AND noteId = :noteId")
    suspend fun deleteTasksByNoteId(spaceId: String, noteId: String)

    @Transaction
    suspend fun replaceTasksForNote(spaceId: String, noteId: String, tasks: List<CalendarTaskEntity>) {
        deleteTasksByNoteId(spaceId, noteId)
        if (tasks.isNotEmpty()) upsertTasks(tasks)
    }

    @Query("SELECT * FROM calendar_tasks WHERE noteId NOT IN (SELECT noteId FROM notes_metadata WHERE trashedAt IS NOT NULL OR isTemplate = 1)")
    suspend fun getTasksOutsideTrashAndTemplatesAcrossSpaces(): List<CalendarTaskEntity>

    @Query("SELECT * FROM calendar_tasks")
    fun getAllTasksAcrossSpacesFlow(): Flow<List<CalendarTaskEntity>>

    @Query("SELECT * FROM calendar_tasks WHERE noteId NOT IN (SELECT noteId FROM notes_metadata WHERE trashedAt IS NOT NULL OR isTemplate = 1)")
    fun getTasksOutsideTrashAndTemplatesAcrossSpacesFlow(): Flow<List<CalendarTaskEntity>>

    /** To-dos in these spaces outside trash and templates, each note's in the order the note holds them, as replaceTasksForNote inserts them. */
    @Query("SELECT * FROM calendar_tasks WHERE spaceId IN (:spaceIds) AND noteId NOT IN (SELECT noteId FROM notes_metadata WHERE trashedAt IS NOT NULL OR isTemplate = 1) ORDER BY rowid")
    fun getTasksOutsideTrashAndTemplatesInSpacesFlow(spaceIds: List<String>): Flow<List<CalendarTaskEntity>>

    @Query("SELECT COUNT(*) FROM calendar_tasks WHERE isChecked = 0 AND spaceId IN (:spaceIds) AND noteId NOT IN (SELECT noteId FROM notes_metadata WHERE trashedAt IS NOT NULL OR isTemplate = 1)")
    fun getIncompleteTasksCount(spaceIds: List<String>): Flow<Int>

    @Query("SELECT * FROM calendar_tasks")
    suspend fun getAllTasksAcrossSpaces(): List<CalendarTaskEntity>

    @Query("SELECT * FROM calendar_tasks WHERE blockId GLOB :blockIdPrefix || '*' AND targetDate IS NOT NULL AND targetDate != '' AND noteId NOT IN (SELECT noteId FROM notes_metadata WHERE trashedAt IS NOT NULL OR isTemplate = 1)")
    suspend fun getDatedTasksStartingWithOutsideTrashAndTemplates(blockIdPrefix: String): List<CalendarTaskEntity>

    @Query("SELECT * FROM calendar_tasks WHERE blockId IN (:blockIds) AND noteId NOT IN (SELECT noteId FROM notes_metadata WHERE trashedAt IS NOT NULL OR isTemplate = 1)")
    suspend fun getTasksOutsideTrashAndTemplates(blockIds: List<String>): List<CalendarTaskEntity>
}
