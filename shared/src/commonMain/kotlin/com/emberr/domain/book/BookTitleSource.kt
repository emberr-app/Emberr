// Describes where book information comes from.
package com.emberr.domain.book

import com.emberr.domain.model.BookAuthor
import com.emberr.domain.model.BookDetails
import com.emberr.domain.model.BookSearchResult

/** Finds books, their descriptions and their authors on the web. */
interface BookTitleSource {
    /** Finds books by title, author or ISBN, or this week's popular books for an empty query; everything but the description and the author's page is filled in. */
    suspend fun search(query: String): List<BookSearchResult>

    /** Loads a book's description as plain text, or an empty text when it has none. */
    suspend fun loadDescription(openLibraryId: String): String

    /** Loads what a search would say about this one book, or null when it is no longer listed. */
    suspend fun findBook(openLibraryId: String): BookDetails?

    /** Loads the books of the series that the given book is in, with the given book among them. */
    suspend fun loadSeriesBooks(seriesName: String, openLibraryId: String): List<BookSearchResult>

    /** Loads an author's books, starting with the ones most people keep on their lists. */
    suspend fun loadBooksByAuthor(authorId: String): List<BookSearchResult>

    /** Loads an author's name, life years, biography and photo address. */
    suspend fun loadAuthor(authorId: String): BookAuthor
}
