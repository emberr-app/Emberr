// The user's own rating as five stars that can be tapped by halves.
package com.emberr.presentation.shared.editor.blockViews.titleList

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.starsTextOf
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.movie_rate_stars
import emberr.shared.generated.resources.movie_your_rating
import org.jetbrains.compose.resources.stringResource
import com.emberr.domain.model.HALF_STARS_PER_STAR
import com.emberr.presentation.shared.editor.blockViews.movie.RatingStarColor

private val RatingStarSize = 28.dp
private val RatingStarGap = 4.dp
private const val STARS_IN_RATING = 5

/** Shows "Your rating" with the stars at the end of the row. */
@Composable
internal fun YourRatingRow(ratingHalfStars: Int?, onRate: ((Int?) -> Unit)?) {
    val colors = detailsColors()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(Res.string.movie_your_rating),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = colors.text,
            modifier = Modifier.weight(1f)
        )
        StarRatingPicker(ratingHalfStars = ratingHalfStars, emptyColor = colors.chipBackground, onRate = onRate)
    }
}

/** Shows five stars filled up to the rating; when onRate is given, clicking a star half rates and clicking it again clears. */
@Composable
internal fun StarRatingPicker(
    ratingHalfStars: Int?,
    emptyColor: Color,
    onRate: ((Int?) -> Unit)?
) {
    val filledHalves = ratingHalfStars ?: 0
    Row(horizontalArrangement = Arrangement.spacedBy(RatingStarGap)) {
        repeat(STARS_IN_RATING) { starIndex ->
            val halvesInThisStar = (filledHalves - starIndex * HALF_STARS_PER_STAR).coerceIn(0, HALF_STARS_PER_STAR)
            Box(modifier = Modifier.size(RatingStarSize)) {
                Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = null,
                    tint = emptyColor,
                    modifier = Modifier.fillMaxSize()
                )
                if (halvesInThisStar > 0) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = null,
                        tint = RatingStarColor,
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithContent {
                                clipRect(right = size.width * halvesInThisStar / HALF_STARS_PER_STAR) {
                                    this@drawWithContent.drawContent()
                                }
                            }
                    )
                }
                if (onRate != null) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        (1..HALF_STARS_PER_STAR).forEach { half ->
                            val tappedHalfStars = starIndex * HALF_STARS_PER_STAR + half
                            val rateDescription = stringResource(Res.string.movie_rate_stars, starsTextOf(tappedHalfStars))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .semantics { contentDescription = rateDescription }
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = { onRate(if (tappedHalfStars == ratingHalfStars) null else tappedHalfStars) }
                                    )
                            )
                        }
                    }
                }
            }
        }
    }
}
