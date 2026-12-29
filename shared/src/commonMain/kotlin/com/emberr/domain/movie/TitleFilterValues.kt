// The filled-in part of a list filter and how it decides, shared by watchlists and reading lists.
package com.emberr.domain.movie

import com.emberr.domain.model.HALF_STARS_PER_STAR
import com.emberr.domain.model.WatchlistFilterCondition
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

private const val STARTING_PAST_DAYS = 7.0
private const val STARTING_PAST_YEARS = 5.0

/** What a filter compares with; only the values its condition needs are filled in. */
data class TitleFilterValues(
    val condition: WatchlistFilterCondition,
    val picks: List<String> = emptyList(),
    val date: LocalDate? = null,
    val endDate: LocalDate? = null,
    val number: Double? = null
)

/** Switches to another condition, giving "within the past" a starting number. */
fun TitleFilterValues.withCondition(newCondition: WatchlistFilterCondition): TitleFilterValues {
    val startingNumber = when (newCondition) {
        WatchlistFilterCondition.WITHIN_PAST_DAYS -> STARTING_PAST_DAYS
        WatchlistFilterCondition.WITHIN_PAST_YEARS -> STARTING_PAST_YEARS
        else -> null
    }
    return copy(condition = newCondition, number = number ?: startingNumber)
}

/** Returns true once the values the condition needs are filled in. */
fun TitleFilterValues.isUsable(): Boolean = when (condition) {
    WatchlistFilterCondition.IS,
    WatchlistFilterCondition.IS_ANY_OF,
    WatchlistFilterCondition.HAS_ANY_OF,
    WatchlistFilterCondition.HAS_NONE_OF -> picks.isNotEmpty()
    WatchlistFilterCondition.BEFORE,
    WatchlistFilterCondition.AFTER,
    WatchlistFilterCondition.ON_OR_AFTER -> date != null
    WatchlistFilterCondition.BETWEEN -> date != null && endDate != null
    WatchlistFilterCondition.WITHIN_PAST_DAYS,
    WatchlistFilterCondition.WITHIN_PAST_YEARS,
    WatchlistFilterCondition.AT_LEAST,
    WatchlistFilterCondition.AT_MOST,
    WatchlistFilterCondition.SHORTER_THAN,
    WatchlistFilterCondition.LONGER_THAN -> number != null
    WatchlistFilterCondition.NOT_RATED_YET,
    WatchlistFilterCondition.STILL_AIRING,
    WatchlistFilterCondition.ENDED -> true
}

/** Returns the day a saved time falls on, or null when the time was never saved. */
internal fun dayOf(savedMillis: Long, timeZone: TimeZone): LocalDate? =
    if (savedMillis > 0L) Instant.fromEpochMilliseconds(savedMillis).toLocalDateTime(timeZone).date else null

/** Checks the user's rating, in half stars, against a rating filter. */
internal fun Int?.matchesRatingOf(filter: TitleFilterValues): Boolean =
    if (filter.condition == WatchlistFilterCondition.NOT_RATED_YET) {
        this == null
    } else {
        this?.let { halfStars -> halfStars.toDouble() / HALF_STARS_PER_STAR }.matchesNumberOf(filter)
    }

/** Checks a title's genres or authors against the picked ones. */
internal fun List<String>.matchesPicksOf(filter: TitleFilterValues): Boolean =
    if (filter.condition == WatchlistFilterCondition.HAS_NONE_OF) none { it in filter.picks } else any { it in filter.picks }

/** Checks a day against a date filter; a title without the day never matches. */
internal fun LocalDate?.matchesDateOf(filter: TitleFilterValues, today: LocalDate): Boolean {
    if (this == null) return false
    val chosenDate = filter.date
    val chosenNumber = filter.number?.toInt()
    return when (filter.condition) {
        WatchlistFilterCondition.BEFORE -> chosenDate != null && this < chosenDate
        WatchlistFilterCondition.AFTER -> chosenDate != null && this > chosenDate
        WatchlistFilterCondition.ON_OR_AFTER -> chosenDate != null && this >= chosenDate
        WatchlistFilterCondition.BETWEEN -> chosenDate != null && filter.endDate != null && this in chosenDate..filter.endDate
        WatchlistFilterCondition.WITHIN_PAST_DAYS -> chosenNumber != null && this in today.minus(chosenNumber, DateTimeUnit.DAY)..today
        WatchlistFilterCondition.WITHIN_PAST_YEARS -> chosenNumber != null && this in today.minus(chosenNumber, DateTimeUnit.YEAR)..today
        else -> true
    }
}

/** Checks a number against a number filter; a title without the number never matches. */
internal fun Double?.matchesNumberOf(filter: TitleFilterValues): Boolean {
    if (this == null) return false
    val chosenNumber = filter.number ?: return true
    return when (filter.condition) {
        WatchlistFilterCondition.AT_LEAST -> this >= chosenNumber
        WatchlistFilterCondition.AT_MOST -> this <= chosenNumber
        WatchlistFilterCondition.SHORTER_THAN -> this < chosenNumber
        WatchlistFilterCondition.LONGER_THAN -> this > chosenNumber
        else -> true
    }
}
