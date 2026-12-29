// The small book cards of a reading list: one for board columns and one for the gallery.
package com.emberr.presentation.shared.editor.blockViews.book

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.BookBlock
import com.emberr.domain.model.BookDetails
import com.emberr.domain.model.ReadingStatus
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.editor.blockViews.callout.outlinedInsideCallout
import com.emberr.presentation.shared.editor.blockViews.movie.PosterAspectRatio
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleCardSelection
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleSelectionCheckbox
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.BoardMinPosterHeight
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.BoardPadding
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.BoardPosterCornerRadius
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.BoardPosterGap
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.BoardStubHorizontalPadding
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.BoardStubWidth
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.GalleryPadding
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.GallerySelectionCheckboxInset
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.PhoneGalleryRatingLabelGap
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.PosterBesideText
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.RatingBesideLabel
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.RatingBesideStatus
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.RatingNumber
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.SpacedLabel
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.cardTextLineGap
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.galleryStubHeight
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.phoneStubHeight
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.titleRatingStyle
import com.emberr.presentation.shared.editor.blockViews.titleList.titleCardHighlight

private const val STAR_LABEL = "★"

/** Shows a small ticket for a board column, with the rating on its tail. */
@Composable
internal fun BookBoardCard(block: BookBlock, details: BookDetails, modifier: Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(BookTicketShape)
            .outlinedInsideCallout(BookTicketShape)
    ) {
        if (isDesktopPlatform) {
            SideTailBookLayout(
                details = details,
                tailWidth = BoardStubWidth + SidePagesThickness,
                mainPart = { mainPartModifier -> BoardMainPart(block = block, details = details, modifier = mainPartModifier) }
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(horizontal = BoardStubHorizontalPadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    RatingNumber(rating = details.openLibraryRating, style = titleRatingStyle())
                    SpacedLabel(text = STAR_LABEL)
                }
            }
        } else {
            BottomTailBookLayout(
                details = details,
                tailHeight = phoneStubHeight(),
                tailHorizontalPadding = BoardPadding,
                modifier = Modifier.fillMaxWidth(),
                mainPart = { BoardMainPart(block = block, details = details, modifier = Modifier.fillMaxWidth()) }
            ) {
                RatingBesideLabel(rating = details.openLibraryRating, label = OPEN_LIBRARY_LABEL)
            }
        }
    }
}

/** Shows the board ticket's small cover beside its title lines. */
@Composable
private fun BoardMainPart(block: BookBlock, details: BookDetails, modifier: Modifier) {
    PosterBesideText(
        gap = BoardPosterGap,
        minPosterHeight = BoardMinPosterHeight,
        modifier = modifier
            .background(MaterialTheme.colorScheme.surface)
            .padding(BoardPadding),
        poster = { BookTicketCover(details = details, width = BoardMinPosterHeight * PosterAspectRatio, cornerRadius = BoardPosterCornerRadius) }
    ) {
        BookTitleLines(
            details = details,
            isFinished = block.readingStatus == ReadingStatus.FINISHED,
            verticalArrangement = Arrangement.spacedBy(cardTextLineGap(), Alignment.CenterVertically)
        )
    }
}

/** Shows a full-width cover above the title lines, with the rating and reading status on the tail. */
@Composable
internal fun BookGalleryCard(
    block: BookBlock,
    details: BookDetails,
    width: Dp,
    selection: TitleCardSelection?,
    onStatusClick: () -> Unit,
    clickModifier: Modifier
) {
    BottomTailBookLayout(
        details = details,
        tailHeight = galleryStubHeight(),
        tailHorizontalPadding = GalleryPadding,
        modifier = Modifier
            .width(width)
            .titleCardHighlight(isSelected = selection?.isSelected == true, isNewlyAdded = false, shape = BookTicketShape)
            .clip(BookTicketShape)
            .outlinedInsideCallout(BookTicketShape)
            .then(clickModifier)
            .background(MaterialTheme.colorScheme.surface),
        mainPart = {
            Box {
                BookTicketCover(details = details, width = width, cornerRadius = 0.dp)
                if (selection?.isSelecting == true) {
                    TitleSelectionCheckbox(
                        isSelected = selection.isSelected,
                        modifier = Modifier.align(Alignment.TopEnd).padding(GallerySelectionCheckboxInset)
                    )
                }
            }
            BookTitleLines(
                details = details,
                isFinished = block.readingStatus == ReadingStatus.FINISHED,
                verticalArrangement = Arrangement.spacedBy(cardTextLineGap()),
                modifier = Modifier.padding(GalleryPadding)
            )
        }
    ) {
        RatingBesideStatus(
            modifier = Modifier.fillMaxSize(),
            rating = { GalleryRating(details) },
            fullStatus = { ReadingStatusPill(status = block.readingStatus, onClick = onStatusClick) },
            shortStatus = {
                IconTooltip(text = block.readingStatus.displayName()) {
                    ReadingStatusPill(status = block.readingStatus, onClick = onStatusClick, showsLabel = false)
                }
            }
        )
    }
}

/** Shows the rating beside a star, larger on desktop. */
@Composable
private fun GalleryRating(details: BookDetails) {
    val numberStyle = if (isDesktopPlatform) {
        titleRatingStyle()
    } else {
        MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium)
    }
    RatingBesideLabel(
        rating = details.openLibraryRating,
        label = STAR_LABEL,
        labelGap = PhoneGalleryRatingLabelGap,
        numberStyle = numberStyle
    )
}
