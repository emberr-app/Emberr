// The watchlist filters: which conditions each field has, and which titles pass.
package com.emberr.domain.movie

import com.emberr.domain.model.MovieBlock
import com.emberr.domain.model.MovieKind
import com.emberr.domain.model.WatchlistFilter
import com.emberr.domain.model.WatchlistFilterCondition
import com.emberr.domain.model.WatchlistFilterField
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

internal val StillAiringShowStatuses = setOf("Returning Series", "In Production", "Planned", "Pilot")
private val EndedShowStatuses = setOf("Ended", "Canceled")

/** The conditions a field can be filtered by; the first is the one a new filter starts with. */
val WatchlistFilterField.conditions: List<WatchlistFilterCondition>
    get() = when (this) {
        WatchlistFilterField.TYPE -> listOf(WatchlistFilterCondition.IS)
        WatchlistFilterField.STATUS -> listOf(WatchlistFilterCondition.IS_ANY_OF)
        WatchlistFilterField.GENRE -> listOf(WatchlistFilterCondition.HAS_ANY_OF, WatchlistFilterCondition.HAS_NONE_OF)
        WatchlistFilterField.RELEASE_DATE -> listOf(
            WatchlistFilterCondition.BEFORE,
            WatchlistFilterCondition.ON_OR_AFTER,
            WatchlistFilterCondition.BETWEEN,
            WatchlistFilterCondition.WITHIN_PAST_YEARS
        )
        WatchlistFilterField.DATE_ADDED -> listOf(
            WatchlistFilterCondition.BEFORE,
            WatchlistFilterCondition.AFTER,
            WatchlistFilterCondition.WITHIN_PAST_DAYS
        )
        WatchlistFilterField.YOUR_RATING -> listOf(
            WatchlistFilterCondition.AT_LEAST,
            WatchlistFilterCondition.AT_MOST,
            WatchlistFilterCondition.NOT_RATED_YET
        )
        WatchlistFilterField.TMDB_RATING -> listOf(WatchlistFilterCondition.AT_LEAST, WatchlistFilterCondition.AT_MOST)
        WatchlistFilterField.RUNTIME -> listOf(WatchlistFilterCondition.SHORTER_THAN, WatchlistFilterCondition.LONGER_THAN)
        WatchlistFilterField.SHOW_STATUS -> listOf(WatchlistFilterCondition.STILL_AIRING, WatchlistFilterCondition.ENDED)
    }

/** Creates an empty filter that starts with the field's first condition. */
fun newWatchlistFilter(id: String, field: WatchlistFilterField): WatchlistFilter {
    val firstCondition = field.conditions.first()
    return WatchlistFilter(id = id, field = field, condition = firstCondition).changedWith { it.withCondition(firstCondition) }
}

/** The filter without its field, as the shared filter rules use it. */
internal val WatchlistFilter.values: TitleFilterValues
    get() = TitleFilterValues(condition = condition, picks = picks, date = date, endDate = endDate, number = number)

/** Changes what the filter compares with. */
internal fun WatchlistFilter.changedWith(change: (TitleFilterValues) -> TitleFilterValues): WatchlistFilter {
    val changed = change(values)
    return copy(condition = changed.condition, picks = changed.picks, date = changed.date, endDate = changed.endDate, number = changed.number)
}

/** Lists the genres of the titles, once each and in alphabetical order. */
fun List<MovieBlock>.genreChoices(): List<String> =
    mapNotNull { it.details }
        .flatMap { it.genres }
        .filter { it.isNotBlank() }
        .distinct()
        .sortedBy { it.lowercase() }

/** Returns true when the title matches one filter. */
internal fun MovieBlock.passes(filter: WatchlistFilter, today: LocalDate, timeZone: TimeZone): Boolean {
    val details = details ?: return false
    val values = filter.values
    return when (filter.field) {
        WatchlistFilterField.TYPE -> details.kind.name in filter.picks
        WatchlistFilterField.STATUS -> watchStatus.name in filter.picks
        WatchlistFilterField.GENRE -> details.genres.matchesPicksOf(values)
        WatchlistFilterField.RELEASE_DATE -> details.releaseDate.matchesDateOf(values, today)
        WatchlistFilterField.DATE_ADDED -> dayOf(addedAt, timeZone).matchesDateOf(values, today)
        WatchlistFilterField.YOUR_RATING -> ratingHalfStars.matchesRatingOf(values)
        WatchlistFilterField.TMDB_RATING -> details.tmdbRating.matchesNumberOf(values)
        WatchlistFilterField.RUNTIME -> details.runtimeMinutes?.toDouble().matchesNumberOf(values)
        WatchlistFilterField.SHOW_STATUS -> details.kind == MovieKind.SHOW && when (filter.condition) {
            WatchlistFilterCondition.STILL_AIRING -> details.productionStatus in StillAiringShowStatuses
            WatchlistFilterCondition.ENDED -> details.productionStatus in EndedShowStatuses
            else -> true
        }
    }
}
