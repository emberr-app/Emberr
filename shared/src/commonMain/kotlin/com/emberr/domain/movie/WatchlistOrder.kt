// Decides which watchlist titles a view shows, and in what order.
package com.emberr.domain.movie

import com.emberr.domain.database.todayInThisTimeZone
import com.emberr.domain.model.MovieBlock
import com.emberr.domain.model.WatchlistSortKey
import com.emberr.domain.model.WatchlistViewSettings
import com.emberr.domain.model.starsTextOf
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.math.roundToInt

/** Returns the titles that pass the view's filters and the search, in the view's order. */
fun List<MovieBlock>.shownIn(
    view: WatchlistViewSettings,
    searchText: String = "",
    today: LocalDate = todayInThisTimeZone(),
    timeZone: TimeZone = TimeZone.currentSystemDefault()
): List<MovieBlock> {
    val searchWords = searchWordsOf(searchText)
    val usableFilters = view.filters.filter { it.values.isUsable() }
    val matchingTitles = filter { title ->
        title.details != null &&
            usableFilters.all { filter -> title.passes(filter, today, timeZone) } &&
            (searchWords.isEmpty() || title.searchableText().containsAll(searchWords))
    }
    val byChosenKey = compareByChosenKey(view.sortKey, view.sortsDescending)
    return matchingTitles.sortedWith(byChosenKey.thenBy { it.details?.title?.lowercase().orEmpty() })
}

/** Joins everything about a title that a search looks through. */
private fun MovieBlock.searchableText(): String {
    val details = details ?: return ""
    val ratingText = details.tmdbRating?.let { ((it * 10).roundToInt() / 10.0).toString() }
    return listOfNotNull(
        details.title,
        details.yearText,
        details.tagline,
        details.overview,
        details.kind.label,
        details.ageRating,
        details.language,
        ratingText,
        ratingHalfStars?.let(::starsTextOf),
        watchStatus.label
    ).plus(details.genres)
        .plus(details.creditNames)
        .plus(details.countries)
        .plus(details.cast.flatMap { member -> listOf(member.name, member.character) })
        .joinToString(" ")
        .lowercase()
}

/** Orders titles by the view's sort key. */
private fun compareByChosenKey(sortKey: WatchlistSortKey, sortsDescending: Boolean): Comparator<MovieBlock> {
    val valueOf: (MovieBlock) -> Comparable<*>? = when (sortKey) {
        WatchlistSortKey.STATUS -> { title -> title.watchStatus.ordinal }
        WatchlistSortKey.YOUR_RATING -> { title -> title.ratingHalfStars }
        WatchlistSortKey.TMDB_RATING -> { title -> title.details?.tmdbRating }
        WatchlistSortKey.YEAR -> { title -> title.details?.let { it.releaseDate?.year ?: it.yearText.take(4).toIntOrNull() } }
        WatchlistSortKey.DATE_ADDED -> { title -> title.addedAt }
        WatchlistSortKey.TITLE -> { title -> title.details?.title?.lowercase() }
    }
    return compareByValue(sortsDescending, valueOf)
}

/** Splits what was typed into lowercase words. */
internal fun searchWordsOf(searchText: String): List<String> =
    searchText.lowercase().split(' ').filter { it.isNotBlank() }

/** Returns true when the lowercase text has every word in it. */
internal fun String.containsAll(words: List<String>): Boolean = words.all { word -> word in this }

/** Orders titles by one value; titles without that value always come last. */
internal fun <T> compareByValue(sortsDescending: Boolean, valueOf: (T) -> Comparable<*>?): Comparator<T> {
    val withValuesFirst = compareBy<T> { valueOf(it) == null }
    val byValue = Comparator<T> { first, second -> compareValues(valueOf(first), valueOf(second)) }
    return withValuesFirst.then(if (sortsDescending) byValue.reversed() else byValue)
}
