// Turns dated to-dos into calendar events and deletes the to-dos they came from.
package com.emberr.domain.calendar

import com.emberr.data.local.room.entity.CalendarEventChangeEntity
import com.emberr.data.local.room.entity.CalendarEventEntity
import com.emberr.data.local.room.entity.CalendarTaskEntity
import com.emberr.data.local.room.entity.TaskOccurrenceChangeEntity
import com.emberr.data.local.room.entity.toPersonNoteIdsColumn
import com.emberr.data.local.room.entity.withRecurrenceRule
import com.emberr.domain.importer.ics.IMPORTED_EVENT_ID_PREFIX
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.toReminderMinutesColumn
import com.emberr.domain.reminders.ReminderScheduler
import com.emberr.domain.repository.CalendarEventRepository
import com.emberr.domain.repository.CalendarTaskRepository
import com.emberr.domain.repository.TaskToConvertToEvent
import com.emberr.domain.util.sync.SyncCoordinator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

class TaskToEventConverter(
    private val calendarTaskRepository: CalendarTaskRepository,
    private val calendarEventRepository: CalendarEventRepository,
    private val reminderScheduler: ReminderScheduler
) {

    suspend fun convertImportedTasks() {
        try {
            val importedTasks = calendarTaskRepository.getDatedTasksStartingWith(IMPORTED_EVENT_ID_PREFIX)
            if (importedTasks.isEmpty()) return
            convertInBatchesUnderSyncLock(importedTasks, conversionTime = null)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun convertTask(blockId: String): Boolean =
        convertBatchUnderSyncLock(listOf(blockId), conversionTime = currentTimeMillis()).isNotEmpty()

    suspend fun convertTasksInCategory(categoryId: String) {
        convertInBatchesUnderSyncLock(calendarTaskRepository.getTimedTasksInCategory(categoryId), conversionTime = currentTimeMillis())
    }

    private suspend fun convertInBatchesUnderSyncLock(tasks: List<CalendarTaskEntity>, conversionTime: Long?) {
        tasks.groupBy { task -> task.noteId }.values
            .chunked(NOTES_PER_CONVERSION_BATCH)
            .forEach { tasksInSomeNotes ->
                convertBatchUnderSyncLock(tasksInSomeNotes.flatten().map { task -> task.blockId }, conversionTime)
            }
    }

    private suspend fun convertBatchUnderSyncLock(blockIds: List<String>, conversionTime: Long?): List<CalendarTaskEntity> {
        val convertedTasks = withContext(Dispatchers.IO) {
            SyncCoordinator.mutex.withLock { convertWhileSyncLockHeld(blockIds, conversionTime) }
        }
        val now = currentTimeMillis()
        withContext(NonCancellable) {
            convertedTasks
                .filter { task -> task.mayHaveAReminderScheduled(now) }
                .forEach { task -> reminderScheduler.cancel(task.blockId) }
        }
        return convertedTasks
    }

    private suspend fun convertWhileSyncLockHeld(blockIds: List<String>, conversionTime: Long?): List<CalendarTaskEntity> {
        val conversions = calendarTaskRepository.getTasksToConvertToEventsWhileSyncLockHeld(blockIds)
            .mapNotNull { taskToConvert -> taskToConvert.conversionOrNull(conversionTime) }
        if (conversions.isEmpty()) return emptyList()
        calendarEventRepository.saveConvertedEventsWhileSyncLockHeld(
            convertedEvents = conversions.map { conversion -> conversion.event },
            convertedChanges = conversions.flatMap { conversion -> conversion.changes }
        )
        calendarTaskRepository.deleteConvertedTaskBlocksWhileSyncLockHeld(conversions.map { conversion -> conversion.task })
        return conversions.map { conversion -> conversion.task }
    }

    private fun currentTimeMillis(): Long = Clock.System.now().toEpochMilliseconds()
}

private const val NOTES_PER_CONVERSION_BATCH = 25

private fun CalendarTaskEntity.mayHaveAReminderScheduled(now: Long): Boolean {
    val firstReminderTime = reminderTimestamp ?: return false
    if (recurrenceFrequency != null) return true
    val daysWithAReminder = if (isAllDay) allDayLengthInDays else 1
    return firstReminderTime + daysWithAReminder.days.inWholeMilliseconds >= now
}

private class TaskConversion(
    val task: CalendarTaskEntity,
    val event: CalendarEventEntity,
    val changes: List<CalendarEventChangeEntity>
)

private fun TaskToConvertToEvent.conversionOrNull(conversionTime: Long?): TaskConversion? {
    val event = eventConvertedFrom(task, block, updatedAt = conversionTime ?: block.updatedAt) ?: return null
    val changes = occurrenceChangesIncludingDeleted.map { change ->
        eventChangeConvertedFrom(change, updatedAt = conversionTime ?: change.updatedAt)
    }
    return TaskConversion(task, event, changes)
}

/** The event that replaces a to-do, or null when the to-do has no date. */
private fun eventConvertedFrom(task: CalendarTaskEntity, block: CheckboxBlock, updatedAt: Long): CalendarEventEntity? {
    val startDate = task.targetDate?.let { dateText -> runCatching { LocalDate.parse(dateText) }.getOrNull() } ?: return null
    val allDay = block.eventAllDaySpan()
    return CalendarEventEntity(
        eventId = block.id,
        title = block.text,
        startDate = startDate.toString(),
        startTimestamp = block.reminderTimestamp ?: startDate.atStartOfDayIn(TimeZone.currentSystemDefault()).toEpochMilliseconds(),
        durationMinutes = block.durationMinutes,
        isAllDay = allDay != null,
        allDayLengthInDays = allDay?.lengthInDays ?: 1,
        isAllDayReminderOn = allDay?.isReminderOn ?: true,
        categoryId = block.categoryId,
        location = block.location,
        locationLatitude = block.locationCoordinates?.latitude,
        locationLongitude = block.locationCoordinates?.longitude,
        url = block.url,
        description = block.description,
        personNoteIds = block.personNoteIds.toPersonNoteIdsColumn(),
        reminderMinutesBefore = block.reminderMinutesBefore.toReminderMinutesColumn(),
        createdAt = updatedAt,
        updatedAt = updatedAt
    ).withRecurrenceRule(block.recurrenceRule)
}

private fun CheckboxBlock.eventAllDaySpan(): AllDaySpan? = when {
    allDay != null -> allDay
    reminderTimestamp == null -> AllDaySpan(isReminderOn = false)
    else -> null
}

/** One changed day of a repeating to-do as a changed day of the event that replaces it. */
private fun eventChangeConvertedFrom(change: TaskOccurrenceChangeEntity, updatedAt: Long): CalendarEventChangeEntity {
    val eventChange = CalendarEventChangeEntity(
        eventId = change.blockId,
        occurrenceDate = change.occurrenceDate,
        isCancelled = change.isCancelled,
        overrideTimestamp = change.overrideTimestamp,
        overrideDurationMinutes = change.overrideDurationMinutes,
        overrideTitle = change.overrideText,
        overrideCategoryId = change.overrideCategoryId,
        overrideUrl = change.overrideUrl,
        overrideDescription = change.overrideDescription,
        overrideLocation = change.overrideLocation,
        overrideLocationLatitude = change.overrideLocationLatitude,
        overrideLocationLongitude = change.overrideLocationLongitude,
        overrideIsAllDay = change.overrideIsAllDay,
        overrideAllDayLengthInDays = change.overrideAllDayLengthInDays,
        overrideIsAllDayReminderOn = change.overrideIsAllDayReminderOn,
        overridePersonNoteIds = change.overridePersonNoteIds,
        overrideReminderMinutesBefore = change.overrideReminderMinutesBefore,
        updatedAt = updatedAt
    )
    return eventChange.copy(isDeleted = change.isDeleted || !eventChange.changesTheOccurrence())
}

/** True when the change makes its day differ from the other days. */
private fun CalendarEventChangeEntity.changesTheOccurrence(): Boolean =
    isCancelled || overrideTimestamp != null || overrideDurationMinutes != null || overrideTitle != null ||
        overrideCategoryId != null || overrideUrl != null || overrideDescription != null || overrideLocation != null ||
        overrideIsAllDay != null || overrideAllDayLengthInDays != null || overrideIsAllDayReminderOn != null ||
        overridePersonNoteIds != null || overrideReminderMinutesBefore != null
