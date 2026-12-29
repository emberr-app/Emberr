// What the app can ask of the store of to-dos copied out of notes for the calendar, Tasks screen and widgets.
package com.emberr.domain.repository

import com.emberr.data.local.room.entity.CalendarTaskEntity
import com.emberr.data.local.room.entity.TaskOccurrenceChangeEntity
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.PlaceCoordinates
import com.emberr.domain.model.RecurrenceEditScope
import com.emberr.domain.model.RecurrenceRule
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

interface CalendarTaskRepository {

    fun getCalendarTasksForMonth(yearMonth: String): Flow<List<CalendarTaskEntity>>
    fun getCalendarTasksForDate(dateString: String): Flow<List<CalendarTaskEntity>>
    fun getCalendarTasksInRange(startDateString: String, endDateString: String): Flow<List<CalendarTaskEntity>>
    fun getAllTasksFlow(): Flow<List<CalendarTaskEntity>>
    fun getCalendarTasksForSearch(today: LocalDate): Flow<List<CalendarTaskEntity>>
    fun getTasksWithCurrentRepeatDays(today: LocalDate): Flow<List<CalendarTaskEntity>>
    fun getTasksWithCurrentRepeatDaysInActiveSpaceAndAccount(today: LocalDate): Flow<List<CalendarTaskEntity>>
    fun getIncompleteTasksCount(): Flow<Int>

    suspend fun upsertOccurrenceCompletion(blockId: String, occurrenceDate: String, isChecked: Boolean)
    suspend fun moveFirstDayDoneStateOntoTaskBlocks()

    suspend fun toggleTaskCompletion(blockId: String, isChecked: Boolean)

    /** Checks or unchecks a to-do, or only one day when it repeats, and reloads its note if it is open; without a day, the first repeat day is used. */
    suspend fun setTaskOrRepeatDayDone(blockId: String, repeatDay: String?, isDone: Boolean)

    /** How many unchecked, non-repeating subtasks sit inside this to-do in its note. */
    suspend fun countOpenSubtasks(blockId: String): Int

    /** Checks a to-do and every open subtask inside it in its note, from outside the editor. */
    suspend fun checkTaskWithSubtasks(blockId: String)

    /** Marks a to-do in progress or not started in its note, from outside the editor; marking a done to-do in progress unchecks it. */
    suspend fun setTaskInProgress(blockId: String, isInProgress: Boolean)

    suspend fun updateTaskText(blockId: String, text: String)
    suspend fun getTask(blockId: String): CalendarTaskEntity?
    suspend fun saveTask(blockId: String, dateString: String, details: TaskDetails, recurrenceRule: RecurrenceRule?)

    suspend fun countPastTasksToMark(markAsDone: Boolean): Int
    suspend fun markPastTasks(markAsDone: Boolean): Int

    suspend fun applyScopedDelete(blockId: String, occurrenceDate: String, scope: RecurrenceEditScope)

    suspend fun applyScopedEdit(blockId: String, occurrenceDate: String, scope: RecurrenceEditScope, editedDetails: TaskDetails)

    suspend fun applyScopedMove(
        blockId: String,
        occurrenceDate: String,
        targetDate: String,
        scope: RecurrenceEditScope,
        timestamp: Long,
        allDay: AllDaySpan?
    )

    suspend fun countTasksInCategory(categoryId: String?): Int
    suspend fun getTimedTasksInCategory(categoryId: String?): List<CalendarTaskEntity>
    suspend fun clearTasksInCategory(categoryId: String?)
    suspend fun deleteTaskBlocks(blockIds: Set<String>)
    suspend fun getDatedTasksStartingWith(blockIdPrefix: String): List<CalendarTaskEntity>
    suspend fun getTasksToConvertToEventsWhileSyncLockHeld(blockIds: Collection<String>): List<TaskToConvertToEvent>
    suspend fun deleteConvertedTaskBlocksWhileSyncLockHeld(tasks: List<CalendarTaskEntity>)

    suspend fun applyRemoteTaskOccurrenceChange(occurrenceChange: TaskOccurrenceChangeEntity)

    /** Sets or cancels a to-do's alarm to match what is saved for it. */
    suspend fun refreshReminder(blockId: String)
}

/** What the editor saves for a to-do; null reminders mean one at its time, and an empty list means none. */
data class TaskDetails(
    val text: String,
    val timestamp: Long,
    val categoryId: String?,
    val durationMinutes: Int,
    val url: String?,
    val description: String?,
    val location: String?,
    val locationCoordinates: PlaceCoordinates?,
    val allDay: AllDaySpan?,
    val reminderMinutesBefore: List<Int>?,
    val personNoteIds: List<String>
)

data class TaskToConvertToEvent(
    val task: CalendarTaskEntity,
    val block: CheckboxBlock,
    val occurrenceChangesIncludingDeleted: List<TaskOccurrenceChangeEntity>
)
