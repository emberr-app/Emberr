// Describes the movie and show search for the shared search box.
package com.emberr.presentation.shared.editor.blockViews.movie

import com.emberr.domain.model.MovieSearchResult
import com.emberr.domain.model.titleKey
import com.emberr.domain.movie.TmdbTooManyRequestsException
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleSearch
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleSearchResultInfo
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.film
import emberr.shared.generated.resources.movie_add_movie_or_show
import emberr.shared.generated.resources.movie_couldnt_search
import emberr.shared.generated.resources.movie_everything_already_added
import emberr.shared.generated.resources.movie_no_internet_connection
import emberr.shared.generated.resources.movie_no_titles_match
import emberr.shared.generated.resources.movie_search_placeholder
import emberr.shared.generated.resources.movie_too_many_searches
import kotlinx.io.IOException

private const val MOVIE_TYPING_PAUSE_MILLIS = 250L

/** Describes the movie and show search. */
internal fun movieTitleSearch(search: suspend (String) -> List<MovieSearchResult>): TitleSearch<MovieSearchResult> =
    TitleSearch(
        find = search,
        keyOf = { result -> result.titleKey() },
        infoOf = { result ->
            TitleSearchResultInfo(
                title = result.title,
                secondLine = listOf(result.kind.displayName(), result.yearText).filter { it.isNotBlank() }.joinToString(" · "),
                imageUrl = result.posterUrl,
                rating = result.tmdbRating
            )
        },
        placeholderIcon = Res.drawable.film,
        typingPauseMillis = MOVIE_TYPING_PAUSE_MILLIS,
        fieldPlaceholder = Res.string.movie_search_placeholder,
        sheetTitle = Res.string.movie_add_movie_or_show,
        messageBeforeTyping = Res.string.movie_everything_already_added,
        messageWithoutMatches = Res.string.movie_no_titles_match,
        failureMessageOf = { failure ->
            when (failure) {
                is TmdbTooManyRequestsException -> Res.string.movie_too_many_searches
                is IOException -> Res.string.movie_no_internet_connection
                else -> Res.string.movie_couldnt_search
            }
        }
    )
