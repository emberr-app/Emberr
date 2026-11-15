package com.emberr.domain.importer.ics

import android.content.Context
import android.net.Uri
import com.emberr.domain.importer.displayNameOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

class AndroidCalendarFileReader(private val context: Context) : CalendarFileReader {

    override suspend fun readCalendarFiles(location: String): PickedCalendarFiles = withContext(Dispatchers.IO) {
        val uri = Uri.parse(location)
        val bytes = context.contentResolver.openInputStream(uri)?.use(::readCalendarBytes)
            ?: throw IOException("Could not open $location")
        pickedCalendarFilesOf(displayNameOf(context, uri), bytes)
    }
}
