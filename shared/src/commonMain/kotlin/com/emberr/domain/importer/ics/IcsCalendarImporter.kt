package com.emberr.domain.importer.ics

import com.emberr.data.local.room.entity.CalendarEventExceptionEntity
import com.emberr.data.local.room.entity.TaskSource
import com.emberr.domain.importer.ImportedCalendarCategories
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.NoteContent
import com.emberr.domain.model.markDeleted
import com.emberr.domain.reminders.ReminderRescheduler
import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.util.sync.SyncCoordinator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private const val IMPORTED_EVENT_ID_PREFIX = "ics-"
private const val FINGERPRINT_START = 0xcbf29ce484222325uL
private const val FINGERPRINT_MULTIPLIER = 0x100000001b3uL
private const val FINGERPRINT_HEX_LENGTH = 16

data class CalendarImportResult(
    val addedCount: Int,
    val updatedCount: Int,
    val keptDeletedCount: Int
)

fun calendarCategoryNameFor(calendarName: String?, fileName: String): String =
    calendarName ?: fileName.substringBeforeLast('.').ifBlank { fileName }

internal fun importedEventBlockId(uid: String): String =
    IMPORTED_EVENT_ID_PREFIX + fingerprintHexOf(uid) + fingerprintHexOf(uid.reversed())

private fun fingerprintHexOf(text: String): String {
    var fingerprint = FINGERPRINT_START
    text.encodeToByteArray().forEach { byte ->
        fingerprint = (fingerprint xor byte.toUByte().toULong()) * FINGERPRINT_MULTIPLIER
    }
    return fingerprint.toString(16).padStart(FINGERPRINT_HEX_LENGTH, '0')
}

