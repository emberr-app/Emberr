// The ticket at the top of a title's details dialog.
package com.emberr.presentation.shared.editor.blockViews.movie.ticket

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.MovieDetails
import com.emberr.domain.util.system.isDesktopPlatform
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.x
import org.jetbrains.compose.resources.painterResource
import emberr.shared.generated.resources.movie_close_details
import emberr.shared.generated.resources.movie_tmdb_rating
import org.jetbrains.compose.resources.stringResource
import com.emberr.presentation.shared.editor.blockViews.movie.PosterAspectRatio

internal val DetailsPosterWidth = 96.dp
private val DetailsNotchRadius = 10.dp
private val DetailsStubVerticalPadding = 12.dp
private val DetailsCloseButtonSize = 36.dp
internal val DetailsCloseButtonInset = 10.dp
private val DetailsCloseIconSize = 16.dp
internal val DetailsTextLineGap = 4.dp
internal val DetailsFactsTopPadding = 4.dp
private val DetailsFactGap = 12.dp
private const val DETAILS_CLOSE_BUTTON_FILL_ALPHA = 0.1f

/** Returns the height of the details ticket's bottom stub on phones, sized to fit the rating and the close button. */
@Composable
internal fun phoneDetailsStubHeight(): Dp {
    val ratingHeight = with(LocalDensity.current) { MaterialTheme.typography.titleLarge.lineHeight.toDp() }
    return maxOf(ratingHeight, DetailsCloseButtonSize) + DetailsStubVerticalPadding * 2
}

/** Shows the ticket at the top of the details dialog, with the rating and a close button on its stub. */
@Composable
internal fun MovieDetailsTicket(
    details: MovieDetails,
    facts: List<String>,
    background: Color,
    onClose: () -> Unit
) {
    if (isDesktopPlatform) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MovieTicketShape)
        ) {
            SideStubTicketLayout(
                details = details,
                stubWidth = TicketStubWidth,
                notchRadius = TicketNotchRadius,
                mainPart = { mainPartModifier ->
                    DetailsTicketMainPart(details = details, facts = facts, background = background, modifier = mainPartModifier)
                }
            ) {
                Column(
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = TicketStubContentHorizontalPadding),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    RatingNumber(rating = details.tmdbRating, style = bigRatingStyle())
                    SpacedLabel(text = stringResource(Res.string.movie_tmdb_rating))
                }
                DetailsCloseButton(onClose = onClose, modifier = Modifier.align(Alignment.TopEnd).padding(DetailsCloseButtonInset))
            }
        }
        return
    }

    val stubHeight = phoneDetailsStubHeight()
    BottomStubTicketLayout(
        details = details,
        stubHeight = stubHeight,
        notchRadius = DetailsNotchRadius,
        stubHorizontalPadding = TicketPadding,
        modifier = Modifier
            .fillMaxWidth()
            .clip(rememberBottomStubShape(stubHeight, DetailsNotchRadius)),
        mainPart = { DetailsTicketMainPart(details = details, facts = facts, background = background, modifier = Modifier.fillMaxWidth()) }
    ) {
        Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            RatingBesideLabel(
                rating = details.tmdbRating,
                label = stringResource(Res.string.movie_tmdb_rating),
                modifier = Modifier.weight(1f),
                numberStyle = titleRatingStyle()
            )
            DetailsCloseButton(onClose = onClose)
        }
    }
}

/** Shows the details ticket's poster beside its scrolling title lines and facts. */
@Composable
private fun DetailsTicketMainPart(
    details: MovieDetails,
    facts: List<String>,
    background: Color,
    modifier: Modifier
) {
    PosterBesideText(
        gap = PhonePosterGap,
        minPosterHeight = DetailsPosterWidth / PosterAspectRatio,
        modifier = modifier
            .background(background)
            .padding(TicketPadding),
        poster = { TicketPoster(details = details, width = DetailsPosterWidth, cornerRadius = TicketPosterCornerRadius) }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(DetailsTextLineGap, Alignment.CenterVertically)) {
            TicketTitleLines(
                details = details,
                credit = details.creditLine(),
                showsAsWatched = false,
                verticalArrangement = Arrangement.spacedBy(DetailsTextLineGap),
                scrollsLongText = true
            )
            if (facts.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .padding(top = DetailsFactsTopPadding)
                        .loopingMarquee(),
                    horizontalArrangement = Arrangement.spacedBy(DetailsFactGap)
                ) {
                    facts.forEach { fact -> SpacedLabel(text = fact) }
                }
            }
        }
    }
}

/** Shows the round close button of a details dialog. */
@Composable
internal fun DetailsCloseButton(onClose: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(DetailsCloseButtonSize)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = DETAILS_CLOSE_BUTTON_FILL_ALPHA))
            .clickable(onClick = onClose),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(Res.drawable.x),
            contentDescription = stringResource(Res.string.movie_close_details),
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(DetailsCloseIconSize)
        )
    }
}
