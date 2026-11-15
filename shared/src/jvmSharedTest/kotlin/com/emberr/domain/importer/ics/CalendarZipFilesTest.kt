package com.emberr.domain.importer.ics

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals

class CalendarZipFilesTest {

    private fun zipOf(vararg entries: Pair<String, String>): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            entries.forEach { (path, text) ->
                zip.putNextEntry(ZipEntry(path))
                zip.write(text.encodeToByteArray())
                zip.closeEntry()
            }
        }
        return output.toByteArray()
    }

    @Test
    fun aGoogleExportZipGivesOneCalendarPerIcsFileAndAPlainFileGivesOne() {
        val googleExport = zipOf(
            "you@gmail.com.ics" to "BEGIN:VCALENDAR\nX-WR-CALNAME:Personal\nEND:VCALENDAR",
            "Family_abc@group.calendar.google.com.ics" to "BEGIN:VCALENDAR\nX-WR-CALNAME:Family\nEND:VCALENDAR",
            "__MACOSX/._Family.ics" to "mac leftovers",
            "readme.txt" to "not a calendar"
        )

        val fromZip = pickedCalendarFilesOf("calendar-export.zip", googleExport)
        val fromPlainFile = pickedCalendarFilesOf("team.ics", "BEGIN:VCALENDAR\nEND:VCALENDAR".encodeToByteArray())

        assertEquals("calendar-export.zip", fromZip.pickedName)
        assertEquals(listOf("you@gmail.com.ics", "Family_abc@group.calendar.google.com.ics"), fromZip.calendars.map { it.name })
        assertEquals("BEGIN:VCALENDAR\nX-WR-CALNAME:Family\nEND:VCALENDAR", fromZip.calendars[1].text)
        assertEquals(listOf("team.ics"), fromPlainFile.calendars.map { it.name })
    }
}
