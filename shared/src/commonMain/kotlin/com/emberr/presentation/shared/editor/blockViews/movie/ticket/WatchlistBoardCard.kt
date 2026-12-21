// The small ticket card shown for a title in a watchlist board column.
package com.emberr.presentation.shared.editor.blockViews.movie.ticket

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.MovieBlock
import com.emberr.domain.model.MovieDetails
import com.emberr.domain.util.system.isDesktopPlatform
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.movie_tmdb_rating
import org.jetbrains.compose.resources.stringResource
import com.emberr.presentation.shared.editor.blockViews.callout.outlinedInsideCallout
import com.emberr.presentation.shared.editor.blockViews.movie.PosterAspectRatio
import com.emberr.presentation.shared.editor.blockViews.movie.isWatched

private val BoardStubWidth = 64.dp
private val BoardNotchRadius = 6.dp
private val BoardPadding = 10.dp
private val BoardPosterGap = 10.dp
private val BoardMinPosterHeight = 66.dp
private val BoardStubHorizontalPadding = 4.dp
private val BoardPosterCornerRadius = 4.dp

private val BoardTicketShape: Shape = TicketShape(stubSize = BoardStubWidth, notchRadius = BoardNotchRadius)

/** Returns the outline of a board ticket on this platform. */
@Composable
internal fun boardTicketShape(): Shape =
    if (isDesktopPlatform) BoardTicketShape else rememberBottomStubShape(phoneStubHeight(), BoardNotchRadius)

/** Shows a small ticket for a title in a watchlist board column, with its rating on the stub. */
@Composable
internal fun BoardTicketCard(
    block: MovieBlock,
    details: MovieDetails,
    modifier: Modifier = Modifier
) {
    val shape = boardTicketShape()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .outlinedInsideCallout(shape)
    ) {
        if (isDesktopPlatform) {
            SideStubTicketLayout(
                details = details,
                stubWidth = BoardStubWidth,
                notchRadius = BoardNotchRadius,
                mainPart = { mainPartModifier -> BoardTicketMainPart(block = block, details = details, modifier = mainPartModifier) }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = BoardStubHorizontalPadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    RatingNumber(details = details, style = titleRatingStyle())
                    SpacedLabel(text = TMDB_LABEL)
                }
            }
        } else {
            BottomStubTicketLayout(
                details = details,
                stubHeight = phoneStubHeight(),
                notchRadius = BoardNotchRadius,
                stubHorizontalPadding = BoardPadding,
                modifier = Modifier.fillMaxWidth(),
                mainPart = { BoardTicketMainPart(block = block, details = details, modifier = Modifier.fillMaxWidth()) }
            ) {
                RatingBesideLabel(details = details, label = stringResource(Res.string.movie_tmdb_rating))
            }
        }
    }
}

/** Shows the board ticket's small poster beside its title lines. */
@Composable
private fun BoardTicketMainPart(block: MovieBlock, details: MovieDetails, modifier: Modifier) {
    PosterBesideText(
        gap = BoardPosterGap,
        minPosterHeight = BoardMinPosterHeight,
        modifier = modifier
            .background(MaterialTheme.colorScheme.surface)
            .padding(BoardPadding),
        poster = { TicketPoster(details = details, width = BoardMinPosterHeight * PosterAspectRatio, cornerRadius = BoardPosterCornerRadius) }
    ) {
        TicketTitleLines(
            details = details,
            credit = details.creditLine(),
            showsAsWatched = block.isWatched,
            verticalArrangement = Arrangement.spacedBy(cardTextLineGap(), Alignment.CenterVertically)
        )
    }
}
