// Checks which copy of a calendar event is kept when two devices sync.
package com.emberr.domain.calendar

import com.emberr.data.local.room.entity.CalendarEventChangeEntity
import com.emberr.data.local.room.entity.CalendarEventEntity
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CalendarEventSyncMergeTest {

    private fun standup(updatedAt: Long, isDeleted: Boolean = false) = CalendarEventEntity(
        eventId = "standup",
        title = "Standup",
        startDate = "2026-11-02",
        startTimestamp = 1L,
        createdAt = 1L,
        updatedAt = updatedAt,
        isDeleted = isDeleted
    )

    private fun cancelled(occurrenceDate: String, updatedAt: Long) =
        CalendarEventChangeEntity(eventId = "standup", occurrenceDate = occurrenceDate, isCancelled = true, updatedAt = updatedAt)

    @Test
    fun twoDevicesEditingDifferentDaysOfOneEventKeepBothEdits() {
        val phone = calendarEventSyncPayloadOf(standup(updatedAt = 1), listOf(cancelled("2026-11-09", updatedAt = 5)))
        val laptop = calendarEventSyncPayloadOf(standup(updatedAt = 1), listOf(cancelled("2026-11-16", updatedAt = 6)))

        val merged = mergeCalendarEventSyncPayloads(phone, laptop)

        assertEquals(listOf("2026-11-09", "2026-11-16"), merged.changes.map { it.occurrenceDate })
        assertFalse(serverPayloadHasEveryLocalRow(laptop, phone))
        assertTrue(serverPayloadHasEveryLocalRow(merged, phone))
    }

    @Test
    fun aDeleteWinsOnlyWhenItIsNewerThanTheEdit() {
        val edited = calendarEventSyncPayloadOf(standup(updatedAt = 10).copy(title = "Retro"), emptyList())
        val deletedLater = calendarEventSyncPayloadOf(standup(updatedAt = 20, isDeleted = true), emptyList())
        val deletedEarlier = calendarEventSyncPayloadOf(standup(updatedAt = 5, isDeleted = true), emptyList())

        assertTrue(mergeCalendarEventSyncPayloads(edited, deletedLater).event.isDeleted)
        assertEquals("Retro", mergeCalendarEventSyncPayloads(deletedEarlier, edited).event.title)
        assertFalse(mergeCalendarEventSyncPayloads(edited, deletedEarlier).event.isDeleted)
    }

    @Test
    fun twoEditsWithTheSameTimeEndTheSameOnBothDevices() {
        val phone = calendarEventSyncPayloadOf(standup(updatedAt = 10).copy(title = "Retro"), listOf(cancelled("2026-11-09", updatedAt = 7)))
        val laptop = calendarEventSyncPayloadOf(
            standup(updatedAt = 10).copy(title = "Planning"),
            listOf(cancelled("2026-11-09", updatedAt = 7).copy(isCancelled = false, overrideTitle = "Short standup"))
        )

        val mergedOnPhone = mergeCalendarEventSyncPayloads(localPayload = phone, serverPayload = laptop)
        val mergedOnLaptop = mergeCalendarEventSyncPayloads(localPayload = laptop, serverPayload = phone)

        assertEquals(mergedOnPhone, mergedOnLaptop)
        assertEquals(incomingEventWins(phone.event, laptop.event), !incomingEventWins(laptop.event, phone.event))
    }

    @Test
    fun anOlderAppSendingTheSameEventBackWithoutItsRemindersDoesNotRemoveThem() {
        val withReminders = calendarEventSyncPayloadOf(
            standup(updatedAt = 10).copy(reminderMinutesBefore = "10,1440"),
            listOf(cancelled("2026-11-09", updatedAt = 7).copy(overrideReminderMinutesBefore = "60"))
        )
        val sentBackByOlderApp = calendarEventSyncPayloadOf(standup(updatedAt = 10), listOf(cancelled("2026-11-09", updatedAt = 7)))

        assertEquals(withReminders, mergeCalendarEventSyncPayloads(localPayload = withReminders, serverPayload = sentBackByOlderApp))
        assertEquals(withReminders, mergeCalendarEventSyncPayloads(localPayload = sentBackByOlderApp, serverPayload = withReminders))
    }

    @Test
    fun theSyncedFormatOfAnEventWithItsChangesReadsWithItsFieldNames() {
        val savedPayload = """
            {"event":{"eventId":"standup","title":"Standup","startDate":"2026-11-02","startTimestamp":1,"createdAt":1,"updatedAt":2},
             "changes":[{"eventId":"standup","occurrenceDate":"2026-11-09","isCancelled":true,"updatedAt":3}]}
        """.trimIndent()

        val payload = Json { ignoreUnknownKeys = true }.decodeFromString(CalendarEventSyncPayload.serializer(), savedPayload)

        assertEquals(standup(updatedAt = 2), payload.event)
        assertEquals(listOf(cancelled("2026-11-09", updatedAt = 3)), payload.changes)
        assertEquals(3L, payload.newestUpdatedAt())
    }
}
