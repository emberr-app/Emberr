// Checks which books the year and author filters let through, and where books without a value are sorted.
package com.emberr.domain.book

import com.emberr.domain.model.BookBlock
import com.emberr.domain.model.BookDetails
import com.emberr.domain.model.ReadingListFilter
import com.emberr.domain.model.ReadingListFilterField
import com.emberr.domain.model.ReadingListSortKey
import com.emberr.domain.model.ReadingListViewSettings
import com.emberr.domain.model.WatchlistFilterCondition
import com.emberr.domain.model.WatchlistView
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals

/** Tests the rules that only a reading list has. */
class ReadingListFilterTest {

    /** Creates a book named after its id. */
    private fun book(id: String, authors: List<String> = emptyList(), year: Int? = null) =
        BookBlock(id = id, details = BookDetails(openLibraryId = id, title = id, authors = authors, firstPublishYear = year))

    /** Returns the ids of the books a view shows, in order. */
    private fun List<BookBlock>.idsShownIn(view: ReadingListViewSettings): List<String> =
        shownIn(view, today = LocalDate(2026, 12, 28), timeZone = TimeZone.UTC).map { it.id }

    private val listView = ReadingListViewSettings(id = "view", name = "List", layout = WatchlistView.LIST)

    /** A year range includes its first and last year, and leaves out books without a year. */
    @Test
    fun yearRangeIncludesBothEnds() {
        val books = listOf(book("a-1959", year = 1959), book("b-1960", year = 1960), book("c-1969", year = 1969), book("d-1970", year = 1970), book("e-none"))
        val sixties = ReadingListFilter(
            id = "year",
            field = ReadingListFilterField.YEAR,
            condition = WatchlistFilterCondition.BETWEEN,
            date = LocalDate(1960, 1, 1),
            endDate = LocalDate(1969, 12, 31)
        )

        assertEquals(listOf("b-1960", "c-1969"), books.idsShownIn(listView.copy(filters = listOf(sixties))))
    }

    /** Any of a book's authors matches the filter, and a book without an author is sorted last in both directions. */
    @Test
    fun authorsAreFilteredAndSorted() {
        val books = listOf(
            book("no-author"),
            book("good-omens", authors = listOf("Terry Pratchett", "Neil Gaiman")),
            book("dune", authors = listOf("Frank Herbert"))
        )
        val byGaiman = ReadingListFilter(
            id = "author",
            field = ReadingListFilterField.AUTHOR,
            condition = WatchlistFilterCondition.HAS_ANY_OF,
            picks = listOf("Neil Gaiman")
        )
        val sortedByAuthor = listView.copy(sortKey = ReadingListSortKey.AUTHOR)

        assertEquals(listOf("good-omens"), books.idsShownIn(listView.copy(filters = listOf(byGaiman))))
        assertEquals(listOf("dune", "good-omens", "no-author"), books.idsShownIn(sortedByAuthor))
        assertEquals(listOf("good-omens", "dune", "no-author"), books.idsShownIn(sortedByAuthor.copy(sortsDescending = true)))
    }
}
