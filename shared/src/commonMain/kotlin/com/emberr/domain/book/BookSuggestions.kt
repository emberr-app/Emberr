// Picks which other books to suggest beside a book.
package com.emberr.domain.book

import com.emberr.domain.model.BookDetails
import com.emberr.domain.model.BookSearchResult

private const val FEWEST_RATINGS_TO_SUGGEST = 3
private const val MOST_BOOKS_BY_AUTHOR = 12

/** Returns the other books of the series in reading order, with only the most rated book for each number and no box sets such as "1-7". */
fun List<BookSearchResult>.otherBooksInSeriesOf(book: BookDetails): List<BookSearchResult> =
    filter { it.details.openLibraryId != book.openLibraryId }
        .filter { it.numberInSeries() != null && it.numberInSeries() != book.seriesNumber?.toDoubleOrNull() }
        .sortedByDescending { it.details.openLibraryRatingCount }
        .distinctBy { it.numberInSeries() }
        .sortedBy { it.numberInSeries() }

/** Returns the book's place in its series, or null when it has none or covers several books. */
private fun BookSearchResult.numberInSeries(): Double? = details.seriesNumber?.toDoubleOrNull()

/** Returns the author's well-known books outside this book's series; workbooks and copies rarely have a cover and ratings. */
fun List<BookSearchResult>.otherBooksByAuthorOf(book: BookDetails): List<BookSearchResult> =
    filter { suggestion ->
        val details = suggestion.details
        val isInSameSeries = book.seriesName != null && details.seriesName == book.seriesName
        val isWellKnown = details.coverUrl != null && details.openLibraryRatingCount >= FEWEST_RATINGS_TO_SUGGEST
        isWellKnown && !isInSameSeries && !details.title.equals(book.title, ignoreCase = true)
    }.distinctBy { it.details.title.lowercase() }.take(MOST_BOOKS_BY_AUTHOR)
