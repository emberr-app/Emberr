// The tabs that suggest other books: the rest of the series, and more by the same author.
package com.emberr.presentation.shared.editor.blockViews.book

import androidx.compose.runtime.Composable
import com.emberr.domain.model.BookSearchResult
import com.emberr.presentation.shared.editor.blockViews.movie.LiveLoad
import com.emberr.presentation.shared.editor.blockViews.movie.LiveLoadMessage
import com.emberr.presentation.shared.editor.blockViews.movie.LiveLoadState
import com.emberr.presentation.shared.editor.blockViews.movie.MovieSimilarGrid
import com.emberr.presentation.shared.editor.blockViews.movie.MovieSimilarTitlesSkeleton
import com.emberr.presentation.shared.editor.blockViews.movie.MovieTabEmptyMessage
import com.emberr.presentation.shared.editor.blockViews.movie.SuggestedTitleCard
import com.emberr.presentation.shared.editor.blockViews.titleList.detailsColors
import com.emberr.presentation.shared.editor.blockViews.movie.loadedValue
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.book
import emberr.shared.generated.resources.book_no_other_books
import emberr.shared.generated.resources.book_number_in_series
import org.jetbrains.compose.resources.stringResource

/** Shows a grid of covers, with a message in its place when there are none or they could not load. */
@Composable
internal fun BookSuggestionsTab(liveBooks: LiveLoadState<List<BookSearchResult>>, onOpenBook: (BookSearchResult) -> Unit) {
    val colors = detailsColors()
    val books = liveBooks.loadedValue
    when {
        liveBooks.load == LiveLoad.Loading -> MovieSimilarTitlesSkeleton(colors = colors)
        books == null -> LiveLoadMessage(state = liveBooks, textColor = colors.text, chipBackground = colors.chipBackground)
        books.isEmpty() -> MovieTabEmptyMessage(text = stringResource(Res.string.book_no_other_books), colors = colors)
        else -> MovieSimilarGrid(items = books) { book, coverWidth ->
            SuggestedTitleCard(
                title = book.details.title,
                facts = suggestionFactsOf(book),
                posterUrl = book.smallCoverUrl,
                width = coverWidth,
                onClick = { onOpenBook(book) },
                placeholderIcon = Res.drawable.book
            )
        }
    }
}

/** Joins the book's place in its series, or its year when it has none, with its rating. */
@Composable
private fun suggestionFactsOf(book: BookSearchResult): String {
    val seriesNumber = book.details.seriesNumber
    val placeOrYear = if (seriesNumber != null) {
        stringResource(Res.string.book_number_in_series, seriesNumber)
    } else {
        book.details.firstPublishYear?.toString()
    }
    return listOfNotNull(placeOrYear, starRatingTextOf(book.details)).joinToString(" · ")
}
