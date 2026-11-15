package com.emberr.domain.importer.ics

import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.MonthlyRepeatKind
import com.emberr.domain.model.RecurrenceFrequency
import com.emberr.domain.model.RecurrenceRule
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class IcsEventMapperTest {

    private val berlin = TimeZone.of("Europe/Berlin")
    private val unsupportedRepeatNote = "Repeated in the original calendar."

    private fun berlinTimestamp(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime(year, month, day, hour, minute).toInstant(berlin).toEpochMilliseconds()

    private fun mapped(icsText: String, fallbackCategoryName: String = "Work"): List<ImportedCalendarEvent> =
        IcsEventMapper.map(IcsReader.read(icsText.trimIndent()), fallbackCategoryName, unsupportedRepeatNote, berlin)

    @Test
    fun aRepeatingSeriesKeepsItsSkippedAndMovedOccurrencesAndAllDayEventsKeepTheirLength() {
        val (standup, holiday) = mapped(
            """
            BEGIN:VCALENDAR
            BEGIN:VEVENT
            UID:standup
            SUMMARY:Team standup
            DTSTART;TZID=Europe/Berlin:20261110T100000
            DTEND;TZID=Europe/Berlin:20261110T110000
            RRULE:FREQ=MONTHLY;BYDAY=2TU;UNTIL=20270630T215959Z
            EXDATE;TZID=Europe/Berlin:20261208T100000
            END:VEVENT
            BEGIN:VEVENT
            UID:standup
            RECURRENCE-ID;TZID=Europe/Berlin:20270112T100000
            SUMMARY:Team standup (moved)
            DTSTART;TZID=Europe/Berlin:20270112T150000
            DTEND;TZID=Europe/Berlin:20270112T160000
            END:VEVENT
            BEGIN:VEVENT
            UID:holiday
            SUMMARY:Christmas break
            DTSTART;VALUE=DATE:20261224
            DTEND;VALUE=DATE:20261227
            END:VEVENT
            END:VCALENDAR
            """
        )

        assertEquals(LocalDate(2026, 11, 10), standup.startDate)
        assertEquals(berlinTimestamp(2026, 11, 10, 10, 0), standup.reminderTimestamp)
        assertEquals(60, standup.durationMinutes)
        assertEquals(
            RecurrenceRule(RecurrenceFrequency.MONTHLY, untilDateString = "2027-06-30", monthlyKind = MonthlyRepeatKind.WEEKDAY_POSITION),
            standup.recurrenceRule
        )
        assertEquals("Work", standup.categoryName)
        assertEquals(listOf(LocalDate(2026, 12, 8)), standup.cancelledOccurrenceDates)
        val movedStandup = standup.changedOccurrences.single()
        assertEquals(LocalDate(2027, 1, 12), movedStandup.occurrenceDate)
        assertEquals("Team standup (moved)", movedStandup.text)
        assertEquals(berlinTimestamp(2027, 1, 12, 15, 0), movedStandup.reminderTimestamp)

        assertEquals(LocalDate(2026, 12, 24), holiday.startDate)
        assertEquals(AllDaySpan(lengthInDays = 3, isReminderOn = false), holiday.allDay)
        assertNull(holiday.recurrenceRule)
    }

    @Test
    fun categoriesDefaultsUnsupportedRepeatsAndCountsAreHandled() {
        val events = mapped(
            """
            BEGIN:VCALENDAR
            BEGIN:VEVENT
            UID:checkup
            SUMMARY:Checkup
            CATEGORIES:Health,Personal
            DTSTART;TZID=Europe/Berlin:20261103T090000
            END:VEVENT
            BEGIN:VEVENT
            UID:rent
            SUMMARY:Pay rent
            DESCRIPTION:Transfer to landlord
            DTSTART;VALUE=DATE:20261130
            RRULE:FREQ=MONTHLY;BYMONTHDAY=-1
            END:VEVENT
            BEGIN:VEVENT
            UID:classes
            SUMMARY:Spanish class
            DTSTART;TZID=Europe/Berlin:20261102T180000
            DTEND;TZID=Europe/Berlin:20261102T193000
            RRULE:FREQ=WEEKLY;BYDAY=MO,WE;COUNT=4
            END:VEVENT
            BEGIN:VEVENT
            UID:cancelled-meeting
            SUMMARY:Cancelled meeting
            STATUS:CANCELLED
            DTSTART;TZID=Europe/Berlin:20261120T090000
            END:VEVENT
            END:VCALENDAR
            """
        )

        val (checkup, rent, classes) = events
        assertEquals(listOf("Checkup", "Pay rent", "Spanish class"), events.map { it.text })

        assertEquals("Health", checkup.categoryName)
        assertEquals(30, checkup.durationMinutes)

        assertNull(rent.recurrenceRule)
        assertEquals("Transfer to landlord\n\n$unsupportedRepeatNote", rent.description)

        assertEquals(90, classes.durationMinutes)
        assertEquals(
            RecurrenceRule(RecurrenceFrequency.WEEKLY, daysOfWeek = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY), untilDateString = "2026-11-11"),
            classes.recurrenceRule
        )
    }

    @Test
    fun allDayEventsWithAnAlarmGetTheirReminderTurnedOn() {
        val (party, trip) = mapped(
            """
            BEGIN:VCALENDAR
            BEGIN:VEVENT
            UID:party
            SUMMARY:Birthday party
            DTSTART;VALUE=DATE:20261205
            BEGIN:VALARM
            ACTION:DISPLAY
            TRIGGER:PT8H
            END:VALARM
            END:VEVENT
            BEGIN:VEVENT
            UID:trip
            SUMMARY:Trip
            DTSTART;VALUE=DATE:20261210
            BEGIN:VALARM
            ACTION:DISPLAY
            TRIGGER:-PT15H
            END:VALARM
            END:VEVENT
            END:VCALENDAR
            """
        )

        assertEquals(AllDaySpan(lengthInDays = 1, isReminderOn = true), party.allDay)
        assertEquals(berlinTimestamp(2026, 12, 5, 8, 0), party.reminderTimestamp)
        assertEquals(AllDaySpan(lengthInDays = 1, isReminderOn = true), trip.allDay)
        assertEquals(berlinTimestamp(2026, 12, 10, 9, 0), trip.reminderTimestamp)
    }
}
