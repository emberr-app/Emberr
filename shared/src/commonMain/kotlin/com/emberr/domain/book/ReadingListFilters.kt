// The reading list filters: which conditions each field has, and which books pass.
package com.emberr.domain.book

import com.emberr.domain.model.BookBlock
import com.emberr.domain.model.ReadingListFilter
import com.emberr.domain.model.ReadingListFilterField
import com.emberr.domain.model.WatchlistFilterCondition
import com.emberr.domain.movie.TitleFilterValues
import com.emberr.domain.movie.dayOf
import com.emberr.domain.movie.matchesDateOf
import com.emberr.domain.movie.matchesNumberOf
import com.emberr.domain.movie.matchesPicksOf
import com.emberr.domain.movie.matchesRatingOf
import com.emberr.domain.movie.withCondition
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

/** The conditions a field can be filtered by; the first is the one a new filter starts with. */
val ReadingListFilterField.conditions: List<WatchlistFilterCondition>
    get() = when (this) {
        ReadingListFilterField.STATUS -> listOf(WatchlistFilterCondition.IS_ANY_OF)
        ReadingListFilterField.GENRE,
        ReadingListFilterField.AUTHOR -> listOf(WatchlistFilterCondition.HAS_ANY_OF, WatchlistFilterCondition.HAS_NONE_OF)
        ReadingListFilterField.YEAR -> listOf(
            WatchlistFilterCondition.BEFORE,
            WatchlistFilterCondition.ON_OR_AFTER,
            WatchlistFilterCondition.BETWEEN
        )
        ReadingListFilterField.PAGES -> listOf(WatchlistFilterCondition.SHORTER_THAN, WatchlistFilterCondition.LONGER_THAN)
        ReadingListFilterField.YOUR_RATING -> listOf(
            WatchlistFilterCondition.AT_LEAST,
            WatchlistFilterCondition.AT_MOST,
            WatchlistFilterCondition.NOT_RATED_YET
        )
        ReadingListFilterField.DATE_ADDED -> listOf(
            WatchlistFilterCondition.BEFORE,
            WatchlistFilterCondition.AFTER,
            WatchlistFilterCondition.WITHIN_PAST_DAYS
        )
    }

/** Creates an empty filter that starts with the field's first condition. */
fun newReadingListFilter(id: String, field: ReadingListFilterField): ReadingListFilter {
    val firstCondition = field.conditions.first()
    return ReadingListFilter(id = id, field = field, condition = firstCondition).changedWith { it.withCondition(firstCondition) }
}

/** The filter without its field, as the shared filter rules use it. */
internal val ReadingListFilter.values: TitleFilterValues
    get() = TitleFilterValues(condition = condition, picks = picks, date = date, endDate = endDate, number = number)

/** Changes what the filter compares with. */
internal fun ReadingListFilter.changedWith(change: (TitleFilterValues) -> TitleFilterValues): ReadingListFilter {
    val changed = change(values)
    return copy(condition = changed.condition, picks = changed.picks, date = changed.date, endDate = changed.endDate, number = changed.number)
}

/** Lists the genres of the books, once each and in alphabetical order. */
fun List<BookBlock>.genreChoices(): List<String> = choicesFrom { it.details?.genres.orEmpty() }

/** Lists the authors of the books, once each and in alphabetical order. */
fun List<BookBlock>.authorChoices(): List<String> = choicesFrom { it.details?.authors.orEmpty() }

/** Collects the names of all books, once each and in alphabetical order. */
private fun List<BookBlock>.choicesFrom(namesOf: (BookBlock) -> List<String>): List<String> =
    flatMap(namesOf).distinct().sortedBy { it.lowercase() }

/** Returns true when the book matches one filter; a year counts as its first day. */
internal fun BookBlock.passes(filter: ReadingListFilter, today: LocalDate, timeZone: TimeZone): Boolean {
    val details = details ?: return false
    val values = filter.values
    return when (filter.field) {
        ReadingListFilterField.STATUS -> readingStatus.name in values.picks
        ReadingListFilterField.GENRE -> details.genres.matchesPicksOf(values)
        ReadingListFilterField.AUTHOR -> details.authors.matchesPicksOf(values)
        ReadingListFilterField.YEAR -> details.firstPublishYear?.let { year -> LocalDate(year, 1, 1) }.matchesDateOf(values, today)
        ReadingListFilterField.PAGES -> details.pageCount?.toDouble().matchesNumberOf(values)
        ReadingListFilterField.YOUR_RATING -> ratingHalfStars.matchesRatingOf(values)
        ReadingListFilterField.DATE_ADDED -> dayOf(addedAt, timeZone).matchesDateOf(values, today)
    }
}
