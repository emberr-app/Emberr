package com.emberr.domain.repository

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.room.AppDatabase
import com.emberr.data.local.room.entity.DEFAULT_SPACE_ID
import com.emberr.data.local.room.entity.TaskOccurrenceChangeEntity
import com.emberr.database.EmberrDatabase
import com.emberr.domain.ai.LocalAiEngine
import com.emberr.domain.ai.NoteIndexer
import com.emberr.domain.ai.external.AiSettingsRepository
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.NoteContent
import com.emberr.domain.model.RecurrenceFrequency
import com.emberr.domain.model.RecurrenceRule
import com.emberr.domain.space.ActiveSpaceStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import java.lang.reflect.Proxy
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CalendarTaskRepositoryRepeatingTaskFirstDayTest {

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

    private val firstDay = "2026-10-19"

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

    private fun timestampAt(year: Int, month: Int, day: Int, hour: Int): Long =
        LocalDateTime(year, month, day, hour, 0).toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()

    private fun dailyWatering(isChecked: Boolean, updatedAt: Long) = CheckboxBlock(
        id = "water",
        text = "Water the plants",
        isChecked = isChecked,
        reminderTimestamp = timestampAt(2026, 10, 19, 9),
        recurrenceRule = RecurrenceRule(RecurrenceFrequency.DAILY),
        updatedAt = updatedAt
    )

    private suspend fun savedBlockIsChecked(): Boolean =
        (repository.getDailyNote(firstDay)!!.blocks.single { it.id == "water" } as CheckboxBlock).isChecked

    private suspend fun calendarRowOnFirstDay() =
        calendarTaskRepository.getCalendarTasksForDate(firstDay).first().single { it.blockId == "water" }

    @Test
    fun tickingTheFirstDayFromTheCalendarTicksTheBlockAndUntickingClearsBoth() = runTest {
        repository.moveDailyNotesAndCategoriesToAccount(backgroundScope)
        repository.saveDailyNote(firstDay, NoteContent(blocks = listOf(dailyWatering(isChecked = false, updatedAt = 1L))))

        calendarTaskRepository.upsertOccurrenceCompletion("water", firstDay, isChecked = true)

        assertTrue(savedBlockIsChecked())
        assertTrue(calendarRowOnFirstDay().isChecked)
        assertNull(appDatabase.taskOccurrenceChangeDao().getChange("water", firstDay))

        calendarTaskRepository.upsertOccurrenceCompletion("water", firstDay, isChecked = false)

        assertFalse(savedBlockIsChecked())
        assertFalse(calendarRowOnFirstDay().isChecked)
    }

    @Test
    fun tickingTheBlockShowsOnTheFirstDayEvenWhenThatDayWasMovedToAnotherTime() = runTest {
        repository.saveDailyNote(firstDay, NoteContent(blocks = listOf(dailyWatering(isChecked = false, updatedAt = 1L))))
        appDatabase.taskOccurrenceChangeDao().upsert(
            TaskOccurrenceChangeEntity(
                blockId = "water",
                occurrenceDate = firstDay,
                overrideTimestamp = timestampAt(2026, 10, 19, 14),
                updatedAt = 1L
            )
        )

        repository.saveDailyNote(firstDay, NoteContent(blocks = listOf(dailyWatering(isChecked = true, updatedAt = 2L))))

        val firstDayRow = calendarRowOnFirstDay()
        assertTrue(firstDayRow.isChecked)
        assertEquals(timestampAt(2026, 10, 19, 14), firstDayRow.reminderTimestamp)
    }

    @Test
    fun launchStepMovesAnOldFirstDayTickOntoTheBlock() = runTest {
        repository.moveDailyNotesAndCategoriesToAccount(backgroundScope)
        repository.saveDailyNote(firstDay, NoteContent(blocks = listOf(dailyWatering(isChecked = false, updatedAt = 1L))))
        appDatabase.taskOccurrenceChangeDao().upsert(
            TaskOccurrenceChangeEntity(blockId = "water", occurrenceDate = firstDay, isChecked = true, completedAt = 5L, updatedAt = 5L)
        )

        calendarTaskRepository.moveFirstDayDoneStateOntoTaskBlocks()

        assertTrue(savedBlockIsChecked())
        assertTrue(calendarRowOnFirstDay().isChecked)
        assertNull(appDatabase.taskOccurrenceChangeDao().getChange("water", firstDay))
    }

    @Test
    fun anOlderFirstDayTickDoesNotTickBackATaskThatWasUntickedLater() = runTest {
        repository.moveDailyNotesAndCategoriesToAccount(backgroundScope)
        repository.saveDailyNote(firstDay, NoteContent(blocks = listOf(dailyWatering(isChecked = false, updatedAt = 10L))))
        appDatabase.taskOccurrenceChangeDao().upsert(
            TaskOccurrenceChangeEntity(blockId = "water", occurrenceDate = firstDay, isChecked = true, completedAt = 5L, updatedAt = 5L)
        )

        calendarTaskRepository.moveFirstDayDoneStateOntoTaskBlocks()

        assertFalse(savedBlockIsChecked())
        assertFalse(calendarRowOnFirstDay().isChecked)
        assertNull(appDatabase.taskOccurrenceChangeDao().getChange("water", firstDay))
    }
}
