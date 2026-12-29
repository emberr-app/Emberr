// The tall poster ticket shown for a title in a watchlist gallery.
package com.emberr.presentation.shared.editor.blockViews.movie.ticket

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.MovieBlock
import com.emberr.domain.model.MovieDetails
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.editor.blockViews.callout.outlinedInsideCallout
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleCardSelection
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleSelectionCheckbox
import com.emberr.presentation.shared.editor.blockViews.movie.MoviePoster
import com.emberr.presentation.shared.editor.blockViews.movie.displayName
import com.emberr.presentation.shared.editor.blockViews.movie.isWatched

private val GalleryNotchRadius = 8.dp
internal val GalleryPadding = 10.dp
private val GalleryStubVerticalPadding = 8.dp
internal val GallerySelectionCheckboxInset = 8.dp
internal val PhoneGalleryRatingLabelGap = 6.dp

/** Returns the height of a gallery ticket's bottom stub on this platform. */
@Composable
internal fun galleryStubHeight(): Dp {
    if (!isDesktopPlatform) return phoneStubHeight()
    val textHeight = with(LocalDensity.current) {
        MaterialTheme.typography.titleLarge.lineHeight.toDp() + MaterialTheme.typography.labelSmall.lineHeight.toDp()
    }
    return textHeight + GalleryStubVerticalPadding * 2
}

/** Shows a tall poster ticket for a title in a watchlist gallery, with its rating and watch status on the stub. */
@Composable
internal fun GalleryTicketCard(
    block: MovieBlock,
    details: MovieDetails,
    width: Dp,
    selection: TitleCardSelection?,
    onStatusClick: () -> Unit,
    clickModifier: Modifier
) {
    val stubHeight = galleryStubHeight()
    val shape = rememberBottomStubShape(stubHeight, GalleryNotchRadius)

    BottomStubTicketLayout(
        details = details,
        stubHeight = stubHeight,
        notchRadius = GalleryNotchRadius,
        stubHorizontalPadding = GalleryPadding,
        modifier = Modifier
            .width(width)
            .then(
                if (selection?.isSelected == true) {
                    Modifier.border(CardHighlightBorderWidth, MaterialTheme.colorScheme.primary, shape)
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .outlinedInsideCallout(shape)
            .then(clickModifier)
            .background(MaterialTheme.colorScheme.surface),
        mainPart = {
            Box {
                MoviePoster(
                    filePath = details.posterFilePath,
                    url = details.posterUrl,
                    width = width,
                    cornerRadius = 0.dp,
                    savesPosterColor = true
                )
                if (selection?.isSelecting == true) {
                    TitleSelectionCheckbox(
                        isSelected = selection.isSelected,
                        modifier = Modifier.align(Alignment.TopEnd).padding(GallerySelectionCheckboxInset)
                    )
                }
            }
            TicketTitleLines(
                details = details,
                credit = details.creditNames.joinToString(", "),
                showsAsWatched = block.isWatched,
                verticalArrangement = Arrangement.spacedBy(cardTextLineGap()),
                modifier = Modifier.padding(GalleryPadding)
            )
        }
    ) {
        RatingBesideStatus(
            modifier = Modifier.fillMaxSize(),
            rating = {
                if (isDesktopPlatform) {
                    Column {
                        RatingNumber(rating = details.tmdbRating, style = titleRatingStyle())
                        SpacedLabel(text = TMDB_LABEL)
                    }
                } else {
                    RatingBesideLabel(rating = details.tmdbRating, label = TMDB_LABEL, labelGap = PhoneGalleryRatingLabelGap)
                }
            },
            fullStatus = { TicketStatusChip(block = block, onClick = onStatusClick) },
            shortStatus = {
                IconTooltip(text = block.watchStatus.displayName()) {
                    TicketStatusChip(block = block, onClick = onStatusClick, showsLabel = false)
                }
            }
        )
    }
}
