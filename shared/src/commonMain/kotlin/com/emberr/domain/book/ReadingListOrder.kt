// Decides which books a reading list view shows, and in what order.
package com.emberr.domain.book

import com.emberr.domain.database.todayInThisTimeZone
import com.emberr.domain.model.BookBlock
import com.emberr.domain.model.ReadingListSortKey
import com.emberr.domain.model.ReadingListViewSettings
import com.emberr.domain.model.starsTextOf
import com.emberr.domain.movie.compareByValue
import com.emberr.domain.movie.containsAll
import com.emberr.domain.movie.isUsable
import com.emberr.domain.movie.searchWordsOf
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

/** Returns the books that pass the view's filters and the search, in the view's order. */
fun List<BookBlock>.shownIn(
    view: ReadingListViewSettings,
    searchText: String = "",
    today: LocalDate = todayInThisTimeZone(),
    timeZone: TimeZone = TimeZone.currentSystemDefault()
): List<BookBlock> {
    val searchWords = searchWordsOf(searchText)
    val usableFilters = view.filters.filter { it.values.isUsable() }
    val matchingBooks = filter { book ->
        book.details != null &&
            usableFilters.all { filter -> book.passes(filter, today, timeZone) } &&
            (searchWords.isEmpty() || book.searchableText().containsAll(searchWords))
    }
    val byChosenKey = compareByChosenKey(view.sortKey, view.sortsDescending)
    return matchingBooks.sortedWith(byChosenKey.thenBy { it.details?.title?.lowercase().orEmpty() })
}

/** Joins everything about a book that a search looks through. */
private fun BookBlock.searchableText(): String {
    val details = details ?: return ""
    val facts = listOfNotNull(
        details.title,
        details.firstPublishYear?.toString(),
        details.description,
        ratingHalfStars?.let(::starsTextOf),
        readingStatus.label
    )
    return (facts + details.authors + details.genres).joinToString(" ").lowercase()
}

/** Orders books by the view's sort key. */
private fun compareByChosenKey(sortKey: ReadingListSortKey, sortsDescending: Boolean): Comparator<BookBlock> {
    val valueOf: (BookBlock) -> Comparable<*>? = when (sortKey) {
        ReadingListSortKey.STATUS -> { book -> book.readingStatus.ordinal }
        ReadingListSortKey.YOUR_RATING -> { book -> book.ratingHalfStars }
        ReadingListSortKey.YEAR -> { book -> book.details?.firstPublishYear }
        ReadingListSortKey.PAGES -> { book -> book.details?.pageCount }
        ReadingListSortKey.DATE_ADDED -> { book -> book.addedAt }
        ReadingListSortKey.AUTHOR -> { book -> book.details?.authors?.firstOrNull()?.lowercase() }
        ReadingListSortKey.TITLE -> { book -> book.details?.title?.lowercase() }
    }
    return compareByValue(sortsDescending, valueOf)
}
