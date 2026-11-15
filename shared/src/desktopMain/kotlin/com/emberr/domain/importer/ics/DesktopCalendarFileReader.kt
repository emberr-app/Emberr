package com.emberr.domain.importer.ics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class DesktopCalendarFileReader : CalendarFileReader {

    override suspend fun readCalendarFiles(location: String): PickedCalendarFiles = withContext(Dispatchers.IO) {
        val file = File(location)
        if (file.length() > LARGEST_CALENDAR_FILE_BYTES) throw CalendarFileTooLargeException()
        pickedCalendarFilesOf(file.name, file.readBytes())
    }
}
