// Checks how events from a calendar file are imported.
package com.emberr.domain.importer.ics

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.room.AppDatabase
import com.emberr.data.local.room.entity.DEFAULT_SPACE_ID
import com.emberr.database.EmberrDatabase
import com.emberr.domain.ai.LocalAiEngine
import com.emberr.domain.ai.NoteIndexer
import com.emberr.domain.ai.external.AiSettingsRepository
import com.emberr.domain.calendar.TaskToEventConverter
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.NoteContent
import com.emberr.domain.reminders.EventReminderScheduler
import com.emberr.domain.reminders.ReminderScheduler
import com.emberr.domain.repository.CalendarEventRepositoryImpl
import com.emberr.domain.repository.CalendarTaskRepositoryImpl
import com.emberr.domain.repository.NoteRepositoryImpl
import com.emberr.domain.repository.calendarEventRepositoryWithoutReminders
import com.emberr.domain.repository.taskReminderSchedulerWithoutReminders
import com.emberr.domain.space.ActiveSpaceStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import java.lang.reflect.Proxy
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class IcsCalendarImporterTest {

    private val appDatabase = Room.inMemoryDatabaseBuilder<AppDatabase>()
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
    private val remindersThatAreIgnored: ReminderScheduler = stubOf { Unit }

    private val repository = NoteRepositoryImpl(
        activeSpaceStore = ActiveSpaceStore(settings),
        noteDao = appDatabase.noteDao(),
        folderDao = appDatabase.folderDao(),
        blockDao = appDatabase.blockDao(),
        noteIndexer = NoteIndexer(lazyOf(EmberrDatabase(aiIndexDriver)), LocalAiEngine(aiSettingsThatAreNeverRead), settings),
        calendarTaskDao = appDatabase.calendarTaskDao(),
        taskOccurrenceChangeDao = appDatabase.taskOccurrenceChangeDao(),
        calendarEventRepository = calendarEventRepositoryWithoutReminders(appDatabase),
        imageBlockDao = appDatabase.imageBlockDao(),
        documentBlockDao = appDatabase.documentBlockDao(),
        bookmarkBlockDao = appDatabase.bookmarkBlockDao(),
        categoryDao = appDatabase.categoryDao(),
        selfHostDeletedNoteDao = appDatabase.selfHostDeletedNoteDao(),
        mediaReferenceDao = appDatabase.mediaReferenceDao(),
        canvasDao = appDatabase.canvasDao(),
        movieBlockDao = appDatabase.movieBlockDao()
    )

    private val calendarTaskRepository = CalendarTaskRepositoryImpl(
        noteRepository = repository,
        activeSpaceStore = ActiveSpaceStore(settings),
        calendarTaskDao = appDatabase.calendarTaskDao(),
        taskOccurrenceChangeDao = appDatabase.taskOccurrenceChangeDao(),
        categoryDao = appDatabase.categoryDao(),
        taskReminderScheduler = taskReminderSchedulerWithoutReminders(appDatabase)
    )

    private val calendarEventRepository = CalendarEventRepositoryImpl(
        calendarEventDao = appDatabase.calendarEventDao(),
        calendarEventChangeDao = appDatabase.calendarEventChangeDao(),
        categoryDao = appDatabase.categoryDao(),
        eventReminderScheduler = EventReminderScheduler(
            clockFormatProvider = { true },
            calendarEventDao = appDatabase.calendarEventDao(),
            calendarEventChangeDao = appDatabase.calendarEventChangeDao(),
            reminderScheduler = remindersThatAreIgnored
        )
    )

    private val importer = IcsCalendarImporter(
        repository = repository,
        calendarEventRepository = calendarEventRepository,
        taskToEventConverter = TaskToEventConverter(calendarTaskRepository, calendarEventRepository, remindersThatAreIgnored)
    )

    @AfterTest
    fun closeDatabases() {
        appDatabase.close()
        aiIndexDriver.close()
    }

    private inline fun <reified T : Any> stubOf(crossinline answer: (methodName: String) -> Any?): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { stub, method, arguments ->
            when (method.name) {
                "toString" -> "stub of ${T::class.simpleName}"
                "hashCode" -> System.identityHashCode(stub)
                "equals" -> stub === arguments?.firstOrNull()
                else -> answer(method.name)
            }
        } as T

    private fun calendarFile(dentistTitle: String, dentistDay: String) = """
        BEGIN:VCALENDAR
        BEGIN:VEVENT
        UID:standup
        SUMMARY:Team standup
        DTSTART:20261110T100000
        DTEND:20261110T110000
        RRULE:FREQ=MONTHLY;BYDAY=2TU
        EXDATE:20261208T100000
        END:VEVENT
        BEGIN:VEVENT
        UID:standup
        RECURRENCE-ID:20270112T100000
        SUMMARY:Team standup (moved)
        DTSTART:20270112T150000
        END:VEVENT
        BEGIN:VEVENT
        UID:dentist
        SUMMARY:$dentistTitle
        CATEGORIES:Health
        DTSTART:${dentistDay}T090000
        END:VEVENT
        BEGIN:VEVENT
        UID:holiday
        SUMMARY:Christmas break
        DTSTART;VALUE=DATE:20261224
        DTEND;VALUE=DATE:20261227
        END:VEVENT
        END:VCALENDAR
    """.trimIndent()

    @Test
    fun importingAgainUpdatesEventsAndEventsDeletedInEmberrStayDeleted() = runTest {
        val firstImport = importer.importCalendar(calendarFile("Dentist", "20261118"), fileName = "Work.ics", unsupportedRepeatNote = "")
        assertEquals(CalendarImportResult(addedCount = 3, updatedCount = 0, keptDeletedCount = 0), firstImport)

        val categoryNamesById = repository.getAllCategories().first().associate { it.categoryId to it.name }
        val eventsByTitle = calendarEventRepository.observeEvents().first().associateBy { it.title }
        assertEquals("Work", categoryNamesById[eventsByTitle.getValue("Team standup").categoryId])
        assertEquals("Health", categoryNamesById[eventsByTitle.getValue("Dentist").categoryId])
        val standupEventId = eventsByTitle.getValue("Team standup").eventId
        val standupChanges = calendarEventRepository.observeEventChanges().first()
            .filter { it.eventId == standupEventId }
            .associateBy { it.occurrenceDate }
        assertTrue(standupChanges.getValue("2026-12-08").isCancelled)
        assertEquals("Team standup (moved)", standupChanges.getValue("2027-01-12").overrideTitle)
        assertTrue(calendarTaskRepository.getAllTasksFlow().first().isEmpty())

        val secondImport = importer.importCalendar(calendarFile("Dentist (new time)", "20261119"), fileName = "Work.ics", unsupportedRepeatNote = "")
        assertEquals(CalendarImportResult(addedCount = 0, updatedCount = 3, keptDeletedCount = 0), secondImport)
        val eventsAfterUpdate = calendarEventRepository.observeEvents().first()
        assertEquals(3, eventsAfterUpdate.size)
        assertEquals("2026-11-19", eventsAfterUpdate.single { it.title == "Dentist (new time)" }.startDate)

        calendarEventRepository.deleteEvent(eventsAfterUpdate.single { it.title == "Christmas break" }.eventId)
        val thirdImport = importer.importCalendar(calendarFile("Dentist (new time)", "20261119"), fileName = "Work.ics", unsupportedRepeatNote = "")
        assertEquals(CalendarImportResult(addedCount = 0, updatedCount = 2, keptDeletedCount = 1), thirdImport)
        assertTrue(calendarEventRepository.observeEvents().first().none { it.title == "Christmas break" })
    }

    @Test
    fun reimportingAFileWhoseItemsAreStillOldCheckboxesUpdatesThemInsteadOfAddingCopies() = runTest {
        val dentistEventId = importedEventId("dentist")
        repository.saveDailyNote(
            "2026-11-18",
            NoteContent(blocks = listOf(CheckboxBlock(id = dentistEventId, text = "Dentist", reminderTimestamp = 1_795_000_000_000L, updatedAt = 1_000L)))
        )

        val reimport = importer.importCalendar(calendarFile("Dentist (new time)", "20261119"), fileName = "Work.ics", unsupportedRepeatNote = "")

        assertEquals(CalendarImportResult(addedCount = 2, updatedCount = 1, keptDeletedCount = 0), reimport)
        val dentistEvents = appDatabase.calendarEventDao().getAllEventsIncludingDeleted().filter { it.eventId == dentistEventId }
        assertEquals(listOf("Dentist (new time)"), dentistEvents.map { it.title })
        assertTrue(calendarTaskRepository.getAllTasksFlow().first().isEmpty())
    }

    private fun weeklyStandupFile(seriesTitle: String, changedDayTitle: String?) = buildString {
        appendLine("BEGIN:VCALENDAR")
        appendLine("BEGIN:VEVENT")
        appendLine("UID:weekly-standup")
        appendLine("SUMMARY:$seriesTitle")
        appendLine("DTSTART:20261110T100000")
        appendLine("DTEND:20261110T110000")
        appendLine("RRULE:FREQ=WEEKLY;BYDAY=TU")
        appendLine("END:VEVENT")
        if (changedDayTitle != null) {
            appendLine("BEGIN:VEVENT")
            appendLine("UID:weekly-standup")
            appendLine("RECURRENCE-ID:20261117T100000")
            appendLine("SUMMARY:$changedDayTitle")
            appendLine("DTSTART:20261117T100000")
            appendLine("DTEND:20261117T110000")
            appendLine("END:VEVENT")
        }
        appendLine("END:VCALENDAR")
    }

    @Test
    fun aDayThatLeavesTheFileKeepsOnlyThePeopleAddedInEmberr() = runTest {
        importer.importCalendar(weeklyStandupFile("Team standup", changedDayTitle = "Standup, longer"), fileName = "Work.ics", unsupportedRepeatNote = "")
        val changedDay = calendarEventRepository.observeEventChanges().first().single()
        appDatabase.calendarEventChangeDao().upsertAll(listOf(changedDay.copy(overridePersonNoteIds = "person-ada")))

        importer.importCalendar(weeklyStandupFile("Team standup", changedDayTitle = null), fileName = "Work.ics", unsupportedRepeatNote = "")

        val dayAfterReimport = calendarEventRepository.observeEventChanges().first().single()
        assertEquals("2026-11-17", dayAfterReimport.occurrenceDate)
        assertEquals("person-ada", dayAfterReimport.overridePersonNoteIds)
        assertEquals(null, dayAfterReimport.overrideTitle)
        assertEquals(null, dayAfterReimport.overrideTimestamp)
    }

    @Test
    fun importingTheRealCalendarClearsOldBusyDaysAndDeletedEventsCanBeBroughtBack() = runTest {
        importer.importCalendar(weeklyStandupFile("Busy", changedDayTitle = "Busy"), fileName = "Work.ics", unsupportedRepeatNote = "")
        val standupEventId = calendarEventRepository.observeEvents().first().single().eventId
        assertEquals(listOf("2026-11-17"), calendarEventRepository.observeEventChanges().first().map { it.occurrenceDate })

        importer.importCalendar(weeklyStandupFile("Team standup", changedDayTitle = null), fileName = "Work.ics", unsupportedRepeatNote = "")
        assertTrue(calendarEventRepository.observeEventChanges().first().isEmpty())
        assertEquals("Team standup", calendarEventRepository.observeEvents().first().single().title)

        calendarEventRepository.deleteEvent(standupEventId)
        val keptDeleted = importer.importCalendar(weeklyStandupFile("Team standup", changedDayTitle = null), fileName = "Work.ics", unsupportedRepeatNote = "")
        assertEquals(CalendarImportResult(addedCount = 0, updatedCount = 0, keptDeletedCount = 1), keptDeleted)
        val broughtBack = importer.importCalendar(
            weeklyStandupFile("Team standup", changedDayTitle = null),
            fileName = "Work.ics",
            unsupportedRepeatNote = "",
            bringsBackDeletedEvents = true
        )
        assertEquals(CalendarImportResult(addedCount = 1, updatedCount = 0, keptDeletedCount = 0), broughtBack)
        assertEquals(listOf("Team standup"), calendarEventRepository.observeEvents().first().map { it.title })
    }
}
