// Imports calendar files and keeps what was imported before up to date.
package com.emberr.domain.importer.ics

import com.emberr.data.local.room.entity.CalendarEventChangeEntity
import com.emberr.data.local.room.entity.CalendarEventEntity
import com.emberr.data.local.room.entity.withRecurrenceRule
import com.emberr.domain.calendar.TaskToEventConverter
import com.emberr.domain.importer.ImportedCalendarCategories
import com.emberr.domain.repository.CalendarEventRepository
import com.emberr.domain.repository.NoteRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlin.concurrent.Volatile

internal const val IMPORTED_EVENT_ID_PREFIX = "ics-"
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

internal fun importedEventId(uid: String): String =
    IMPORTED_EVENT_ID_PREFIX + fingerprintHexOf(uid) + fingerprintHexOf(uid.reversed())

private fun fingerprintHexOf(text: String): String {
    var fingerprint = FINGERPRINT_START
    text.encodeToByteArray().forEach { byte ->
        fingerprint = (fingerprint xor byte.toUByte().toULong()) * FINGERPRINT_MULTIPLIER
    }
    return fingerprint.toString(16).padStart(FINGERPRINT_HEX_LENGTH, '0')
}

/** Saves the events of calendar files into Emberr's calendar. */
class IcsCalendarImporter(
    private val repository: NoteRepository,
    private val calendarEventRepository: CalendarEventRepository,
    private val taskToEventConverter: TaskToEventConverter
) {

    @Volatile
    var isImporting = false
        private set

    /** Imports the files one after the other and adds up what happened. */
    suspend fun importCalendars(
        calendarFiles: List<PickedCalendarFile>,
        unsupportedRepeatNote: String,
        bringsBackDeletedEvents: Boolean
    ): CalendarImportResult {
        isImporting = true
        try {
            val results = calendarFiles.map { file ->
                importCalendar(file.text, file.name, unsupportedRepeatNote, bringsBackDeletedEvents)
            }
            return CalendarImportResult(
                addedCount = results.sumOf { it.addedCount },
                updatedCount = results.sumOf { it.updatedCount },
                keptDeletedCount = results.sumOf { it.keptDeletedCount }
            )
        } finally {
            isImporting = false
        }
    }

    /** Imports one file; events that were deleted here stay deleted unless they are asked back. */
    suspend fun importCalendar(
        icsText: String,
        fileName: String,
        unsupportedRepeatNote: String,
        bringsBackDeletedEvents: Boolean = false
    ): CalendarImportResult {
        val calendar = withContext(Dispatchers.Default) { IcsReader.read(icsText) }
        val fallbackCategoryName = calendarCategoryNameFor(calendar.name, fileName)
        val importedEvents = withContext(Dispatchers.Default) { IcsEventMapper.map(calendar, fallbackCategoryName, unsupportedRepeatNote) }
        if (importedEvents.isEmpty()) return CalendarImportResult(addedCount = 0, updatedCount = 0, keptDeletedCount = 0)
        taskToEventConverter.convertImportedTasks()
        return saveEvents(importedEvents, bringsBackDeletedEvents)
    }

    private suspend fun saveEvents(importedEvents: List<ImportedCalendarEvent>, bringsBackDeletedEvents: Boolean): CalendarImportResult {
        val categoryIdsByKey = ImportedCalendarCategories(repository).categoryIdsFor(importedEvents.map { it.categoryName })
        val eventIdsByUid = importedEvents.associate { importedEvent -> importedEvent.uid to importedEventId(importedEvent.uid) }
        val oldTaskBlockIds = repository.blockIdsSavedBefore(eventIdsByUid.values)
        val liveTaskBlockIds = repository.liveBlockIdsAmong(oldTaskBlockIds)
        val deletedEventIds = calendarEventRepository.getDeletedEventIds()
        val liveEventsById = calendarEventRepository.observeEvents().first().associateBy { event -> event.eventId }
        val liveChangesByEventAndDate = calendarEventRepository.observeEventChanges().first()
            .associateBy { change -> change.eventId to change.occurrenceDate }
        var addedCount = 0
        var updatedCount = 0
        var keptDeletedCount = 0
        val eventsToSave = mutableListOf<CalendarEventEntity>()
        val changesToSave = mutableListOf<CalendarEventChangeEntity>()

        importedEvents.forEach { importedEvent ->
            val eventId = eventIdsByUid.getValue(importedEvent.uid)
            if (eventId in liveTaskBlockIds) return@forEach
            val liveEvent = liveEventsById[eventId]
            val wasDeletedHere = eventId in deletedEventIds || eventId in oldTaskBlockIds
            if (liveEvent == null && wasDeletedHere && !bringsBackDeletedEvents) {
                keptDeletedCount++
                return@forEach
            }

            eventsToSave += (liveEvent ?: newEvent(eventId)).withImportedEvent(
                importedEvent = importedEvent,
                categoryId = categoryIdsByKey[ImportedCalendarCategories.keyOf(importedEvent.categoryName)]
            )
            if (importedEvent.recurrenceRule != null) {
                changesToSave += occurrenceChangesOf(eventId, importedEvent, liveChangesByEventAndDate)
            }
            if (liveEvent == null) addedCount++ else updatedCount++
        }

        calendarEventRepository.saveImportedEvents(eventsToSave, changesToSave)
        return CalendarImportResult(addedCount, updatedCount, keptDeletedCount)
    }

    private fun newEvent(eventId: String): CalendarEventEntity =
        CalendarEventEntity(eventId = eventId, title = "", startDate = "", startTimestamp = 0L, createdAt = 0L, updatedAt = 0L)

    private fun CalendarEventEntity.withImportedEvent(importedEvent: ImportedCalendarEvent, categoryId: String?): CalendarEventEntity =
        copy(
            title = importedEvent.title,
            startDate = importedEvent.startDate.toString(),
            startTimestamp = importedEvent.startTimestamp,
            durationMinutes = importedEvent.durationMinutes,
            isAllDay = importedEvent.allDay != null,
            allDayLengthInDays = importedEvent.allDay?.lengthInDays ?: 1,
            isAllDayReminderOn = importedEvent.allDay?.isReminderOn ?: true,
            categoryId = categoryId,
            url = importedEvent.url,
            description = importedEvent.description,
            location = importedEvent.location,
            locationLatitude = importedEvent.locationCoordinates?.latitude,
            locationLongitude = importedEvent.locationCoordinates?.longitude
        ).withRecurrenceRule(importedEvent.recurrenceRule)

    private fun occurrenceChangesOf(
        eventId: String,
        importedEvent: ImportedCalendarEvent,
        liveChangesByEventAndDate: Map<Pair<String, String>, CalendarEventChangeEntity>
    ): List<CalendarEventChangeEntity> {
        fun startingPoint(occurrenceDate: String): CalendarEventChangeEntity =
            liveChangesByEventAndDate[eventId to occurrenceDate]
                ?: CalendarEventChangeEntity(eventId = eventId, occurrenceDate = occurrenceDate, updatedAt = 0L)

        val cancelledDays = importedEvent.cancelledOccurrenceDates.map { date ->
            startingPoint(date.toString()).copy(isCancelled = true)
        }
        val changedDays = importedEvent.changedOccurrences.map { change ->
            startingPoint(change.occurrenceDate.toString()).copy(
                isCancelled = false,
                overrideTimestamp = change.startTimestamp,
                overrideDurationMinutes = change.durationMinutes,
                overrideTitle = change.title.takeIf { it.isNotEmpty() },
                overrideUrl = change.url,
                overrideDescription = change.description,
                overrideLocation = change.location,
                overrideLocationLatitude = change.locationCoordinates?.latitude,
                overrideLocationLongitude = change.locationCoordinates?.longitude,
                overrideIsAllDay = change.allDay != null,
                overrideAllDayLengthInDays = change.allDay?.lengthInDays,
                overrideIsAllDayReminderOn = change.allDay?.isReminderOn
            )
        }
        return cancelledDays + changedDays
    }
}
