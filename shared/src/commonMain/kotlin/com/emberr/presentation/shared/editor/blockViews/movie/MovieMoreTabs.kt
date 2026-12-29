// The More like this and Reviews tabs of a movie's details, and the poster cards they share with books.
package com.emberr.presentation.shared.editor.blockViews.movie

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.MovieReview
import com.emberr.domain.model.MovieSearchResult
import com.emberr.domain.model.MovieTitleExtras
import com.emberr.domain.model.withStarInFront
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.editor.DefaultBlockShape
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.film
import emberr.shared.generated.resources.link
import emberr.shared.generated.resources.star
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import emberr.shared.generated.resources.movie_no_reviews_yet
import emberr.shared.generated.resources.movie_no_similar_titles_yet
import emberr.shared.generated.resources.movie_out_of_ten
import emberr.shared.generated.resources.movie_read_on_tmdb
import org.jetbrains.compose.resources.stringResource
import com.emberr.presentation.shared.components.visuals.ShimmerColors
import com.emberr.presentation.shared.components.visuals.shimmerColorsOf
import com.emberr.presentation.shared.components.visuals.rememberShimmerProgress
import com.emberr.presentation.shared.components.visuals.shimmer
import com.emberr.presentation.shared.editor.blockViews.titleList.DetailsColors
import com.emberr.presentation.shared.editor.blockViews.titleList.detailsColors

private val SimilarPosterMinWidthDesktop = 140.dp
private val SimilarPosterMinWidthPhone = 88.dp
private val SimilarColumnGap = 16.dp
private val SimilarRowGap = 24.dp
private const val SHORT_REVIEW_LINES = 6
private const val SKELETON_SIMILAR_TITLES = 8
private const val SKELETON_REVIEWS = 2

/** Shows similar movies and shows as posters, or a placeholder or message while there are none. */
@Composable
internal fun MovieMoreLikeThisTab(
    liveExtras: LiveLoadState<MovieTitleExtras>,
    colors: DetailsColors,
    onOpenTitle: (MovieSearchResult) -> Unit
) {
    val extras = liveExtras.loadedValue
    when {
        liveExtras.load == LiveLoad.Loading -> MovieSimilarTitlesSkeleton(colors = colors)
        extras == null -> LiveLoadMessage(state = liveExtras, textColor = colors.text, chipBackground = colors.chipBackground)
        extras.similarTitles.isEmpty() -> MovieTabEmptyMessage(text = stringResource(Res.string.movie_no_similar_titles_yet), colors = colors)
        else -> MovieSimilarGrid(items = extras.similarTitles) { title, posterWidth ->
            MovieSimilarTitle(title = title, width = posterWidth, onClick = { onOpenTitle(title) })
        }
    }
}

/** Lays out suggested titles in as many columns as fit. */
@Composable
internal fun <T : Any> MovieSimilarGrid(items: List<T>, cell: @Composable (item: T, posterWidth: Dp) -> Unit) {
    MovieAdaptiveGrid(
        items = items,
        minimumCellWidth = if (isDesktopPlatform) SimilarPosterMinWidthDesktop else SimilarPosterMinWidthPhone,
        columnGap = SimilarColumnGap,
        rowGap = SimilarRowGap,
        cell = cell
    )
}

/** Shows shimmering posters while suggested titles load. */
@Composable
internal fun MovieSimilarTitlesSkeleton(colors: DetailsColors) {
    val progress = rememberShimmerProgress()
    val shimmerColors = shimmerColorsOf(colors.chipBackground, colors.text)
    MovieSimilarGrid(items = (0 until SKELETON_SIMILAR_TITLES).toList()) { index, posterWidth ->
        MoviePosterSkeleton(width = posterWidth, progress = progress, shimmerColors = shimmerColors, itemIndex = index)
    }
}

@Composable
internal fun MoviePosterSkeleton(width: Dp, progress: State<Float>, shimmerColors: ShimmerColors, itemIndex: Int) {
    Column(modifier = Modifier.width(width), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(PosterAspectRatio)
                .clip(RoundedCornerShape(PosterCornerRadius))
                .shimmer(progress, shimmerColors, itemIndex = itemIndex)
        )
        MovieSkeletonLine(widthFraction = 0.85f, height = 12.dp, progress = progress, colors = shimmerColors, itemIndex = itemIndex)
        MovieSkeletonLine(widthFraction = 0.5f, height = 10.dp, progress = progress, colors = shimmerColors, itemIndex = itemIndex)
    }
}

