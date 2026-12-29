// Checks that exporting a note writes out the books inside its reading list, with their covers.
package com.emberr.domain.book

import com.emberr.domain.model.BookBlock
import com.emberr.domain.model.BookDetails
import com.emberr.domain.model.NoteContent
import com.emberr.domain.model.ReadingListBlock
import com.emberr.domain.model.ReadingStatus
import com.emberr.domain.movie.withWatchlistsAndReadingListsExpanded
import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.util.export.ExportEngine
import com.emberr.domain.util.export.MarkdownAttachments
import kotlinx.coroutines.test.runTest
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals

/** Exports a note whose books live in the hidden note of a reading list. */
class ReadingListExportTest {

    private val piranesi = BookBlock(
        id = "piranesi",
        details = BookDetails(
            openLibraryId = "OL20893680W",
            title = "Piranesi",
            authors = listOf("Susanna Clarke"),
            firstPublishYear = 2020,
            coverFilePath = "/media/cover_piranesi.jpg"
        ),
        readingStatus = ReadingStatus.FINISHED,
        ratingHalfStars = 8
    )
    private val removedBook = piranesi.copy(id = "removed", isDeleted = true)
    private val emptyBook = BookBlock(id = "empty")

    /** Makes a repository that only knows the content of one hidden list note. */
    private fun repositoryHolding(listNoteId: String, content: NoteContent): NoteRepository =
        Proxy.newProxyInstance(NoteRepository::class.java.classLoader, arrayOf(NoteRepository::class.java)) { _, method, arguments ->
            check(method.name == "getNoteContent") { "This test does not expect NoteRepository.${method.name} to be called" }
            if (arguments.first() == listNoteId) content else null
        } as NoteRepository

    /** Removed books and blocks without a chosen book are left out. */
    @Test
    fun aReadingListIsExportedAsAHeadingWithItsBooksAndTheirCovers() = runTest {
        val repository = repositoryHolding("list-note", NoteContent(blocks = listOf(piranesi, removedBook, emptyBook)))
        val note = listOf(ReadingListBlock(id = "list", readingListNoteId = "list-note", title = "Winter reads"))

        val blocks = note.withWatchlistsAndReadingListsExpanded(repository)
        val attachments = MarkdownAttachments.collect(blocks)
        val markdown = ExportEngine.generateMarkdown(
            blocks = blocks,
            attachmentPathsByStoredName = attachments.associate { it.storedFileName to it.pathInExport }
        )

        assertEquals(
            "### Winter reads\n\n![](attachments/cover_piranesi.jpg)\n\n📖 Piranesi (2020) · Susanna Clarke · Finished · ★ 4",
            markdown
        )
    }
}
