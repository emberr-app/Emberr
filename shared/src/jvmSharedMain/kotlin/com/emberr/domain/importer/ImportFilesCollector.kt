// Gathers picked files and the contents of picked .zip files for an import.
package com.emberr.domain.importer

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.Source
import okio.source
import java.io.File
import java.io.IOException
import java.nio.charset.Charset
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

private const val OLD_ZIP_NAME_CHARSET = "IBM437"

/** Collects files for one import and keeps picked .zip files open until the import is closed. */
class ImportFilesCollector {

    private val files = mutableListOf<ImportFile>()
    private val skippedNames = mutableListOf<String>()
    private val openZipFiles = mutableListOf<ZipFile>()

    /** Adds a note, canvas or the contents of a .zip, or lists the file as skipped. */
    fun addPickedFile(displayName: String, file: File) {
        when {
            ImportPaths.isUnsupportedObsidianFile(displayName) -> skippedNames += displayName
            ImportPaths.isZipFile(displayName) -> addZipFile(displayName, file)
            ImportPaths.isNoteFile(displayName) -> files += LocalImportFile(unusedPathFor(displayName), file)
            else -> skippedNames += displayName
        }
    }

    /** Returns the name, or the name with a number when an earlier file has it, such as "Notes (2).md". */
    private fun unusedPathFor(displayName: String): String {
        val usedPaths = files.map { file -> file.relativePath }
        val nameWithoutExtension = displayName.substringBeforeLast('.')
        val extension = displayName.substringAfterLast('.')
        var path = displayName
        var number = 2
        while (path in usedPaths) {
            path = "$nameWithoutExtension ($number).$extension"
            number++
        }
        return path
    }

    /** Lists a file that can't be imported. */
    fun skip(displayName: String) {
        skippedNames += displayName
    }

    /** Returns everything collected; closing it closes the .zip files and runs cleanUp. */
    fun finish(pickedNames: List<String>, cleanUp: () -> Unit = {}): PickedImportFiles {
        val zipFilesToClose = openZipFiles.toList()
        return PickedImportFiles(
            pickedNames = pickedNames,
            files = files.toList(),
            skippedNames = skippedNames.toList()
        ) {
            zipFilesToClose.forEach(::closeQuietly)
            cleanUp()
        }
    }

    /** Adds the files inside the .zip, leaving out hidden, unsupported and unsafe entries. */
    private fun addZipFile(displayName: String, file: File) {
        val openedZip = openZipFile(file)
        if (openedZip == null) {
            skippedNames += displayName
            return
        }
        openZipFiles += openedZip.zipFile

        for (entry in openedZip.entries) {
            if (ImportPaths.isIgnoredEntry(entry.name)) continue
            val relativePath = ImportPaths.safeRelativePath(entry.name)
            if (relativePath == null) {
                skippedNames += entry.name
                continue
            }
            if (ImportPaths.isUnsupportedObsidianFile(relativePath)) {
                skippedNames += relativePath
                continue
            }
            files += ZipEntryImportFile(relativePath, openedZip.zipFile, entry)
        }
    }

    /** Opens the .zip, trying the name encoding of old archives when UTF-8 fails. */
    private fun openZipFile(file: File): OpenedZipFile? =
        openZipFile(file, Charsets.UTF_8) ?: oldZipNameCharset()?.let { charset -> openZipFile(file, charset) }

    /** Opens the .zip with one name encoding, or returns null when it can't be read that way. */
    private fun openZipFile(file: File, nameCharset: Charset): OpenedZipFile? {
        val zipFile = try {
            ZipFile(file, nameCharset)
        } catch (_: IOException) {
            return null
        }
        return try {
            OpenedZipFile(zipFile, zipFile.entries().toList())
        } catch (_: IllegalArgumentException) {
            closeQuietly(zipFile)
            null
        }
    }

    /** Returns the encoding of old .zip file names, or null where the system doesn't have it. */
    private fun oldZipNameCharset(): Charset? =
        try {
            Charset.forName(OLD_ZIP_NAME_CHARSET)
        } catch (_: IllegalArgumentException) {
            null
        }

    /** Closes the .zip and ignores a failure, since nothing more is read from it. */
    private fun closeQuietly(zipFile: ZipFile) {
        try {
            zipFile.close()
        } catch (_: IOException) {
        }
    }
}

/** An open .zip with the list of files inside it. */
private class OpenedZipFile(val zipFile: ZipFile, val entries: List<ZipEntry>)

/** A file on disk, imported under the given path. */
internal class LocalImportFile(
    override val relativePath: String,
    private val file: File
) : ImportFile {
    override val sizeBytes: Long get() = file.length()

    override val lastModifiedAt: Long? get() = file.lastModified().takeIf { it > 0 }

    /** Reads the whole file off the main thread. */
    override suspend fun readBytes(): ByteArray = withContext(Dispatchers.IO) { file.readBytes() }

    /** Opens the file for reading piece by piece. */
    override fun openSource(): Source = file.source()
}

/** A file inside an open .zip. */
private class ZipEntryImportFile(
    override val relativePath: String,
    private val zipFile: ZipFile,
    private val entry: ZipEntry
) : ImportFile {
    override val isFromZip: Boolean get() = true

    override val sizeBytes: Long get() = entry.size.coerceAtLeast(0)

    override val lastModifiedAt: Long? get() = entry.time.takeIf { it > 0 }

    /** Reads the whole file off the main thread. */
    override suspend fun readBytes(): ByteArray = withContext(Dispatchers.IO) {
        zipFile.getInputStream(entry).use { stream -> stream.readBytes() }
    }

    /** Opens the file for reading piece by piece. */
    override fun openSource(): Source = zipFile.getInputStream(entry).source()
}
