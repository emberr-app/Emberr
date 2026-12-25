// Checks which linked notes and attachments an uploaded note brings along.
package com.emberr.domain.importer.linked

import com.emberr.domain.importer.ImportFile
import kotlinx.coroutines.test.runTest
import okio.Buffer
import okio.Source
import kotlin.test.Test
import kotlin.test.assertEquals

/** Tests which files the collector finds and which links the scanner counts as attachments. */
class LinkedFileCollectorTest {

    /** A file held in memory. */
    private class MemoryFile(override val relativePath: String, private val text: String = "") : ImportFile {
        override val sizeBytes: Long = text.length.toLong()
        override val lastModifiedAt: Long? = null

        /** Returns the text as bytes. */
        override suspend fun readBytes(): ByteArray = text.encodeToByteArray()

        /** Opens the text. */
        override fun openSource(): Source = Buffer().writeUtf8(text)
    }

    /** Returns the paths of the files in alphabetical order. */
    private fun pathsOf(files: List<ImportFile>): List<String> = files.map { it.relativePath }.sorted()

    /** Checks that linked notes come from one level only, and that each note's pictures are read from its own folder. */
    @Test
    fun directlyLinkedNotesAndTheirAttachmentsAreFound() = runTest {
        val tripText = "See [[Packing]] and [hotels](Stays/Hotels.md)\n\n![](map.png)"
        val folderFiles = listOf(
            MemoryFile("Vault/Travel/Trip.md", tripText),
            MemoryFile("Vault/Travel/map.png"),
            MemoryFile("Vault/Travel/Stays/Hotels.md", "![](map.png)\n\n[[Budget]]"),
            MemoryFile("Vault/Travel/Stays/map.png"),
            MemoryFile("Vault/Lists/Packing.md", "Back to [[Trip]]"),
            MemoryFile("Vault/Budget.md")
        )
        val collector = LinkedFileCollector(
            finder = ListedFileFinder(folderFiles, topFolder = "Vault"),
            pickedFiles = LinkScanner.scan(listOf(MemoryFile("Trip.md", tripText)))
        )

        val linkedNotes = collector.findLinkedNotes()
        val attachments = collector.findAttachments(linkedNotes)

        assertEquals(listOf("Vault/Travel/Trip.md"), pathsOf(collector.placedFiles.map { it.file }))
        assertEquals(listOf("Vault/Lists/Packing.md", "Vault/Travel/Stays/Hotels.md"), pathsOf(linkedNotes))
        assertEquals(listOf("Vault/Travel/Stays/map.png", "Vault/Travel/map.png"), pathsOf(attachments.files))
        assertEquals(emptyList(), attachments.missingNames)
    }

    /** Checks that the folder question isn't asked when a link that looks like a file, such as "Node.js", leads to a picked note. */
    @Test
    fun aLinkToAPickedNoteNamedLikeAFileAsksNothing() = runTest {
        val gatherer = LinkedFilesGatherer(nearbyFileReader = null, importFolderReader = null)
        val pickedFiles = listOf(MemoryFile("Trip.md", "See [[Node.js]]"), MemoryFile("Node.js.md"))

        val filesToImport = gatherer.gather(pickedPaths = emptyList(), pickedFiles = pickedFiles) { question ->
            error("No question was expected, but got $question")
        }

        assertEquals(listOf("Node.js.md", "Trip.md"), pathsOf(filesToImport.pickedFiles))
    }

    /** Checks that files of any format count as attachments, while web addresses and links to notes do not. */
    @Test
    fun filesOfEveryFormatAreAttachmentsButNotesAndWebAddressesAreNot() = runTest {
        val note = MemoryFile(
            relativePath = "Trip.md",
            text = "![map](images/my%20map.png)\n\n![[poster.psd]]\n\n[Book](files/guide.epub)\n\n[[archive.7z]]\n\n" +
                "[[Plan v1.2]]\n\n[[Mr. Smith]]\n\n[Packing](Packing.md) and [Site](https://example.com/photo.png)"
        )

        assertEquals(
            setOf("images/my map.png", "poster.psd", "files/guide.epub", "archive.7z"),
            LinkScanner.scan(listOf(note)).single().links.attachmentLinks
        )
    }
}
