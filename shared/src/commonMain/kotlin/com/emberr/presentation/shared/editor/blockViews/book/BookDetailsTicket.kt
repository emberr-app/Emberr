// The ticket at the top of a book's details, with its rating on the tail.
package com.emberr.presentation.shared.editor.blockViews.book

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.BookDetails
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.editor.blockViews.movie.PosterAspectRatio
import com.emberr.presentation.shared.editor.blockViews.titleList.detailsColors
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.DetailsCloseButton
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.DetailsCloseButtonInset
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.DetailsFactsTopPadding
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.DetailsPosterWidth
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.DetailsTextLineGap
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.PhonePosterGap
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.PosterBesideText
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.RatingBesideLabel
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.RatingNumber
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.SpacedLabel
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.TicketPadding
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.TicketPosterCornerRadius
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.TicketStubWidth
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.bigRatingStyle
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.loopingMarquee
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.phoneDetailsStubHeight
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.titleRatingStyle
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.book_series_with_number
import org.jetbrains.compose.resources.stringResource

private val DetailsTailHorizontalPadding = 8.dp

/** Shows the book's ticket with the rating and a close button on its tail, which is on the right on desktop and along the bottom on phones. */
@Composable
internal fun BookDetailsTicket(details: BookDetails, onClose: () -> Unit) {
    if (isDesktopPlatform) {
        Box(modifier = Modifier.fillMaxWidth().clip(BookTicketShape)) {
            SideTailBookLayout(
                details = details,
                tailWidth = TicketStubWidth,
                mainPart = { mainPartModifier -> DetailsMainPart(details = details, modifier = mainPartModifier) }
            ) {
                Column(
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = DetailsTailHorizontalPadding),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    RatingNumber(rating = details.openLibraryRating, style = bigRatingStyle())
                    SpacedLabel(text = OPEN_LIBRARY_LABEL, shrinksToFit = true)
                }
                DetailsCloseButton(onClose = onClose, modifier = Modifier.align(Alignment.TopEnd).padding(DetailsCloseButtonInset))
            }
        }
        return
    }

    BottomTailBookLayout(
        details = details,
        tailHeight = phoneDetailsStubHeight(),
        tailHorizontalPadding = TicketPadding,
        modifier = Modifier.fillMaxWidth().clip(BookTicketShape),
        mainPart = { DetailsMainPart(details = details, modifier = Modifier.fillMaxWidth()) }
    ) {
        Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            RatingBesideLabel(
                rating = details.openLibraryRating,
                label = OPEN_LIBRARY_LABEL,
                modifier = Modifier.weight(1f),
                numberStyle = titleRatingStyle()
            )
            DetailsCloseButton(onClose = onClose)
        }
    }
}

/** Shows the cover beside the title lines, the subtitle and the series; long text scrolls by itself. */
@Composable
private fun DetailsMainPart(details: BookDetails, modifier: Modifier) {
    val colors = detailsColors()
    PosterBesideText(
        gap = PhonePosterGap,
        minPosterHeight = DetailsPosterWidth / PosterAspectRatio,
        modifier = modifier.background(colors.panel).padding(TicketPadding),
        poster = { BookTicketCover(details = details, width = DetailsPosterWidth, cornerRadius = TicketPosterCornerRadius) }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(DetailsTextLineGap, Alignment.CenterVertically)) {
            BookTitleLines(
                details = details,
                isFinished = false,
                verticalArrangement = Arrangement.spacedBy(DetailsTextLineGap),
                scrollsLongText = true
            )
            if (details.subtitle.isNotBlank()) {
                Text(
                    text = details.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.secondaryText,
                    maxLines = 1,
                    modifier = Modifier.loopingMarquee()
                )
            }
            seriesTextOf(details)?.let { seriesText ->
                SpacedLabel(text = seriesText, modifier = Modifier.padding(top = DetailsFactsTopPadding).loopingMarquee())
            }
        }
    }
}

/** Returns the series with the book's place in it, such as "Dune, book 1", or null when the book is not in one. */
@Composable
internal fun seriesTextOf(details: BookDetails): String? = when {
    details.seriesName == null -> null
    details.seriesNumber == null -> details.seriesName
    else -> stringResource(Res.string.book_series_with_number, details.seriesName, details.seriesNumber)
}
