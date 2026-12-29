// Checks which books are suggested beside a book, and in what order.
package com.emberr.domain.book

import com.emberr.domain.model.BookDetails
import com.emberr.domain.model.BookSearchResult
import kotlin.test.Test
import kotlin.test.assertEquals

/** Tests the suggestions on small lists of made-up books. */
class BookSuggestionsTest {

    private val firstBook = BookDetails(openLibraryId = "first", title = "First", seriesName = "Saga", seriesNumber = "1")

    /** Creates a well-known book named after its id. */
    private fun suggestion(id: String, seriesName: String? = null, seriesNumber: String? = null, ratingCount: Int = 50) =
        BookSearchResult(
            BookDetails(
                openLibraryId = id,
                title = id,
                coverUrl = "https://example.com/$id.jpg",
                seriesName = seriesName,
                seriesNumber = seriesNumber,
                openLibraryRatingCount = ratingCount
            )
        )

    /** Book 10 comes after book 2, box sets are left out, and a graphic novel does not repeat the number of the novel. */
    @Test
    fun seriesBooksAreInReadingOrder() {
        val books = listOf(
            suggestion("ten", "Saga", "10"),
            suggestion("box-set", "Saga", "1-3"),
            suggestion("graphic-novel", "Saga", "2", ratingCount = 3),
            suggestion("between", "Saga", "2.5"),
            BookSearchResult(firstBook),
            suggestion("two", "Saga", "2")
        )

        assertEquals(listOf("two", "between", "ten"), books.otherBooksInSeriesOf(firstBook).map { it.details.openLibraryId })
    }

    /** Books of the same series and books hardly anyone rated are left out. */
    @Test
    fun authorBooksAreWellKnownAndOutsideTheSeries() {
        val books = listOf(suggestion("two", "Saga", "2"), suggestion("novel"), suggestion("workbook", ratingCount = 1), suggestion("other", "Other saga", "1"))

        assertEquals(listOf("novel", "other"), books.otherBooksByAuthorOf(firstBook).map { it.details.openLibraryId })
    }
}
