// A book's title lines and rating, written the same way as on a movie ticket.
package com.emberr.presentation.shared.editor.blockViews.book

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import com.emberr.domain.model.BookDetails
import com.emberr.domain.model.withStarInFront
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.CardTitleLines
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.kindAndYearText
import com.emberr.presentation.shared.editor.blockViews.movie.ratingNumberText
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.book_by_author
import emberr.shared.generated.resources.editor_block_book
import org.jetbrains.compose.resources.stringResource

internal const val OPEN_LIBRARY_LABEL = "Open Library"

/** Shows "Book" and the year, the title, and the authors; a finished book's title is crossed out. */
@Composable
internal fun BookTitleLines(
    details: BookDetails,
    isFinished: Boolean,
    verticalArrangement: Arrangement.Vertical,
    modifier: Modifier = Modifier,
    creditStyle: TextStyle = MaterialTheme.typography.labelSmall,
    scrollsLongText: Boolean = false,
    kindAndYearModifier: Modifier = Modifier
) {
    val authors = details.authors.joinToString(", ")
    CardTitleLines(
        kindAndYear = kindAndYearText(stringResource(Res.string.editor_block_book), details.firstPublishYear?.toString().orEmpty()),
        title = details.title,
        credit = if (authors.isBlank()) null else stringResource(Res.string.book_by_author, authors),
        isCrossedOut = isFinished,
        verticalArrangement = verticalArrangement,
        modifier = modifier,
        creditStyle = creditStyle,
        scrollsLongText = scrollsLongText,
        kindAndYearModifier = kindAndYearModifier
    )
}

/** Returns the Open Library rating after a star, or null when nobody rated the book. */
internal fun starRatingTextOf(details: BookDetails): String? =
    details.openLibraryRating?.let { rating -> withStarInFront(ratingNumberText(rating)) }
