package com.emberr.domain.reminders

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.room.AppDatabase
import com.emberr.data.local.room.entity.CalendarEventChangeEntity
import com.emberr.data.local.room.entity.CalendarEventEntity
import com.emberr.data.local.room.entity.DEFAULT_SPACE_ID
import com.emberr.data.local.room.entity.withRecurrenceRule
import com.emberr.database.EmberrDatabase
import com.emberr.domain.ai.LocalAiEngine
import com.emberr.domain.ai.NoteIndexer
import com.emberr.domain.ai.external.AiSettingsRepository
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.NoteContent
import com.emberr.domain.model.RecurrenceFrequency
import com.emberr.domain.model.RecurrenceRule
import com.emberr.domain.repository.NoteRepositoryImpl
import com.emberr.domain.repository.calendarEventRepositoryWithoutReminders
import com.emberr.domain.space.ActiveSpaceStore
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import java.lang.reflect.Proxy
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ReminderTargetResolverTest {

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

    private val noteRepository = NoteRepositoryImpl(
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

    private val resolver = ReminderTargetResolver(
        calendarTaskDao = appDatabase.calendarTaskDao(),
        noteDao = appDatabase.noteDao(),
        calendarEventDao = appDatabase.calendarEventDao(),
        calendarEventChangeDao = appDatabase.calendarEventChangeDao()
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

    private fun timestampAt(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Long =
        LocalDateTime(year, month, day, hour, minute).toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()

    @Test
    fun aReminderForAToDoInADailyNoteOpensThatDailyNote() = runTest {
        val dentist = CheckboxBlock(
            id = "dentist",
            text = "Call the dentist",
            reminderTimestamp = timestampAt(2026, 11, 20, 10),
            updatedAt = 1L
        )
        noteRepository.saveDailyNote("2026-11-20", NoteContent(blocks = listOf(dentist)))
        val dailyNote = checkNotNull(noteRepository.getDailyNoteMetadata("2026-11-20"))

        val target = resolver.resolve("dentist")

        assertEquals(
            ReminderTarget.TaskNote(spaceId = dailyNote.spaceId, noteId = dailyNote.noteId, isDaily = true, dateString = "2026-11-20"),
            target
        )
    }

    @Test
    fun aReminderForAMovedDayOfARepeatingEventOpensTheDayItWasMovedTo() = runTest {
        appDatabase.calendarEventDao().upsert(
            CalendarEventEntity(
                eventId = "standup",
                title = "Standup",
                startDate = "2026-11-02",
                startTimestamp = timestampAt(2026, 11, 2, 9),
                createdAt = 0L,
                updatedAt = 0L
            ).withRecurrenceRule(RecurrenceRule(RecurrenceFrequency.WEEKLY))
        )
        appDatabase.calendarEventChangeDao().upsert(
            CalendarEventChangeEntity(
                eventId = "standup",
                occurrenceDate = "2026-11-16",
                overrideTimestamp = timestampAt(2026, 11, 17, 14),
                updatedAt = 0L
            )
        )

        val target = resolver.resolve(eventReminderId("standup"), nowMillis = timestampAt(2026, 11, 17, 14, 5))

        assertEquals(ReminderTarget.Event(eventId = "standup", shownDateString = "2026-11-17"), target)
    }
}
