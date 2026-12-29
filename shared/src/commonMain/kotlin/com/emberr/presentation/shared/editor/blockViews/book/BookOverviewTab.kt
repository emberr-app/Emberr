// The Overview tab of a book's details: its page on Open Library, the description and the facts.
package com.emberr.presentation.shared.editor.blockViews.book

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.BookDetails
import com.emberr.domain.model.openLibraryLink
import com.emberr.presentation.shared.components.visuals.rememberShimmerProgress
import com.emberr.presentation.shared.components.visuals.shimmerColorsOf
import com.emberr.presentation.shared.editor.blockViews.movie.MovieDetailsSection
import com.emberr.presentation.shared.editor.blockViews.movie.MovieFactRow
import com.emberr.presentation.shared.editor.blockViews.movie.MovieLink
import com.emberr.presentation.shared.editor.blockViews.movie.MovieLinkChips
import com.emberr.presentation.shared.editor.blockViews.movie.MovieSkeletonLine
import com.emberr.presentation.shared.editor.blockViews.titleList.detailsColors
import com.emberr.presentation.shared.editor.blockViews.movie.ratingNumberText
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.book_author
import emberr.shared.generated.resources.book_fact_first_published
import emberr.shared.generated.resources.book_fact_series
import emberr.shared.generated.resources.book_open_library_rating
import emberr.shared.generated.resources.book_pages
import emberr.shared.generated.resources.book_rating_count
import emberr.shared.generated.resources.book_rating_out_of_five
import emberr.shared.generated.resources.book_view_on_open_library
import emberr.shared.generated.resources.link
import emberr.shared.generated.resources.movie_fact_genres
import emberr.shared.generated.resources.movie_section_details
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val SectionGap = 32.dp
private const val DESCRIPTION_SKELETON_BASE_ALPHA = 0.06f
private val descriptionSkeletonLineWidths = listOf(1f, 0.95f, 0.6f)

/** Shows the link, the description and the facts, with shimmering lines while the description downloads. */
@Composable
internal fun BookOverviewTab(details: BookDetails, isLoading: Boolean) {
    val colors = detailsColors()
    Column(verticalArrangement = Arrangement.spacedBy(SectionGap)) {
        MovieLinkChips(links = listOf(openLibraryLinkOf(details)), background = colors.chipBackground, contentColor = colors.text)
        if (details.description.isNotBlank()) {
            Text(text = details.description, style = MaterialTheme.typography.bodyLarge, color = colors.text)
        } else if (isLoading) {
            BookDescriptionSkeleton()
        }
        val facts = factRowsOf(details)
        if (facts.isNotEmpty()) {
            MovieDetailsSection(title = stringResource(Res.string.movie_section_details), colors = colors) {
                facts.forEach { (label, value) -> MovieFactRow(label = label, value = value, colors = colors) }
            }
        }
    }
}

/** Makes the chip that opens the book's page on Open Library. */
@Composable
private fun openLibraryLinkOf(details: BookDetails): MovieLink = MovieLink(
    label = stringResource(Res.string.book_view_on_open_library),
    address = details.openLibraryLink,
    icon = Res.drawable.link,
    keepsIconColors = false
)

/** Pairs each known fact with its label. */
@Composable
private fun factRowsOf(details: BookDetails): List<Pair<String, String>> {
    val genreNames = details.genres.map { bookGenreDisplayName(it) }
    return listOf(
        stringResource(Res.string.book_author) to details.authors.joinToString(", "),
        stringResource(Res.string.book_fact_series) to seriesTextOf(details).orEmpty(),
        stringResource(Res.string.book_fact_first_published) to details.firstPublishYear?.toString().orEmpty(),
        stringResource(Res.string.book_pages) to details.pageCount?.toString().orEmpty(),
        stringResource(Res.string.movie_fact_genres) to genreNames.joinToString(", "),
        stringResource(Res.string.book_open_library_rating) to ratingTextOf(details)
    ).filter { (_, value) -> value.isNotBlank() }
}

/** Returns the rating with how many people rated, or empty text when nobody did. */
@Composable
private fun ratingTextOf(details: BookDetails): String {
    val rating = details.openLibraryRating ?: return ""
    val ratingText = stringResource(Res.string.book_rating_out_of_five, ratingNumberText(rating))
    return listOfNotNull(ratingText, ratingCountTextOf(details)).joinToString(" · ")
}

/** Returns how many people rated the book, or null when that is unknown. */
@Composable
private fun ratingCountTextOf(details: BookDetails): String? {
    if (details.openLibraryRatingCount == 0) return null
    return pluralStringResource(Res.plurals.book_rating_count, details.openLibraryRatingCount, details.openLibraryRatingCount)
}

/** Shows shimmering lines while the description downloads. */
@Composable
private fun BookDescriptionSkeleton() {
    val progress = rememberShimmerProgress()
    val textColor = detailsColors().text
    val shimmerColors = shimmerColorsOf(textColor.copy(alpha = DESCRIPTION_SKELETON_BASE_ALPHA), textColor)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        descriptionSkeletonLineWidths.forEachIndexed { index, widthFraction ->
            MovieSkeletonLine(widthFraction = widthFraction, height = 14.dp, progress = progress, colors = shimmerColors, itemIndex = index)
        }
    }
}