/** Shows one similar movie or show with its year and rating. */
@Composable
private fun MovieSimilarTitle(title: MovieSearchResult, width: Dp, onClick: () -> Unit) {
    val facts = listOfNotNull(title.yearText.ifBlank { null }, title.tmdbRating?.let { rating -> withStarInFront(ratingNumberText(rating)) })
    SuggestedTitleCard(
        title = title.title,
        facts = facts.joinToString(" · "),
        posterUrl = title.posterUrl,
        width = width,
        onClick = onClick
    )
}

/** Shows a suggested movie, show or book: its poster or cover, title and a line of facts. */
@Composable
internal fun SuggestedTitleCard(
    title: String,
    facts: String,
    posterUrl: String?,
    width: Dp,
    onClick: () -> Unit,
    placeholderIcon: DrawableResource = Res.drawable.film
) {
    val colors = detailsColors()
    Column(
        modifier = Modifier
            .width(width)
            .clip(DefaultBlockShape)
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        MoviePoster(filePath = null, url = posterUrl, width = width, cornerRadius = PosterCornerRadius, placeholderIcon = placeholderIcon)
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = colors.text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (facts.isNotEmpty()) {
            Text(text = facts, style = MaterialTheme.typography.labelSmall, color = colors.secondaryText, maxLines = 1)
        }
    }
}

@Composable
internal fun MovieReviewsTab(liveExtras: LiveLoadState<MovieTitleExtras>, colors: DetailsColors) {
    val extras = liveExtras.loadedValue
    when {
        liveExtras.load == LiveLoad.Loading -> MovieReviewsSkeleton(colors = colors)
        extras == null -> LiveLoadMessage(state = liveExtras, textColor = colors.text, chipBackground = colors.chipBackground)
        extras.reviews.isEmpty() -> MovieTabEmptyMessage(text = stringResource(Res.string.movie_no_reviews_yet), colors = colors)
        else -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            extras.reviews.forEach { review -> MovieReviewCard(review = review, colors = colors) }
        }
    }
}

@Composable
private fun MovieReviewsSkeleton(colors: DetailsColors) {
    val progress = rememberShimmerProgress()
    val shimmerColors = shimmerColorsOf(colors.chipBackground, colors.text)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(SKELETON_REVIEWS) { index ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(DefaultBlockShape)
                    .background(colors.panel)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MovieSkeletonLine(widthFraction = 0.35f, height = 14.dp, progress = progress, colors = shimmerColors, itemIndex = index)
                MovieSkeletonLine(widthFraction = 0.2f, height = 10.dp, progress = progress, colors = shimmerColors, itemIndex = index)
                listOf(1f, 1f, 0.9f, 0.6f).forEach { widthFraction ->
                    MovieSkeletonLine(widthFraction = widthFraction, height = 12.dp, progress = progress, colors = shimmerColors, itemIndex = index)
                }
            }
        }
    }
}

@Composable
private fun MovieReviewCard(review: MovieReview, colors: DetailsColors) {
    val uriHandler = LocalUriHandler.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(DefaultBlockShape)
            .background(colors.panel)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = review.author,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                review.writtenOn?.let { date ->
                    Text(text = releaseDateText(date), style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                }
            }
            review.ratingOutOfTen?.let { rating ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(
                        painter = painterResource(Res.drawable.star),
                        contentDescription = null,
                        tint = RatingStarColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(text = ratingNumberText(rating), style = MaterialTheme.typography.labelSmall, color = colors.text)
                    Text(text = stringResource(Res.string.movie_out_of_ten), style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                }
            }
        }
        MovieReadMoreText(text = review.text, color = colors.text, shortLines = SHORT_REVIEW_LINES)
        if (review.link.isNotBlank()) {
            MovieChip(
                label = stringResource(Res.string.movie_read_on_tmdb),
                onClick = { uriHandler.openUri(review.link) },
                modifier = Modifier.height(movieChipHeight()),
                background = colors.chipBackground,
                contentColor = colors.text
            ) {
                Icon(
                    painter = painterResource(Res.drawable.link),
                    contentDescription = null,
                    tint = colors.text,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

/** Says that a tab has nothing to show. */
@Composable
internal fun MovieTabEmptyMessage(text: String, colors: DetailsColors) {
    Text(text = text, style = MaterialTheme.typography.bodyLarge, color = colors.secondaryText)
}