class IcsCalendarImporter(
    private val repository: NoteRepository,
    private val reminderRescheduler: ReminderRescheduler
) {

    suspend fun importCalendar(
        icsText: String,
        fileName: String,
        unsupportedRepeatNote: String,
        bringsBackDeletedEvents: Boolean = false
    ): CalendarImportResult {
        val calendar = withContext(Dispatchers.Default) { IcsReader.read(icsText) }
        val fallbackCategoryName = calendarCategoryNameFor(calendar.name, fileName)
        val events = withContext(Dispatchers.Default) { IcsEventMapper.map(calendar, fallbackCategoryName, unsupportedRepeatNote) }
        if (events.isEmpty()) return CalendarImportResult(addedCount = 0, updatedCount = 0, keptDeletedCount = 0)
        return saveEvents(events, bringsBackDeletedEvents)
    }

    private suspend fun saveEvents(events: List<ImportedCalendarEvent>, bringsBackDeletedEvents: Boolean): CalendarImportResult {
        val categoryIdsByKey = ImportedCalendarCategories(repository).categoryIdsFor(events.map { it.categoryName })
        val blockIdsByUid = events.associate { event -> event.uid to importedEventBlockId(event.uid) }
        val savedBlockIds = repository.blockIdsSavedBefore(blockIdsByUid.values)
        val now = System.currentTimeMillis()
        var addedCount = 0
        var updatedCount = 0
        var keptDeletedCount = 0
        val savedEventsByBlockId = mutableMapOf<String, ImportedCalendarEvent>()

        SyncCoordinator.mutex.withLock {
            val liveDailyTasksByBlockId = repository.getAllTasksFlow().first()
                .filter { it.sourceType == TaskSource.DAILY }
                .associateBy { it.blockId }
            val dailyNotes = DailyNotesBeingEdited(repository)

            events.forEach { event ->
                val blockId = blockIdsByUid.getValue(event.uid)
                val liveTask = liveDailyTasksByBlockId[blockId]
                if (liveTask == null && blockId in savedBlockIds && !bringsBackDeletedEvents) {
                    keptDeletedCount++
                    return@forEach
                }

                val existingBlock = liveTask?.let { task -> dailyNotes.blocksOn(task.noteId).firstOrNull { it.id == blockId } as? CheckboxBlock }
                val importedBlock = (existingBlock ?: CheckboxBlock(id = blockId)).withImportedEvent(
                    event = event,
                    categoryId = categoryIdsByKey[ImportedCalendarCategories.keyOf(event.categoryName)],
                    now = now
                )
                dailyNotes.putBlockOnDay(importedBlock, previousDate = liveTask?.noteId, targetDate = event.startDate.toString())

                if (liveTask == null) addedCount++ else updatedCount++
                savedEventsByBlockId[blockId] = event
            }

            dailyNotes.saveAll()
        }

        saveOccurrenceChanges(savedEventsByBlockId, now)
        reminderRescheduler.rescheduleUpcomingReminders()
        return CalendarImportResult(addedCount, updatedCount, keptDeletedCount)
    }

    private fun CheckboxBlock.withImportedEvent(event: ImportedCalendarEvent, categoryId: String?, now: Long): CheckboxBlock =
        copy(
            text = event.text,
            reminderTimestamp = event.reminderTimestamp,
            categoryId = categoryId,
            durationMinutes = event.durationMinutes,
            url = event.url,
            description = event.description,
            location = event.location,
            locationCoordinates = event.locationCoordinates,
            recurrenceRule = event.recurrenceRule,
            allDay = event.allDay,
            updatedAt = now
        )

    private suspend fun DailyNotesBeingEdited.putBlockOnDay(block: CheckboxBlock, previousDate: String?, targetDate: String) {
        if (previousDate != null && previousDate != targetDate) {
            val previousDayBlocks = blocksOn(previousDate)
            previousDayBlocks.indices.forEach { index ->
                if (previousDayBlocks[index].id == block.id) previousDayBlocks[index] = previousDayBlocks[index].markDeleted()
            }
        }
        val targetDayBlocks = blocksOn(targetDate)
        val indexOnTargetDay = targetDayBlocks.indexOfFirst { it.id == block.id && !it.isDeleted }
        if (indexOnTargetDay >= 0) targetDayBlocks[indexOnTargetDay] = block else targetDayBlocks.add(0, block)
    }

    private suspend fun saveOccurrenceChanges(savedEventsByBlockId: Map<String, ImportedCalendarEvent>, now: Long) {
        val repeatingEvents = savedEventsByBlockId.filterValues { event -> event.recurrenceRule != null }
        if (repeatingEvents.isEmpty()) return

        val existingExceptions = repository.getEventExceptions(repeatingEvents.keys)
        val existingByBlockAndDate = existingExceptions.associateBy { it.blockId to it.occurrenceDate }
        fun startingPoint(blockId: String, occurrenceDate: String): CalendarEventExceptionEntity =
            existingByBlockAndDate[blockId to occurrenceDate]
                ?: CalendarEventExceptionEntity(blockId = blockId, occurrenceDate = occurrenceDate, updatedAt = now)

        val exceptions = repeatingEvents.flatMap { (blockId, event) ->
            val cancelledDays = event.cancelledOccurrenceDates.map { date ->
                startingPoint(blockId, date.toString()).copy(isCancelled = true, updatedAt = now)
            }
            val changedDays = event.changedOccurrences.map { change ->
                startingPoint(blockId, change.occurrenceDate.toString()).copy(
                    isCancelled = false,
                    overrideTimestamp = change.reminderTimestamp,
                    overrideDurationMinutes = change.durationMinutes,
                    overrideText = change.text.takeIf { it.isNotEmpty() },
                    overrideUrl = change.url,
                    overrideDescription = change.description,
                    overrideLocation = change.location,
                    overrideLocationLatitude = change.locationCoordinates?.latitude,
                    overrideLocationLongitude = change.locationCoordinates?.longitude,
                    overrideIsAllDay = change.allDay != null,
                    overrideAllDayLengthInDays = change.allDay?.lengthInDays,
                    overrideIsAllDayReminderOn = change.allDay?.isReminderOn,
                    updatedAt = now
                )
            }
            val daysInFile = (cancelledDays + changedDays).map { it.occurrenceDate }.toSet()
            val daysNoLongerInFile = existingExceptions
                .filter { it.blockId == blockId && it.occurrenceDate !in daysInFile && it.hasOccurrenceChanges() }
                .map { it.withoutOccurrenceChanges(now) }
            cancelledDays + changedDays + daysNoLongerInFile
        }
        repository.saveEventExceptions(exceptions)
    }

    private fun CalendarEventExceptionEntity.hasOccurrenceChanges(): Boolean =
        isCancelled || overrideTimestamp != null || overrideDurationMinutes != null || overrideText != null ||
            overrideCategoryId != null || overrideUrl != null || overrideDescription != null || overrideLocation != null ||
            overrideIsAllDay != null

    private fun CalendarEventExceptionEntity.withoutOccurrenceChanges(now: Long): CalendarEventExceptionEntity =
        copy(
            isCancelled = false,
            overrideTimestamp = null,
            overrideDurationMinutes = null,
            overrideText = null,
            overrideCategoryId = null,
            overrideUrl = null,
            overrideDescription = null,
            overrideLocation = null,
            overrideLocationLatitude = null,
            overrideLocationLongitude = null,
            overrideIsAllDay = null,
            overrideAllDayLengthInDays = null,
            overrideIsAllDayReminderOn = null,
            updatedAt = now
        )
}

private class DailyNotesBeingEdited(private val repository: NoteRepository) {
    private val blocksByDate = mutableMapOf<String, MutableList<NoteBlock>>()

    suspend fun blocksOn(dateString: String): MutableList<NoteBlock> =
        blocksByDate.getOrPut(dateString) { repository.getDailyNote(dateString)?.blocks.orEmpty().toMutableList() }

    suspend fun saveAll() {
        blocksByDate.forEach { (dateString, blocks) -> repository.saveDailyNote(dateString, NoteContent(blocks = blocks)) }
    }
}
