// Checks when several reminders of one item ring and how the list is saved.
package com.emberr.domain.model

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class ReminderTimesTest {

    private val berlin = TimeZone.of("Europe/Berlin")

    private fun berlinMillis(day: Int, hour: Int, minute: Int = 0): Long =
        LocalDateTime(2026, 10, day, hour, minute).toInstant(berlin).toEpochMilliseconds()

    @Test
    fun remindersRingInOrderAndADayBeforeKeepsTheClockTimeWhenTheClocksChange() {
        val sundayTheClocksChange = berlinMillis(day = 25, hour = 9)

        val ringTimes = reminderTimesOf(sundayTheClocksChange, allDay = null, savedMinutesBefore = listOf(0, 10, 1440), timeZone = berlin)

        assertEquals(
            listOf(berlinMillis(day = 24, hour = 9), berlinMillis(day = 25, hour = 8, minute = 50), sundayTheClocksChange),
            ringTimes.map { reminderTime -> reminderTime.timestamp }
        )
    }

    @Test
    fun theSavedColumnTellsTheDefaultApartFromNoReminders() {
        assertEquals(null, reminderMinutesBeforeFromColumn(null.toReminderMinutesColumn()))
        assertEquals(emptyList(), reminderMinutesBeforeFromColumn(emptyList<Int>().toReminderMinutesColumn()))
        assertEquals(listOf(0, 10, 1440), reminderMinutesBeforeFromColumn("0,10,1440"))
    }

    @Test
    fun aTodoWithoutItsOwnRemindersIsSavedExactlyAsOlderVersionsSaveIt() {
        val json = Json { encodeDefaults = true }
        val todo = CheckboxBlock(id = "call-bank", text = "Call bank")
        val todoWithReminders = todo.copy(reminderMinutesBefore = listOf(10, 60))

        assertFalse("reminderMinutesBefore" in json.encodeToString(CheckboxBlock.serializer(), todo))
        assertEquals(
            todoWithReminders,
            json.decodeFromString(CheckboxBlock.serializer(), json.encodeToString(CheckboxBlock.serializer(), todoWithReminders))
        )
    }
}
