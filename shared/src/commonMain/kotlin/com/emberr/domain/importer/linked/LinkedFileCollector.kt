// Collects the notes and attachments that uploaded files link to, one level deep.
package com.emberr.domain.importer.linked

import com.emberr.domain.importer.ImportFile

/** The attachments found for some files, and the names of linked files that weren't found. */
class FoundAttachments(val files: List<ImportFile>, val missingNames: List<String>)

/** Finds the linked notes and attachments of the picked files, reading each link from where the file sits in the searched folder. */
class LinkedFileCollector(private val finder: LinkedFileFinder, pickedFiles: List<ScannedFile>) {

    val placedFiles: List<ScannedFile> = pickedFiles.map { pickedFile ->
        ScannedFile(PlacedImportFile(finder.pathOf(pickedFile.file), pickedFile.file), pickedFile.links)
    }

    /** Returns the notes and canvases the picked files link to directly, without the picked files themselves. */
    suspend fun findLinkedNotes(): List<ImportFile> {
        val pickedPaths = placedFiles.map { placedFile -> placedFile.file.relativePath }
        val linkedNotes = mutableListOf<ImportFile>()
        for (placedFile in placedFiles) {
            for (link in placedFile.links.noteLinks) {
                val note = finder.noteFor(placedFile.file.relativePath, link)
                if (note != null && note.relativePath !in pickedPaths) linkedNotes += note
            }
        }
        return linkedNotes.distinctBy { note -> note.relativePath }
    }

    /** Returns the attachments of the picked files and these linked notes; a link that leads to a note isn't counted as missing. */
    suspend fun findAttachments(linkedNotes: List<ImportFile>): FoundAttachments {
        val attachments = mutableListOf<ImportFile>()
        val missingNames = mutableListOf<String>()
        for (scannedFile in placedFiles + LinkScanner.scan(linkedNotes)) {
            val notePath = scannedFile.file.relativePath
            for (link in scannedFile.links.attachmentLinks) {
                val attachment = finder.attachmentFor(notePath, link)
                if (attachment != null) {
                    attachments += attachment
                } else if (finder.noteFor(notePath, link) == null) {
                    missingNames += link.substringAfterLast('/')
                }
            }
        }
        return FoundAttachments(attachments.distinctBy { attachment -> attachment.relativePath }, missingNames.distinct())
    }
}

/** A picked file imported under its path in the searched folder. */
private class PlacedImportFile(override val relativePath: String, file: ImportFile) : ImportFile by file
