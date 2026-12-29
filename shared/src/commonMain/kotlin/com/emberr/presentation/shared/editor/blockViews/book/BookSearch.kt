// Describes the book search for the shared search box.
package com.emberr.presentation.shared.editor.blockViews.book

import com.emberr.domain.book.OpenLibraryTooManyRequestsException
import com.emberr.domain.model.BookDetails
import com.emberr.domain.model.BookSearchResult
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleSearch
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleSearchResultInfo
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.book
import emberr.shared.generated.resources.book_add_book
import emberr.shared.generated.resources.book_couldnt_search
import emberr.shared.generated.resources.book_no_books_match
import emberr.shared.generated.resources.book_search_hint
import emberr.shared.generated.resources.book_search_placeholder
import emberr.shared.generated.resources.movie_no_internet_connection
import emberr.shared.generated.resources.movie_too_many_searches
import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlinx.io.IOException

private const val BOOK_TYPING_PAUSE_MILLIS = 500L

/** Describes the book search; it waits longer between letters than the movie search because Open Library is slow. */
internal fun bookTitleSearch(search: suspend (String) -> List<BookSearchResult>): TitleSearch<BookSearchResult> =
    TitleSearch(
        find = search,
        keyOf = { result -> result.details.openLibraryId },
        infoOf = { result ->
            TitleSearchResultInfo(
                title = result.details.title,
                secondLine = result.details.authorsAndYear(),
                imageUrl = result.smallCoverUrl
            )
        },
        placeholderIcon = Res.drawable.book,
        typingPauseMillis = BOOK_TYPING_PAUSE_MILLIS,
        fieldPlaceholder = Res.string.book_search_placeholder,
        sheetTitle = Res.string.book_add_book,
        messageBeforeTyping = Res.string.book_search_hint,
        messageWithoutMatches = Res.string.book_no_books_match,
        failureMessageOf = { failure ->
            when (failure) {
                is OpenLibraryTooManyRequestsException -> Res.string.movie_too_many_searches
                is HttpRequestTimeoutException -> Res.string.book_couldnt_search
                is IOException -> Res.string.movie_no_internet_connection
                else -> Res.string.book_couldnt_search
            }
        }
    )

/** Returns the authors and the year on one line, such as "Susanna Clarke · 2020", leaving out what is unknown. */
internal fun BookDetails.authorsAndYear(): String =
    listOfNotNull(authors.joinToString(", ").ifBlank { null }, firstPublishYear?.toString()).joinToString(" · ")
