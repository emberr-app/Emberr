package com.emberr.presentation.voice

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals

class VoiceTaskReminderTest {

    private val today = LocalDate(2026, 9, 23)

    private fun timestampAt(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime(year, month, day, hour, minute).toInstant(TimeZone.UTC).toEpochMilliseconds()

    @Test
    fun pickingADateKeepsTheTimeTheTaskAlreadyHad() {
        val reminder = timestampAt(2026, 9, 24, 17, 45)
        val pickedDate = timestampAt(2026, 10, 2, 0, 0)

        assertEquals(timestampAt(2026, 10, 2, 17, 45),
            reminderMovedToDate(reminder, pickedDate, TimeZone.UTC)
        )
    }

    @Test
    fun pickingATimeKeepsTheDateTheTaskAlreadyHad() {
        val reminder = timestampAt(2026, 9, 25, 9, 0)

        assertEquals(
            timestampAt(2026, 9, 25, 20, 15),
            reminderMovedToTime(reminder, 20, 15, today, TimeZone.UTC)
        )
    }
}
