package com.emberr.domain.importer.ics

import com.emberr.domain.model.PlaceCoordinates
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class IcsReaderTest {

    private val berlin = TimeZone.of("Europe/Berlin")

    private fun berlinTime(year: Int, month: Int, day: Int, hour: Int, minute: Int): IcsTime =
        IcsTime.Timed(LocalDateTime(year, month, day, hour, minute).toInstant(berlin))

    @Test
    fun readsAGoogleCalendarExportWithRepeatsMovedOccurrencesAndAllDayEvents() {
        val calendar = IcsReader.read(
            """
            BEGIN:VCALENDAR
            PRODID:-//Google Inc//Google Calendar 70.9054//EN
            VERSION:2.0
            X-WR-CALNAME:Work
            BEGIN:VEVENT
            DTSTART;TZID=Europe/Berlin:20261110T100000
            DTEND;TZID=Europe/Berlin:20261110T110000
            RRULE:FREQ=MONTHLY;BYDAY=2TU;UNTIL=20270630T215959Z
            EXDATE;TZID=Europe/Berlin:20261208T100000
            UID:standup@google.com
            SUMMARY:Team standup\, monthly sync
            DESCRIPTION:Agenda:\n- Updates\n- Blockers. This line is long enough to be
              folded by Google
            LOCATION:Room 4\; 2nd floor
            STATUS:CONFIRMED
            BEGIN:VALARM
            ACTION:DISPLAY
            DESCRIPTION:This is an event reminder
            TRIGGER:-P0DT0H10M0S
            END:VALARM
            END:VEVENT
            BEGIN:VEVENT
            DTSTART;TZID=Europe/Berlin:20270112T150000
            DTEND;TZID=Europe/Berlin:20270112T160000
            RECURRENCE-ID;TZID=Europe/Berlin:20270112T100000
            UID:standup@google.com
            SUMMARY:Team standup (moved)
            END:VEVENT
            BEGIN:VEVENT
            DTSTART;VALUE=DATE:20261224
            DTEND;VALUE=DATE:20261227
            UID:holiday@google.com
            SUMMARY:Christmas break
            END:VEVENT
            END:VCALENDAR
            """.trimIndent()
        )

        assertEquals("Work", calendar.name)
        val (standup, movedStandup, holiday) = calendar.events

        assertEquals("standup@google.com", standup.uid)
        assertEquals("Team standup, monthly sync", standup.summary)
        assertEquals("Agenda:\n- Updates\n- Blockers. This line is long enough to be folded by Google", standup.description)
        assertEquals("Room 4; 2nd floor", standup.location)
        assertEquals(berlinTime(2026, 11, 10, 10, 0), standup.start)
        assertEquals(berlinTime(2026, 11, 10, 11, 0), standup.end)
        assertEquals("MONTHLY", standup.repeatRule?.frequency)
        assertEquals(listOf(IcsWeekday(DayOfWeek.TUESDAY, position = 2)), standup.repeatRule?.byDay)
        assertEquals(IcsTime.Timed(Instant.parse("2027-06-30T21:59:59Z")), standup.repeatRule?.until)
        assertEquals(listOf(berlinTime(2026, 12, 8, 10, 0)), standup.excludedStarts)
        assertEquals(listOf<IcsAlarm>(IcsAlarm.Relative(offset = -(10.minutes), isFromEnd = false)), standup.alarms)

        assertEquals(berlinTime(2027, 1, 12, 10, 0), movedStandup.recurrenceId)
        assertEquals(berlinTime(2027, 1, 12, 15, 0), movedStandup.start)

        assertEquals(IcsTime.AllDay(LocalDate(2026, 12, 24)), holiday.start)
        assertEquals(IcsTime.AllDay(LocalDate(2026, 12, 27)), holiday.end)
        assertNull(holiday.repeatRule)
    }

    @Test
    fun readsAnOutlookExportWithWindowsTimeZoneNamesAndWindowsLineEndings() {
        val calendar = IcsReader.read(
            """
            BEGIN:VCALENDAR
            METHOD:PUBLISH
            PRODID:Microsoft Exchange Server 2010
            VERSION:2.0
            BEGIN:VTIMEZONE
            TZID:W. Europe Standard Time
            BEGIN:STANDARD
            DTSTART:16010101T030000
            TZOFFSETFROM:+0200
            TZOFFSETTO:+0100
            RRULE:FREQ=YEARLY;INTERVAL=1;BYDAY=-1SU;BYMONTH=10
            END:STANDARD
            END:VTIMEZONE
            BEGIN:VEVENT
            UID:040000008200E00074C5B7101A82E008
            SUMMARY:Dentist
            DTSTART;TZID=W. Europe Standard Time:20261118T083000
            DURATION:PT45M
            CATEGORIES:Health,Personal
            GEO:52.52;13.405
            END:VEVENT
            BEGIN:VEVENT
            UID:call-in-india
            SUMMARY:Client call
            DTSTART;TZID="(UTC+05:30) Chennai, Kolkata, Mumbai, New Delhi":20261120T090000
            STATUS:CANCELLED
            END:VEVENT
            END:VCALENDAR
            """.trimIndent().replace("\n", "\r\n")
        )

        assertNull(calendar.name)
        val (dentist, clientCall) = calendar.events

        assertEquals(berlinTime(2026, 11, 18, 8, 30), dentist.start)
        assertNull(dentist.end)
        assertEquals(45.minutes, dentist.duration)
        assertEquals(listOf("Health", "Personal"), dentist.categories)
        assertEquals(PlaceCoordinates(52.52, 13.405), dentist.coordinates)
        assertNull(dentist.repeatRule)

        assertEquals(
            IcsTime.Timed(LocalDateTime(2026, 11, 20, 9, 0).toInstant(UtcOffset(hours = 5, minutes = 30))),
            clientCall.start
        )
        assertTrue(clientCall.isCancelled)
    }
}
