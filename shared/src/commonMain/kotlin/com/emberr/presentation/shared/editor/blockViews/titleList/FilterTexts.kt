// Turns a filter's values into the short texts shown in the Filter menu and its chips.
package com.emberr.presentation.shared.editor.blockViews.titleList

import androidx.compose.runtime.Composable
import com.emberr.domain.model.HALF_STARS_PER_STAR
import com.emberr.domain.model.WatchlistFilterCondition
import com.emberr.domain.model.starsTextOf
import com.emberr.domain.movie.TitleFilterValues
import com.emberr.domain.movie.isUsable
import com.emberr.domain.util.format.decimalText
import com.emberr.presentation.shared.editor.blockViews.movie.lengthText
import com.emberr.presentation.shared.editor.blockViews.movie.releaseDateText
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.movie_watchlist_chip_added_after
import emberr.shared.generated.resources.movie_watchlist_chip_added_before
import emberr.shared.generated.resources.movie_watchlist_chip_added_in_past_days
import emberr.shared.generated.resources.movie_watchlist_chip_before
import emberr.shared.generated.resources.movie_watchlist_chip_between
import emberr.shared.generated.resources.movie_watchlist_chip_ended
import emberr.shared.generated.resources.movie_watchlist_chip_not
import emberr.shared.generated.resources.movie_watchlist_chip_not_rated_yet
import emberr.shared.generated.resources.movie_watchlist_chip_only
import emberr.shared.generated.resources.movie_watchlist_chip_or_later
import emberr.shared.generated.resources.movie_watchlist_chip_over
import emberr.shared.generated.resources.movie_watchlist_chip_past_years
import emberr.shared.generated.resources.movie_watchlist_chip_stars_and_up
import emberr.shared.generated.resources.movie_watchlist_chip_still_airing
import emberr.shared.generated.resources.movie_watchlist_chip_tmdb_at_least
import emberr.shared.generated.resources.movie_watchlist_chip_tmdb_up_to
import emberr.shared.generated.resources.movie_watchlist_chip_under
import emberr.shared.generated.resources.movie_watchlist_chip_up_to_stars
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Pairs each choice with its shown name, adding saved picks that are no longer among the choices. */
@Composable
internal fun filterPicksOf(choices: List<String>, values: TitleFilterValues, nameOf: @Composable (String) -> String): List<FilterPick> =
    (choices + values.picks.filter { it !in choices }).map { choice -> FilterPick(value = choice, name = nameOf(choice)) }

/** The names of the picked options, separated by commas. */
internal fun pickedNamesOf(picks: List<FilterPick>, values: TitleFilterValues): String {
    val namesByValue = picks.associate { it.value to it.name }
    return values.picks.joinToString(", ") { namesByValue[it] ?: it }
}

/** The chip's short sentence for a filter, or just the field's name until the filter is filled in. */
@Composable
internal fun TitleFilterValues.chipText(
    fieldName: String,
    picks: List<FilterPick>,
    isDateAdded: Boolean,
    isYourRating: Boolean,
    lengthText: @Composable (Int) -> String
): String {
    if (!isUsable()) return fieldName
    val pickedText = pickedNamesOf(picks, this)
    val chosenNumber = number ?: 0.0
    val chosenCount = chosenNumber.toInt()
    return when (condition) {
        WatchlistFilterCondition.IS -> stringResource(Res.string.movie_watchlist_chip_only, pickedText)
        WatchlistFilterCondition.IS_ANY_OF, WatchlistFilterCondition.HAS_ANY_OF -> pickedText
        WatchlistFilterCondition.HAS_NONE_OF -> stringResource(Res.string.movie_watchlist_chip_not, pickedText)
        WatchlistFilterCondition.BEFORE ->
            if (isDateAdded) {
                stringResource(Res.string.movie_watchlist_chip_added_before, dateChipText(date))
            } else {
                stringResource(Res.string.movie_watchlist_chip_before, yearOrDateText(date, isRangeEnd = false))
            }
        WatchlistFilterCondition.AFTER -> stringResource(Res.string.movie_watchlist_chip_added_after, dateChipText(date))
        WatchlistFilterCondition.ON_OR_AFTER -> stringResource(Res.string.movie_watchlist_chip_or_later, yearOrDateText(date, isRangeEnd = false))
        WatchlistFilterCondition.BETWEEN -> stringResource(
            Res.string.movie_watchlist_chip_between,
            yearOrDateText(date, isRangeEnd = false),
            yearOrDateText(endDate, isRangeEnd = true)
        )
        WatchlistFilterCondition.WITHIN_PAST_DAYS -> pluralStringResource(Res.plurals.movie_watchlist_chip_added_in_past_days, chosenCount, chosenCount)
        WatchlistFilterCondition.WITHIN_PAST_YEARS -> pluralStringResource(Res.plurals.movie_watchlist_chip_past_years, chosenCount, chosenCount)
        WatchlistFilterCondition.AT_LEAST ->
            if (isYourRating) {
                stringResource(Res.string.movie_watchlist_chip_stars_and_up, starsTextOf((chosenNumber * HALF_STARS_PER_STAR).toInt()))
            } else {
                stringResource(Res.string.movie_watchlist_chip_tmdb_at_least, numberText(chosenNumber))
            }
        WatchlistFilterCondition.AT_MOST ->
            if (isYourRating) {
                stringResource(Res.string.movie_watchlist_chip_up_to_stars, starsTextOf((chosenNumber * HALF_STARS_PER_STAR).toInt()))
            } else {
                stringResource(Res.string.movie_watchlist_chip_tmdb_up_to, numberText(chosenNumber))
            }
        WatchlistFilterCondition.NOT_RATED_YET -> stringResource(Res.string.movie_watchlist_chip_not_rated_yet)
        WatchlistFilterCondition.SHORTER_THAN -> stringResource(Res.string.movie_watchlist_chip_under, lengthText(chosenCount))
        WatchlistFilterCondition.LONGER_THAN -> stringResource(Res.string.movie_watchlist_chip_over, lengthText(chosenCount))
        WatchlistFilterCondition.STILL_AIRING -> stringResource(Res.string.movie_watchlist_chip_still_airing)
        WatchlistFilterCondition.ENDED -> stringResource(Res.string.movie_watchlist_chip_ended)
    }
}

/** The date as release dates are shown, or empty when there is none. */
private fun dateChipText(date: LocalDate?): String = date?.let(::releaseDateText).orEmpty()

/** Just the year when the date is the start (Jan 1) or end (Dec 31) of a whole year, else the full date. */
private fun yearOrDateText(date: LocalDate?, isRangeEnd: Boolean): String {
    if (date == null) return ""
    val isWholeYearEdge = if (isRangeEnd) date.month == Month.DECEMBER && date.day == 31 else date.month == Month.JANUARY && date.day == 1
    return if (isWholeYearEdge) date.year.toString() else releaseDateText(date)
}

/** The number in the current language with up to two decimals. */
internal fun numberText(number: Double): String = decimalText(number, minimumFractionDigits = 0, maximumFractionDigits = 2)
