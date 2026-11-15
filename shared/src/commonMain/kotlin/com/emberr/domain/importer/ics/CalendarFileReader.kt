package com.emberr.domain.importer.ics

const val LARGEST_CALENDAR_FILE_BYTES = 20L * 1024 * 1024

class PickedCalendarFile(
    val name: String,
    val text: String
)

class PickedCalendarFiles(
    val pickedName: String,
    val calendars: List<PickedCalendarFile>
)

class CalendarFileTooLargeException : Exception("The calendar file is larger than $LARGEST_CALENDAR_FILE_BYTES bytes")

interface CalendarFileReader {
    suspend fun readCalendarFiles(location: String): PickedCalendarFiles
}
