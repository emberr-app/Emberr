// Describes the filters of a watchlist for the shared Filter menu.
package com.emberr.presentation.shared.editor.blockViews.movie

import androidx.compose.runtime.Composable
import com.emberr.domain.model.MovieBlock
import com.emberr.domain.model.MovieKind
import com.emberr.domain.model.WatchStatus
import com.emberr.domain.model.WatchlistFilter
import com.emberr.domain.model.WatchlistFilterField
import com.emberr.domain.movie.conditions
import com.emberr.domain.movie.genreChoices
import com.emberr.domain.movie.values
import com.emberr.presentation.shared.editor.blockViews.titleList.FilterNumberField
import com.emberr.presentation.shared.editor.blockViews.titleList.ShownFilter
import com.emberr.presentation.shared.editor.blockViews.titleList.chipText
import com.emberr.presentation.shared.editor.blockViews.titleList.filterPicksOf
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.movie_out_of_ten
import emberr.shared.generated.resources.movie_watchlist_no_genres_yet
import emberr.shared.generated.resources.movie_watchlist_number_of_minutes
import emberr.shared.generated.resources.movie_watchlist_unit_minutes
import emberr.shared.generated.resources.movie_watchlist_zero_to_ten
import org.jetbrains.compose.resources.stringResource

private const val TMDB_HIGHEST_RATING = 10.0

/** Prepares one watchlist filter for the Filter menu and its chip. */
@Composable
internal fun WatchlistFilter.shown(titles: List<MovieBlock>): ShownFilter {
    val fieldName = field.displayName()
    val picks = filterPicksOf(choices = pickChoices(titles), values = values) { pick -> pickNameOf(field, pick) }
    return ShownFilter(
        id = id,
        fieldName = fieldName,
        conditions = field.conditions,
        values = values,
        picks = picks,
        noPicksMessage = stringResource(Res.string.movie_watchlist_no_genres_yet),
        chipText = values.chipText(
            fieldName = fieldName,
            picks = picks,
            isDateAdded = field == WatchlistFilterField.DATE_ADDED,
            isYourRating = field == WatchlistFilterField.YOUR_RATING,
            lengthText = { minutes -> minutesText(minutes) }
        ),
        numberField = when (field) {
            WatchlistFilterField.TMDB_RATING -> FilterNumberField(
                placeholder = stringResource(Res.string.movie_watchlist_zero_to_ten),
                unit = stringResource(Res.string.movie_out_of_ten),
                highestNumber = TMDB_HIGHEST_RATING
            )
            WatchlistFilterField.RUNTIME -> FilterNumberField(
                placeholder = stringResource(Res.string.movie_watchlist_number_of_minutes),
                unit = stringResource(Res.string.movie_watchlist_unit_minutes)
            )
            else -> null
        }
    )
}

/** Returns the values a picks filter can choose from. */
private fun WatchlistFilter.pickChoices(titles: List<MovieBlock>): List<String> = when (field) {
    WatchlistFilterField.TYPE -> MovieKind.entries.map { it.name }
    WatchlistFilterField.STATUS -> WatchStatus.entries.map { it.name }
    WatchlistFilterField.GENRE -> titles.genreChoices()
    else -> emptyList()
}

/** Returns the shown name of a pick: the translated type or status, or the genre as saved. */
@Composable
private fun pickNameOf(field: WatchlistFilterField, pick: String): String = when (field) {
    WatchlistFilterField.TYPE -> MovieKind.entries.firstOrNull { it.name == pick }?.pluralDisplayName() ?: pick
    WatchlistFilterField.STATUS -> WatchStatus.entries.firstOrNull { it.name == pick }?.displayName() ?: pick
    else -> pick
}
