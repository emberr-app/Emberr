package com.emberr.domain.importer.ics

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.room.AppDatabase
import com.emberr.data.local.room.entity.DEFAULT_SPACE_ID
import com.emberr.data.local.room.entity.shownOnDateString
import com.emberr.database.EmberrDatabase
import com.emberr.domain.ai.LocalAiEngine
import com.emberr.domain.ai.NoteIndexer
import com.emberr.domain.ai.external.AiSettingsRepository
import com.emberr.domain.model.RecurrenceEditScope
import com.emberr.domain.reminders.ReminderRescheduler
import com.emberr.domain.reminders.ReminderScheduler
import com.emberr.domain.repository.NoteRepositoryImpl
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
        calendarEventExceptionDao = appDatabase.calendarEventExceptionDao(),
        imageBlockDao = appDatabase.imageBlockDao(),
        documentBlockDao = appDatabase.documentBlockDao(),
        bookmarkBlockDao = appDatabase.bookmarkBlockDao(),
        categoryDao = appDatabase.categoryDao(),
        propertyTagDao = appDatabase.propertyTagDao(),
        customPropertyDao = appDatabase.customPropertyDao(),
        selfHostDeletedNoteDao = appDatabase.selfHostDeletedNoteDao(),
        mediaReferenceDao = appDatabase.mediaReferenceDao(),
        canvasDao = appDatabase.canvasDao(),
        movieBlockDao = appDatabase.movieBlockDao()
    )

    private val importer = IcsCalendarImporter(
        repository = repository,
        reminderRescheduler = ReminderRescheduler(
            calendarTaskDao = appDatabase.calendarTaskDao(),
            calendarEventExceptionDao = appDatabase.calendarEventExceptionDao(),
            noteDao = appDatabase.noteDao(),
            reminderScheduler = remindersThatAreIgnored
        )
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
        val tasksByText = repository.getAllTasksFlow().first().associateBy { it.text }
        assertEquals("Work", categoryNamesById[tasksByText.getValue("Team standup").categoryId])
        assertEquals("Health", categoryNamesById[tasksByText.getValue("Dentist").categoryId])
        val standupBlockId = tasksByText.getValue("Team standup").blockId
        val standupChanges = repository.getEventExceptions(listOf(standupBlockId)).associateBy { it.occurrenceDate }
        assertTrue(standupChanges.getValue("2026-12-08").isCancelled)
        assertEquals("Team standup (moved)", standupChanges.getValue("2027-01-12").overrideText)

        val secondImport = importer.importCalendar(calendarFile("Dentist (new time)", "20261119"), fileName = "Work.ics", unsupportedRepeatNote = "")
        assertEquals(CalendarImportResult(addedCount = 0, updatedCount = 3, keptDeletedCount = 0), secondImport)
        val tasksAfterUpdate = repository.getAllTasksFlow().first()
        assertEquals(3, tasksAfterUpdate.size)
        assertEquals("2026-11-19", tasksAfterUpdate.single { it.text == "Dentist (new time)" }.shownOnDateString())

        val holidayBlockId = tasksAfterUpdate.single { it.text == "Christmas break" }.blockId
        repository.applyRecurrenceScopedDelete(holidayBlockId, "2026-12-24", RecurrenceEditScope.ALL_EVENTS)
        val thirdImport = importer.importCalendar(calendarFile("Dentist (new time)", "20261119"), fileName = "Work.ics", unsupportedRepeatNote = "")
        assertEquals(CalendarImportResult(addedCount = 0, updatedCount = 2, keptDeletedCount = 1), thirdImport)
        assertTrue(repository.getAllTasksFlow().first().none { it.text == "Christmas break" })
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
    fun importingTheRealCalendarClearsOldBusyDaysButKeepsTicksAndDeletedEventsCanBeBroughtBack() = runTest {
        importer.importCalendar(weeklyStandupFile("Busy", changedDayTitle = "Busy"), fileName = "Work.ics", unsupportedRepeatNote = "")
        val standupBlockId = repository.getAllTasksFlow().first().single().blockId
        repository.upsertOccurrenceCompletion(standupBlockId, "2026-11-17", isChecked = true)

        importer.importCalendar(weeklyStandupFile("Team standup", changedDayTitle = null), fileName = "Work.ics", unsupportedRepeatNote = "")
        val changedDay = repository.getEventExceptions(listOf(standupBlockId)).single { it.occurrenceDate == "2026-11-17" }
        assertEquals(null, changedDay.overrideText)
        assertTrue(changedDay.isChecked)
        assertEquals("Team standup", repository.getAllTasksFlow().first().single().text)

        repository.applyRecurrenceScopedDelete(standupBlockId, "2026-11-10", RecurrenceEditScope.ALL_EVENTS)
        val keptDeleted = importer.importCalendar(weeklyStandupFile("Team standup", changedDayTitle = null), fileName = "Work.ics", unsupportedRepeatNote = "")
        assertEquals(CalendarImportResult(addedCount = 0, updatedCount = 0, keptDeletedCount = 1), keptDeleted)
        val broughtBack = importer.importCalendar(
            weeklyStandupFile("Team standup", changedDayTitle = null),
            fileName = "Work.ics",
            unsupportedRepeatNote = "",
            bringsBackDeletedEvents = true
        )
        assertEquals(CalendarImportResult(addedCount = 1, updatedCount = 0, keptDeletedCount = 0), broughtBack)
        assertEquals(listOf("Team standup"), repository.getAllTasksFlow().first().map { it.text })
    }
}
