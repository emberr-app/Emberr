// The translated names of reading statuses, genres, sort keys and filters, and the status colors.
package com.emberr.presentation.shared.editor.blockViews.book

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.emberr.domain.model.ReadingListFilterField
import com.emberr.domain.model.ReadingListSortKey
import com.emberr.domain.model.ReadingStatus
import com.emberr.domain.model.WatchStatus
import com.emberr.presentation.shared.editor.blockViews.movie.dotColor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.book_author
import emberr.shared.generated.resources.book_genre_art
import emberr.shared.generated.resources.book_genre_biography
import emberr.shared.generated.resources.book_genre_business
import emberr.shared.generated.resources.book_genre_children
import emberr.shared.generated.resources.book_genre_classics
import emberr.shared.generated.resources.book_genre_comics
import emberr.shared.generated.resources.book_genre_cooking
import emberr.shared.generated.resources.book_genre_drama
import emberr.shared.generated.resources.book_genre_fantasy
import emberr.shared.generated.resources.book_genre_historical_fiction
import emberr.shared.generated.resources.book_genre_history
import emberr.shared.generated.resources.book_genre_horror
import emberr.shared.generated.resources.book_genre_mystery
import emberr.shared.generated.resources.book_genre_philosophy
import emberr.shared.generated.resources.book_genre_poetry
import emberr.shared.generated.resources.book_genre_psychology
import emberr.shared.generated.resources.book_genre_religion
import emberr.shared.generated.resources.book_genre_romance
import emberr.shared.generated.resources.book_genre_science
import emberr.shared.generated.resources.book_genre_science_fiction
import emberr.shared.generated.resources.book_genre_self_help
import emberr.shared.generated.resources.book_genre_short_stories
import emberr.shared.generated.resources.book_genre_technology
import emberr.shared.generated.resources.book_genre_thriller
import emberr.shared.generated.resources.book_genre_travel
import emberr.shared.generated.resources.book_genre_young_adult
import emberr.shared.generated.resources.book_pages
import emberr.shared.generated.resources.book_status_finished
import emberr.shared.generated.resources.book_status_reading
import emberr.shared.generated.resources.book_status_want_to_read
import emberr.shared.generated.resources.book_sort_title
import emberr.shared.generated.resources.movie_date_added
import emberr.shared.generated.resources.movie_genre
import emberr.shared.generated.resources.movie_sort_year
import emberr.shared.generated.resources.movie_status
import emberr.shared.generated.resources.movie_your_rating
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The phrase for each reading status. */
internal val ReadingStatus.nameResource: StringResource
    get() = when (this) {
        ReadingStatus.WANT_TO_READ -> Res.string.book_status_want_to_read
        ReadingStatus.READING -> Res.string.book_status_reading
        ReadingStatus.FINISHED -> Res.string.book_status_finished
    }

/** Returns the status name in the app's language. */
@Composable
internal fun ReadingStatus.displayName(): String = stringResource(nameResource)

/** Genres are saved in English; this finds the phrase that shows each one. */
private val genreNameResources = mapOf(
    "Science fiction" to Res.string.book_genre_science_fiction,
    "Fantasy" to Res.string.book_genre_fantasy,
    "Mystery" to Res.string.book_genre_mystery,
    "Thriller" to Res.string.book_genre_thriller,
    "Horror" to Res.string.book_genre_horror,
    "Romance" to Res.string.book_genre_romance,
    "Historical fiction" to Res.string.book_genre_historical_fiction,
    "Classics" to Res.string.book_genre_classics,
    "Comics" to Res.string.book_genre_comics,
    "Poetry" to Res.string.book_genre_poetry,
    "Drama" to Res.string.book_genre_drama,
    "Short stories" to Res.string.book_genre_short_stories,
    "Young adult" to Res.string.book_genre_young_adult,
    "Children's" to Res.string.book_genre_children,
    "Biography" to Res.string.book_genre_biography,
    "Self-help" to Res.string.book_genre_self_help,
    "Business" to Res.string.book_genre_business,
    "Psychology" to Res.string.book_genre_psychology,
    "Philosophy" to Res.string.book_genre_philosophy,
    "Religion" to Res.string.book_genre_religion,
    "Science" to Res.string.book_genre_science,
    "Technology" to Res.string.book_genre_technology,
    "Art" to Res.string.book_genre_art,
    "Cooking" to Res.string.book_genre_cooking,
    "Travel" to Res.string.book_genre_travel,
    "History" to Res.string.book_genre_history
)

/** Returns a saved genre in the app's language, or as saved when it is not a known one. */
@Composable
internal fun bookGenreDisplayName(genre: String): String =
    genreNameResources[genre]?.let { stringResource(it) } ?: genre

/** Uses the same blue, amber and green as the matching watch statuses. */
@Composable
internal fun ReadingStatus.dotColor(): Color = when (this) {
    ReadingStatus.WANT_TO_READ -> WatchStatus.NOT_WATCHED.dotColor()
    ReadingStatus.READING -> WatchStatus.WATCHING.dotColor()
    ReadingStatus.FINISHED -> WatchStatus.WATCHED.dotColor()
}

/** Names the sort key in the app's language. */
@Composable
internal fun ReadingListSortKey.displayName(): String = when (this) {
    ReadingListSortKey.STATUS -> stringResource(Res.string.movie_status)
    ReadingListSortKey.YOUR_RATING -> stringResource(Res.string.movie_your_rating)
    ReadingListSortKey.YEAR -> stringResource(Res.string.movie_sort_year)
    ReadingListSortKey.PAGES -> stringResource(Res.string.book_pages)
    ReadingListSortKey.DATE_ADDED -> stringResource(Res.string.movie_date_added)
    ReadingListSortKey.AUTHOR -> stringResource(Res.string.book_author)
    ReadingListSortKey.TITLE -> stringResource(Res.string.book_sort_title)
}

/** Names the filter field in the app's language. */
@Composable
internal fun ReadingListFilterField.displayName(): String = when (this) {
    ReadingListFilterField.STATUS -> stringResource(Res.string.movie_status)
    ReadingListFilterField.GENRE -> stringResource(Res.string.movie_genre)
    ReadingListFilterField.AUTHOR -> stringResource(Res.string.book_author)
    ReadingListFilterField.YEAR -> stringResource(Res.string.movie_sort_year)
    ReadingListFilterField.PAGES -> stringResource(Res.string.book_pages)
    ReadingListFilterField.YOUR_RATING -> stringResource(Res.string.movie_your_rating)
    ReadingListFilterField.DATE_ADDED -> stringResource(Res.string.movie_date_added)
}
