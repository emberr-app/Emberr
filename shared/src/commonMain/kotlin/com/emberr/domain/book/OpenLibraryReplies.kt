// Reads Open Library's replies into the app's own book details.
package com.emberr.domain.book

import com.emberr.domain.model.BookAuthor
import com.emberr.domain.model.BookDetails
import com.emberr.domain.model.BookSearchResult
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

private const val WORK_KEY_PREFIX = "/works/"
private const val COVER_ADDRESS = "https://covers.openlibrary.org/b/id"
private const val AUTHOR_PHOTO_ADDRESS = "https://covers.openlibrary.org/a/id"
private const val LARGE_COVER = "L"
private const val MEDIUM_COVER = "M"
private val fourDigitYear = Regex("\\b\\d{4}\\b")

/** Turns reply texts into book search results, descriptions and authors. */
internal object OpenLibraryReplyReader {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    /** Reads the found books in the order Open Library sent them, skipping any without an id or title. */
    fun searchResultsFrom(replyText: String): List<BookSearchResult> =
        readableBooksIn(json.decodeFromString<OpenLibrarySearchReply>(replyText).docs)

    /** Reads the books of one series, leaving out books of another series with the same name. */
    fun seriesBooksFrom(replyText: String, openLibraryId: String): List<BookSearchResult> {
        val books = json.decodeFromString<OpenLibrarySearchReply>(replyText).docs
        val seriesId = books.firstOrNull { it.key == WORK_KEY_PREFIX + openLibraryId }?.seriesIds?.firstOrNull()
        val booksInSeries = if (seriesId == null) books else books.filter { seriesId in it.seriesIds }
        return readableBooksIn(booksInSeries)
    }

    /** Reads the ids of this week's popular books, most popular first. */
    fun trendingBookIdsFrom(replyText: String): List<String> =
        readableBooksIn(json.decodeFromString<OpenLibraryTrendingReply>(replyText).works).map { it.details.openLibraryId }

    /** Turns the books that have an id and a title into search results. */
    private fun readableBooksIn(books: List<OpenLibraryBook>): List<BookSearchResult> =
        books
            .filter { book -> book.key.startsWith(WORK_KEY_PREFIX) && book.title.isNotBlank() }
            .map(::searchResultFrom)

    /** Reads the description from a book's page as plain text. */
    fun descriptionFrom(replyText: String): String =
        plainBookDescription(textIn(json.decodeFromString<OpenLibraryWork>(replyText).description))

    /** Reads an author's page. */
    fun authorFrom(replyText: String): BookAuthor {
        val author = json.decodeFromString<OpenLibraryAuthor>(replyText)
        return BookAuthor(
            name = author.name.trim(),
            biography = plainBookDescription(textIn(author.bio)),
            birthYear = yearIn(author.birthDate),
            deathYear = yearIn(author.deathDate),
            photoUrl = author.photos.firstOrNull { it > 0 }?.let { photoId -> "$AUTHOR_PHOTO_ADDRESS/$photoId-$MEDIUM_COVER.jpg?default=false" }
        )
    }

    /** Finds the year in a date written in any form, such as "8 October 1920". */
    private fun yearIn(date: String): Int? = fourDigitYear.find(date)?.value?.toInt()

    /** Fills in the details that a search reply holds. */
    private fun searchResultFrom(book: OpenLibraryBook): BookSearchResult =
        BookSearchResult(
            details = BookDetails(
                openLibraryId = book.key.removePrefix(WORK_KEY_PREFIX),
                title = book.title.trim(),
                authors = book.authorNames.filter { it.isNotBlank() }.distinct(),
                firstPublishYear = book.firstPublishYear,
                pageCount = pageCountOrNull(book),
                genres = bookGenresFrom(book.subjects),
                openLibraryRating = ratingOrNull(book),
                coverUrl = coverUrlOrNull(book.coverId, LARGE_COVER),
                subtitle = book.subtitle.trim(),
                seriesName = book.seriesNames.firstOrNull()?.ifBlank { null },
                seriesNumber = book.seriesNumbers.firstOrNull()?.ifBlank { null },
                openLibraryRatingCount = book.ratingCount,
                mainAuthorId = book.authorIds.firstOrNull()
            ),
            smallCoverUrl = coverUrlOrNull(book.coverId, MEDIUM_COVER)
        )

    /** Returns the number of pages, or null when Open Library sends none or zero. */
    private fun pageCountOrNull(book: OpenLibraryBook): Int? =
        if (book.pageCount != null && book.pageCount > 0) book.pageCount else null

    /** Returns the average rating, or null when nobody rated the book. */
    private fun ratingOrNull(book: OpenLibraryBook): Double? =
        if (book.ratingCount > 0) book.averageRating else null

    /** Builds a cover address that answers "not found" for a missing cover instead of sending an empty picture. */
    private fun coverUrlOrNull(coverId: Long?, size: String): String? {
        if (coverId == null || coverId <= 0) return null
        return "$COVER_ADDRESS/$coverId-$size.jpg?default=false"
    }

    /** Finds the text in either of the two shapes a description comes in. */
    private fun textIn(description: JsonElement?): String = when (description) {
        is JsonPrimitive -> description.contentOrNull.orEmpty()
        is JsonObject -> (description["value"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        else -> ""
    }
}
