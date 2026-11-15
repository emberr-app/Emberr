package com.emberr.domain.importer.ics

import com.emberr.domain.importer.TextFileDecoder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

private const val READ_BUFFER_BYTES = 64 * 1024
private const val CALENDAR_FILE_EXTENSION = ".ics"
private const val MAC_ZIP_EXTRAS_FOLDER = "__MACOSX"
private val zipFileStart = byteArrayOf(0x50, 0x4B, 0x03, 0x04)

internal fun readCalendarBytes(input: InputStream): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(READ_BUFFER_BYTES)
    while (true) {
        val readCount = input.read(buffer)
        if (readCount < 0) break
        output.write(buffer, 0, readCount)
        if (output.size() > LARGEST_CALENDAR_FILE_BYTES) throw CalendarFileTooLargeException()
    }
    return output.toByteArray()
}

internal fun pickedCalendarFilesOf(pickedName: String, bytes: ByteArray): PickedCalendarFiles {
    val isZip = bytes.size >= zipFileStart.size && zipFileStart.indices.all { index -> bytes[index] == zipFileStart[index] }
    if (!isZip) return PickedCalendarFiles(pickedName, listOf(PickedCalendarFile(pickedName, TextFileDecoder.decode(bytes))))

    val calendars = mutableListOf<PickedCalendarFile>()
    ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
        while (true) {
            val entry = zip.nextEntry ?: break
            val pathParts = entry.name.replace('\\', '/').split('/')
            val fileName = pathParts.last()
            val isCalendarFile = !entry.isDirectory &&
                fileName.endsWith(CALENDAR_FILE_EXTENSION, ignoreCase = true) &&
                pathParts.none { part -> part == MAC_ZIP_EXTRAS_FOLDER || part.startsWith('.') }
            if (isCalendarFile) calendars += PickedCalendarFile(fileName, TextFileDecoder.decode(readCalendarBytes(zip)))
        }
    }
    return PickedCalendarFiles(pickedName, calendars)
}
