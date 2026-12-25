// Finds the links to other files inside a note or canvas that is about to be imported.
package com.emberr.domain.importer.linked

import com.emberr.domain.importer.ImportFile
import com.emberr.domain.importer.ImportLinkResolver
import com.emberr.domain.importer.ImportPaths
import com.emberr.domain.importer.TextFileDecoder
import com.emberr.domain.importer.canvas.ObsidianCanvasConverter
import com.emberr.domain.importer.markdown.ImportedNoteConverter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val LONGEST_FILE_EXTENSION = 10

/** The links in one file: those that look like attachments, and all that may lead to another note. */
class FileLinks(val attachmentLinks: Set<String> = emptySet(), val noteLinks: Set<String> = emptySet())

/** A file together with the links found in it. */
class ScannedFile(val file: ImportFile, val links: FileLinks)

/** Reads links the same way the import does, by converting each file without saving it. */
object LinkScanner {

    /** Finds the links in each of the files. */
    suspend fun scan(files: List<ImportFile>): List<ScannedFile> = files.map { file -> ScannedFile(file, linksIn(file)) }

    /** Converts the file only to record its links; a file that can't be read has none, and the import itself reports it. */
    private suspend fun linksIn(file: ImportFile): FileLinks = withContext(Dispatchers.Default) {
        val recorder = LinkRecorder()
        try {
            val content = TextFileDecoder.decode(file.readBytes())
            if (ImportPaths.isCanvasFile(file.relativePath)) {
                ObsidianCanvasConverter.convert(content, recorder, noteTitlesById = emptyMap(), now = 0L)
                FileLinks(attachmentLinks = recorder.attachmentLinks.filter(ImportPaths::isImageFile).toSet())
            } else {
                ImportedNoteConverter.convert(file.relativePath, content, recorder, now = 0L)
                FileLinks(
                    attachmentLinks = recorder.attachmentLinks.filter(::isAttachmentLink).toSet(),
                    noteLinks = recorder.noteLinks
                )
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            FileLinks()
        }
    }

    /** Tells whether the link ends like a file name and isn't another note; the ".2" in a note called "Plan v1.2" doesn't count. */
    fun isAttachmentLink(link: String): Boolean {
        if (ImportPaths.isNoteFile(link)) return false
        val extension = link.substringAfterLast('/').substringAfterLast('.', missingDelimiterValue = "")
        return extension.length <= LONGEST_FILE_EXTENSION &&
            extension.all { character -> character.isLetterOrDigit() } &&
            extension.any { character -> character.isLetter() }
    }
}

/** Remembers every link it is asked for and finds none of them. */
private class LinkRecorder : ImportLinkResolver {
    val attachmentLinks = mutableSetOf<String>()
    val noteLinks = mutableSetOf<String>()

    /** Records the link as one that may lead to a note. */
    override fun noteIdFor(linkTarget: String): String? {
        noteLinks += linkTarget
        return null
    }

    /** Records the link as one that may lead to an attachment. */
    override fun attachmentPathFor(linkTarget: String): String? {
        attachmentLinks += linkTarget
        return null
    }
}
