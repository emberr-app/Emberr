// Checks that turning to-dos into calendar events keeps their details.
package com.emberr.domain.calendar

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.room.AppDatabase
import com.emberr.data.local.room.entity.CalendarEventChangeEntity
import com.emberr.data.local.room.entity.CalendarEventEntity
import com.emberr.data.local.room.entity.DEFAULT_SPACE_ID
import com.emberr.data.local.room.entity.TaskOccurrenceChangeEntity
import com.emberr.data.local.room.entity.toRecurrenceRule
import com.emberr.database.EmberrDatabase
import com.emberr.domain.ai.LocalAiEngine
import com.emberr.domain.ai.NoteIndexer
import com.emberr.domain.ai.external.AiSettingsRepository
import com.emberr.domain.importer.ics.IMPORTED_EVENT_ID_PREFIX
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.NoteContent
import com.emberr.domain.model.PlaceCoordinates
import com.emberr.domain.model.RecurrenceFrequency
import com.emberr.domain.model.RecurrenceRule
import com.emberr.domain.reminders.EventReminderScheduler
import com.emberr.domain.reminders.RemindersThatAreIgnored
import com.emberr.domain.repository.CalendarEventRepositoryImpl
import com.emberr.domain.repository.CalendarTaskRepositoryImpl
import com.emberr.domain.repository.NoteRepositoryImpl
import com.emberr.domain.repository.calendarEventRepositoryWithoutReminders
import com.emberr.domain.repository.taskReminderSchedulerWithoutReminders
import com.emberr.domain.space.ActiveSpaceStore
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DayOfWeek
import java.lang.reflect.Proxy
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TaskToEventConverterTest {

    private val dailyDate = "2026-11-02"
    private val importedBlockId = "${IMPORTED_EVENT_ID_PREFIX}0123456789abcdef0123456789abcdef"
    private val repeatRule = RecurrenceRule(
        frequency = RecurrenceFrequency.WEEKLY,
        interval = 2,
        daysOfWeek = setOf(DayOfWeek.MONDAY),
        untilDateString = "2027-03-01"
    )
    private val importedCheckbox = CheckboxBlock(
        id = importedBlockId,
        text = "Team offsite",
        reminderTimestamp = 1_793_610_000_000L,
        categoryId = "work",
        durationMinutes = 45,
        url = "https://example.com/offsite",
        description = "Bring the slides",
        location = "Harbour Hall",
        locationCoordinates = PlaceCoordinates(latitude = 52.37, longitude = 4.89),
        recurrenceRule = repeatRule,
        allDay = AllDaySpan(lengthInDays = 2, isReminderOn = false),
        personNoteIds = listOf("person-ada", "person-linus"),
        updatedAt = 1_000L
    )
    private val taskChanges = listOf(
        TaskOccurrenceChangeEntity(blockId = importedBlockId, occurrenceDate = "2026-11-16", isCancelled = true, updatedAt = 2_000L),
        TaskOccurrenceChangeEntity(
            blockId = importedBlockId,
            occurrenceDate = "2026-11-30",
            isChecked = true,
            completedAt = 3_500L,
            overrideTimestamp = 1_795_000_000_000L,
            overrideText = "Offsite, moved",
            overrideLocation = "Old Mill",
            overridePersonNoteIds = "person-ada",
            updatedAt = 3_000L
        ),
        TaskOccurrenceChangeEntity(blockId = importedBlockId, occurrenceDate = "2026-12-14", isChecked = true, completedAt = 4_500L, updatedAt = 4_000L)
    )

    private val devices = mutableListOf<Device>()

    @AfterTest
    fun closeDatabases() {
        devices.forEach { device -> device.close() }
    }

    @Test
    fun convertingAnImportedCheckboxKeepsEveryFieldAndMovesItsDayChanges() = runTest {
        val device = deviceWithTheImportedCheckbox()

        device.converter.convertImportedTasks()

        val event = device.database.calendarEventDao().getAllEventsIncludingDeleted().single()
        assertEquals(
            CalendarEventEntity(
                eventId = importedBlockId,
                title = "Team offsite",
                startDate = dailyDate,
                startTimestamp = 1_793_610_000_000L,
                durationMinutes = 45,
                isAllDay = true,
                allDayLengthInDays = 2,
                isAllDayReminderOn = false,
                categoryId = "work",
                location = "Harbour Hall",
                locationLatitude = 52.37,
                locationLongitude = 4.89,
                url = "https://example.com/offsite",
                description = "Bring the slides",
                personNoteIds = "person-ada,person-linus",
                createdAt = 1_000L,
                updatedAt = 1_000L
            ),
            event.copy(
                recurrenceFrequency = null,
                recurrenceInterval = 1,
                recurrenceDaysOfWeek = null,
                recurrenceUntil = null,
                recurrenceMonthlyKind = null
            )
        )
        assertEquals(repeatRule, event.toRecurrenceRule())
        assertEquals(
            listOf(
                CalendarEventChangeEntity(eventId = importedBlockId, occurrenceDate = "2026-11-16", isCancelled = true, updatedAt = 2_000L),
                CalendarEventChangeEntity(
                    eventId = importedBlockId,
                    occurrenceDate = "2026-11-30",
                    overrideTimestamp = 1_795_000_000_000L,
                    overrideTitle = "Offsite, moved",
                    overrideLocation = "Old Mill",
                    overridePersonNoteIds = "person-ada",
                    updatedAt = 3_000L
                ),
                CalendarEventChangeEntity(eventId = importedBlockId, occurrenceDate = "2026-12-14", updatedAt = 4_000L, isDeleted = true)
            ),
            device.database.calendarEventChangeDao().getAllChangesIncludingDeleted().sortedBy { change -> change.occurrenceDate }
        )
        assertTrue(device.database.taskOccurrenceChangeDao().getChangesForBlocksIncludingDeleted(listOf(importedBlockId)).none { it.isDeleted })
        assertTrue(device.repository.getDailyNote(dailyDate)?.blocks.orEmpty().single { it.id == importedBlockId }.isDeleted)
        assertTrue(device.database.calendarTaskDao().getAllTasksAcrossSpaces().none { task -> task.blockId == importedBlockId })
    }

    @Test
    fun convertingAgainChangesNothingAndTwoDevicesEndUpWithTheSameEvent() = runTest {
        val firstDevice = deviceWithTheImportedCheckbox()
        val secondDevice = deviceWithTheImportedCheckbox()

        firstDevice.converter.convertImportedTasks()
        val rowsAfterFirstRun = firstDevice.eventRows()
        firstDevice.converter.convertImportedTasks()
        secondDevice.converter.convertImportedTasks()

        assertEquals(rowsAfterFirstRun, firstDevice.eventRows())
        assertEquals(rowsAfterFirstRun, secondDevice.eventRows())
    }

    @Test
    fun lanSendsAConvertedEventWithItsOldTimesBecauseItsBlockWasJustDeleted() = runTest {
        val device = deviceWithTheImportedCheckbox()
        val lastLanSync = importedCheckbox.updatedAt

        device.converter.convertImportedTasks()

        assertTrue(device.calendarEventRepository.getEventsModifiedSinceIncludingDeleted(lastLanSync).isEmpty())
        val payloadToSend = device.calendarEventRepository.getEventSyncPayloadsConvertedFromTasksDeletedSince(lastLanSync).single()
        assertEquals(device.eventRows().first, listOf(payloadToSend.event))
        assertEquals(device.eventRows().second, payloadToSend.changes)
    }

    /** A device whose daily note holds the imported checkbox and its day changes. */
    private suspend fun deviceWithTheImportedCheckbox(): Device {
        val device = Device().also { devices += it }
        device.repository.saveDailyNote(dailyDate, NoteContent(blocks = listOf(importedCheckbox)))
        device.database.taskOccurrenceChangeDao().upsertAll(taskChanges)
        return device
    }

    /** One device with its own database and repositories. */
    private class Device {
        val database = Room.inMemoryDatabaseBuilder<AppDatabase>()
            .setDriver(BundledSQLiteDriver())
            .build()
        private val aiIndexDriver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { EmberrDatabase.Schema.create(it) }
        private val settings: SettingsManager = stubOf { methodName ->
            when (methodName) {
                "getActiveSpaceId" -> DEFAULT_SPACE_ID
                "getActiveSpaceIdFlow" -> flowOf(DEFAULT_SPACE_ID)
                "isAiFeaturesDisabled" -> true
                else -> error("These tests do not expect SettingsManager.$methodName to be called")
            }
        }
        private val aiSettingsThatAreNeverRead: AiSettingsRepository = stubOf { methodName ->
            error("These tests do not expect AiSettingsRepository.$methodName to be called")
        }
        val repository = NoteRepositoryImpl(
            activeSpaceStore = ActiveSpaceStore(settings),
            noteDao = database.noteDao(),
            folderDao = database.folderDao(),
            blockDao = database.blockDao(),
            noteIndexer = NoteIndexer(lazyOf(EmberrDatabase(aiIndexDriver)), LocalAiEngine(aiSettingsThatAreNeverRead), settings),
            calendarTaskDao = database.calendarTaskDao(),
            taskOccurrenceChangeDao = database.taskOccurrenceChangeDao(),
            calendarEventRepository = calendarEventRepositoryWithoutReminders(database),
            imageBlockDao = database.imageBlockDao(),
            documentBlockDao = database.documentBlockDao(),
            bookmarkBlockDao = database.bookmarkBlockDao(),
            categoryDao = database.categoryDao(),
            selfHostDeletedNoteDao = database.selfHostDeletedNoteDao(),
            mediaReferenceDao = database.mediaReferenceDao(),
            canvasDao = database.canvasDao(),
            movieBlockDao = database.movieBlockDao()
        )

        val calendarTaskRepository = CalendarTaskRepositoryImpl(
            noteRepository = repository,
            activeSpaceStore = ActiveSpaceStore(settings),
            calendarTaskDao = database.calendarTaskDao(),
            taskOccurrenceChangeDao = database.taskOccurrenceChangeDao(),
            categoryDao = database.categoryDao(),
            taskReminderScheduler = taskReminderSchedulerWithoutReminders(database)
        )

        val calendarEventRepository = CalendarEventRepositoryImpl(
            calendarEventDao = database.calendarEventDao(),
            calendarEventChangeDao = database.calendarEventChangeDao(),
            categoryDao = database.categoryDao(),
            eventReminderScheduler = EventReminderScheduler(
                clockFormatProvider = { true },
                calendarEventDao = database.calendarEventDao(),
                calendarEventChangeDao = database.calendarEventChangeDao(),
                reminderScheduler = RemindersThatAreIgnored
            )
        )

        val converter = TaskToEventConverter(calendarTaskRepository, calendarEventRepository, RemindersThatAreIgnored)

        /** Every saved event and day change, deleted ones included. */
        suspend fun eventRows(): Pair<List<CalendarEventEntity>, List<CalendarEventChangeEntity>> =
            database.calendarEventDao().getAllEventsIncludingDeleted() to
                database.calendarEventChangeDao().getAllChangesIncludingDeleted().sortedBy { change -> change.occurrenceDate }

        /** Closes both databases. */
        fun close() {
            database.close()
            aiIndexDriver.close()
        }

        /** A stand-in for an interface that answers every call with the given function. */
        private inline fun <reified T : Any> stubOf(crossinline answer: (methodName: String) -> Any?): T =
            Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { stub, method, arguments ->
                when (method.name) {
                    "toString" -> "stub of ${T::class.simpleName}"
                    "hashCode" -> System.identityHashCode(stub)
                    "equals" -> stub === arguments?.firstOrNull()
                    else -> answer(method.name)
                }
            } as T
    }
}
