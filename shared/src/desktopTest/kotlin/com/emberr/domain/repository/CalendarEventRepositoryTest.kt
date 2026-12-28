// Checks how edits, moves and deletes of repeating events are saved.
package com.emberr.domain.repository

import androidx.room.Room
import androidx.room.useReaderConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.emberr.data.local.room.AppDatabase
import com.emberr.data.local.room.entity.CalendarEventChangeEntity
import com.emberr.data.local.room.entity.CalendarEventEntity
import com.emberr.data.local.room.entity.withRecurrenceRule
import com.emberr.domain.model.RecurrenceEditScope
import com.emberr.domain.model.RecurrenceFrequency
import com.emberr.domain.model.RecurrenceRule
import com.emberr.domain.reminders.EventReminderScheduler
import com.emberr.domain.reminders.ReminderScheduler
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CalendarEventRepositoryTest {

    private val appDatabase = Room.inMemoryDatabaseBuilder<AppDatabase>()
        .setDriver(BundledSQLiteDriver())
        .build()

    private val remindersThatAreIgnored = object : ReminderScheduler {
        override fun schedule(reminderId: String, title: String, text: String, timestamp: Long) = Unit
        override fun cancel(reminderId: String) = Unit
    }

    private val repository = CalendarEventRepositoryImpl(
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

    @AfterTest
    fun closeDatabase() {
        appDatabase.close()
    }

    private fun timestampAt(year: Int, month: Int, day: Int, hour: Int): Long =
        LocalDateTime(year, month, day, hour, 0).toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()

    private suspend fun createWeeklyStandup() {
        repository.createEvent(
            CalendarEventEntity(
                eventId = "standup",
                title = "Standup",
                startDate = "2026-11-02",
                startTimestamp = timestampAt(2026, 11, 2, 9),
                createdAt = 0L,
                updatedAt = 0L
            ).withRecurrenceRule(RecurrenceRule(RecurrenceFrequency.WEEKLY))
        )
    }

    private suspend fun firstColumnOf(sql: String): List<String> =
        appDatabase.useReaderConnection { connection ->
            connection.usePrepared(sql) { statement ->
                buildList {
                    while (statement.step()) add(statement.getText(0))
                }
            }
        }

    @Test
    fun editingAllFutureDaysSplitsTheEventAndTakesTheLaterDayChangesAlong() = runTest {
        createWeeklyStandup()
        repository.applyScopedDelete("standup", "2026-11-09", RecurrenceEditScope.THIS_OCCURRENCE)
        repository.applyScopedDelete("standup", "2026-11-23", RecurrenceEditScope.THIS_OCCURRENCE)
        val standup = checkNotNull(repository.getEvent("standup"))

        repository.applyScopedEdit(
            eventId = "standup",
            occurrenceDate = "2026-11-16",
            scope = RecurrenceEditScope.ALL_FUTURE_OCCURRENCES,
            editedEvent = standup.copy(title = "Retro", startTimestamp = timestampAt(2026, 11, 16, 10))
        )

        val events = repository.observeEvents().first()
        assertEquals("2026-11-09", events.single { it.eventId == "standup" }.recurrenceUntil)
        val retro = events.single { it.eventId != "standup" }
        assertEquals("Retro", retro.title)
        assertEquals("2026-11-16", retro.startDate)
        assertEquals(timestampAt(2026, 11, 16, 10), retro.startTimestamp)
        assertEquals(RecurrenceFrequency.WEEKLY, retro.recurrenceFrequency)
        assertEquals(null, retro.recurrenceUntil)
        assertEquals(
            setOf("standup" to "2026-11-09", retro.eventId to "2026-11-23"),
            repository.observeEventChanges().first().map { it.eventId to it.occurrenceDate }.toSet()
        )
        assertEquals(
            listOf("1"),
            firstColumnOf("SELECT isDeleted FROM calendar_event_changes WHERE eventId = 'standup' AND occurrenceDate = '2026-11-23'")
        )
    }

    @Test
    fun oneDayPutBackToTheUsualReminderDoesNotTakeTheRemindersOfTheOtherDays() = runTest {
        createWeeklyStandup()
        val standup = checkNotNull(repository.getEvent("standup")).copy(reminderMinutesBefore = "10,1440")
        repository.updateEvent(standup)

        repository.applyScopedEdit(
            eventId = "standup",
            occurrenceDate = "2026-11-09",
            scope = RecurrenceEditScope.THIS_OCCURRENCE,
            editedEvent = standup.copy(startTimestamp = timestampAt(2026, 11, 9, 9), reminderMinutesBefore = null)
        )

        assertEquals("0", repository.observeEventChanges().first().single().overrideReminderMinutesBefore)
        assertEquals("10,1440", repository.getEvent("standup")?.reminderMinutesBefore)
    }

    @Test
    fun movingEveryDayOfAnEventKeepsItsIdAndTakesItsDayChangesToTheShiftedDays() = runTest {
        createWeeklyStandup()
        repository.applyScopedDelete("standup", "2026-11-09", RecurrenceEditScope.THIS_OCCURRENCE)

        repository.applyScopedMove(
            eventId = "standup",
            occurrenceDate = "2026-11-16",
            targetDate = "2026-11-17",
            scope = RecurrenceEditScope.ALL_OCCURRENCES,
            timestamp = timestampAt(2026, 11, 17, 10),
            allDay = null
        )

        val standup = repository.observeEvents().first().single()
        assertEquals("standup", standup.eventId)
        assertEquals("2026-11-03", standup.startDate)
        assertEquals(timestampAt(2026, 11, 3, 10), standup.startTimestamp)
        assertEquals(
            listOf("standup" to "2026-11-10"),
            repository.observeEventChanges().first().map { it.eventId to it.occurrenceDate }
        )
        assertEquals(
            listOf("1"),
            firstColumnOf("SELECT isDeleted FROM calendar_event_changes WHERE eventId = 'standup' AND occurrenceDate = '2026-11-09'")
        )
    }

    @Test
    fun deletingAnEventKeepsItAndItsDayChangesAsDeletedRowsSoOtherDevicesLearnOfIt() = runTest {
        createWeeklyStandup()
        repository.applyScopedDelete("standup", "2026-11-09", RecurrenceEditScope.THIS_OCCURRENCE)

        repository.deleteEvent("standup")

        assertEquals(emptyList(), repository.observeEvents().first())
        assertEquals(emptyList(), repository.observeEventChanges().first())
        assertEquals(listOf("1"), firstColumnOf("SELECT isDeleted FROM calendar_events"))
        assertEquals(listOf("1"), firstColumnOf("SELECT isDeleted FROM calendar_event_changes"))
    }

    @Test
    fun incomingDayChangesMergeOneByOneSoEditsToDifferentDaysOnTwoDevicesBothSurvive() = runTest {
        createWeeklyStandup()
        repository.applyScopedDelete("standup", "2026-11-09", RecurrenceEditScope.THIS_OCCURRENCE)
        val localStandup = checkNotNull(repository.getEvent("standup"))
        val olderCopyFromOtherDevice = localStandup.copy(title = "Old title", updatedAt = localStandup.updatedAt - 1)
        val dayMovedOnOtherDevice = CalendarEventChangeEntity(
            eventId = "standup",
            occurrenceDate = "2026-11-16",
            overrideTimestamp = timestampAt(2026, 11, 16, 11),
            updatedAt = 7L
        )

        repository.applyIncomingEventsWhileSyncLockHeld(listOf(olderCopyFromOtherDevice), listOf(dayMovedOnOtherDevice))

        assertEquals("Standup", repository.getEvent("standup")?.title)
        val changesByDate = repository.observeEventChanges().first().associateBy { it.occurrenceDate }
        assertEquals(setOf("2026-11-09", "2026-11-16"), changesByDate.keys)
        assertTrue(changesByDate.getValue("2026-11-09").isCancelled)
        assertEquals(dayMovedOnOtherDevice, changesByDate.getValue("2026-11-16"))
    }

    @Test
    fun anIncomingDeleteWinsOnlyWhenItIsNewerThanTheLocalEdit() = runTest {
        createWeeklyStandup()
        val localStandup = checkNotNull(repository.getEvent("standup"))

        repository.applyIncomingEventsWhileSyncLockHeld(listOf(localStandup.copy(isDeleted = true, updatedAt = localStandup.updatedAt - 1)), emptyList())
        val afterOlderDelete = repository.getEvent("standup")
        repository.applyIncomingEventsWhileSyncLockHeld(listOf(localStandup.copy(isDeleted = true, updatedAt = localStandup.updatedAt + 1)), emptyList())

        assertEquals(localStandup, afterOlderDelete)
        assertEquals(null, repository.getEvent("standup"))
        assertEquals(listOf((localStandup.updatedAt + 1).toString()), firstColumnOf("SELECT updatedAt FROM calendar_events"))
    }
}
