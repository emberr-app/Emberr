package com.emberr.domain.importer.ics

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class CalendarLinkDownloaderTest {

    private val calendarText = "BEGIN:VCALENDAR\r\nEND:VCALENDAR\r\n"

    @Test
    fun webcalAndBareLinksAreDownloadedOverHttpsAndNamedAfterTheirFileOrWebsite() = runTest {
        val requestedAddresses = mutableListOf<String>()
        val downloader = CalendarLinkDownloader(
            HttpClient(MockEngine { request ->
                requestedAddresses += request.url.toString()
                respond(calendarText, HttpStatusCode.OK)
            })
        )

        val teamCalendar = downloader.download("  webcal://example.com/feeds/team.ics  ")
        val holidayFeed = downloader.download("calendar.example.org/holidays")

        assertEquals(listOf("https://example.com/feeds/team.ics", "https://calendar.example.org/holidays"), requestedAddresses)
        assertEquals("team.ics", teamCalendar.name)
        assertEquals(calendarText, teamCalendar.text)
        assertEquals("calendar.example.org", holidayFeed.name)
    }

    @Test
    fun textThatIsNotALinkAndLinksThatFailAreReportedSeparately() = runTest {
        val downloader = CalendarLinkDownloader(HttpClient(MockEngine { respond("", HttpStatusCode.NotFound) }))

        assertFailsWith<CalendarLinkNotUsableException> { downloader.download("team standup notes") }
        assertFailsWith<CalendarLinkNotUsableException> { downloader.download("ftp://example.com/team.ics") }
        assertFailsWith<CalendarDownloadFailedException> { downloader.download("https://example.com/missing.ics") }
    }
}
