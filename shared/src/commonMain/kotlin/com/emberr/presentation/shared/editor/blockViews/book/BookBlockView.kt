// The book block: a search box until a book is chosen, then its ticket card.
package com.emberr.presentation.shared.editor.blockViews.book

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.BookBlock
import com.emberr.domain.model.BookDetails
import com.emberr.domain.model.ReadingStatus
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.editor.blockViews.callout.outlinedInsideCallout
import com.emberr.presentation.shared.editor.blockViews.movie.PosterAspectRatio
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleBlockFrame
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleBlockPart
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleCardOptionsButton
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleCardSelection
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleSearchBox
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleSelectionCheckbox
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleSelectionClickArea
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.DesktopTitleEndSpace
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.OptionsButtonInset
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.PhonePosterGap
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.PhonePosterWidth
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.PhoneTextLineGap
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.PhoneTitleEndSpace
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.PosterBesideText
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.RatingBesideLabel
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.RatingBesideStatus
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.RatingNumber
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.RatingToStatusGap
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.SpacedLabel
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.TicketFact
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.TicketFactsRow
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.TicketPadding
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.TicketPosterCornerRadius
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.TicketPosterGap
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.TicketPosterWidth
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.TicketStubWidth
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.bigRatingStyle
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.cardTextLineGap
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.phoneStubHeight
import com.emberr.presentation.shared.editor.blockViews.titleList.titleCardHighlight
import com.emberr.presentation.shared.editor.blockViews.titleList.titleCardSelectionClicks
import com.emberr.presentation.shared.editor.blockViews.titleList.titleSelectionMouseClicks
import com.emberr.presentation.shared.editor.move.marksBlockGutterLine
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.book_change_book
import emberr.shared.generated.resources.book_pages
import emberr.shared.generated.resources.book_remove_from_list
import emberr.shared.generated.resources.movie_delete_block
import emberr.shared.generated.resources.movie_genre
import org.jetbrains.compose.resources.stringResource

private val TailHorizontalPadding = 8.dp

/** Shows a book block; without an editor it is read-only and shows only a chosen book. */
@Composable
fun BookBlockView(
    block: BookBlock,
    editor: BookBlockEditor?,
    inSelectionMode: Boolean,
    onToggleSelection: () -> Unit,
    onDelete: () -> Unit,
    focusRequestNonce: String? = null,
    runAfterKeyboardCloses: (() -> Unit) -> Unit = { it() }
) {
    val shownPart = when {
        block.details != null -> TitleBlockPart.CARD
        editor != null -> TitleBlockPart.SEARCH
        else -> TitleBlockPart.NOTHING
    }

    TitleBlockFrame(shownPart = shownPart, inSelectionMode = inSelectionMode, onToggleSelection = onToggleSelection) { part ->
        when (part) {
            TitleBlockPart.CARD -> block.details?.let { details ->
                BookTicketCard(
                    block = block,
                    details = details,
                    editor = editor,
                    inBlockSelectionMode = inSelectionMode,
                    onToggleBlockSelection = onToggleSelection,
                    onDelete = onDelete,
                    runAfterKeyboardCloses = runAfterKeyboardCloses
                )
            }
            TitleBlockPart.SEARCH -> editor?.let {
                TitleSearchBox(
                    titleSearch = remember(it) { bookTitleSearch(it::search) },
                    onChoose = { result -> it.chooseBook(block.id, result) },
                    focusRequestNonce = focusRequestNonce,
                    modifier = Modifier.marksBlockGutterLine()
                )
            }
            TitleBlockPart.LOADING, TitleBlockPart.NOTHING -> Unit
        }
    }
}

/** Shows a chosen book as a ticket card with its options menu; clicking the cover or Show details opens its details. */
@Composable
internal fun BookTicketCard(
    block: BookBlock,
    details: BookDetails,
    editor: BookBlockEditor?,
    inBlockSelectionMode: Boolean,
    onToggleBlockSelection: () -> Unit,
    onDelete: () -> Unit,
    runAfterKeyboardCloses: (() -> Unit) -> Unit,
    isInReadingList: Boolean = false,
    isNewlyAdded: Boolean = false,
    listSelection: TitleCardSelection? = null
) {
    val hoverSource = remember { MutableInteractionSource() }
    val isHovered by hoverSource.collectIsHoveredAsState()
    var isDetailsOpen by remember { mutableStateOf(false) }
    val openDetails = if (inBlockSelectionMode) onToggleBlockSelection else ({ runAfterKeyboardCloses { isDetailsOpen = true } })
    val onStatusClick = when {
        editor == null -> null
        inBlockSelectionMode -> onToggleBlockSelection
        else -> ({ editor.moveToNextReadingStatus(block) })
    }

    if (isDetailsOpen) {
        BookDetailsDialog(block = block, details = details, editor = editor, onDismiss = { isDetailsOpen = false })
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .titleCardHighlight(isSelected = listSelection?.isSelected == true, isNewlyAdded = isNewlyAdded, shape = BookTicketShape)
            .clip(BookTicketShape)
            .outlinedInsideCallout(BookTicketShape)
            .hoverable(hoverSource)
            .titleSelectionMouseClicks(listSelection)
            .titleCardSelectionClicks(listSelection)
    ) {
        if (isDesktopPlatform) {
            SideTailBookLayout(
                details = details,
                tailWidth = TicketStubWidth,
                mainPart = { mainPartModifier ->
                    DesktopMainPart(block = block, details = details, onOpenDetails = openDetails, modifier = mainPartModifier)
                }
            ) {
                DesktopTail(block = block, details = details, onStatusClick = onStatusClick)
            }
        } else {
            PhoneBookTicket(
                block = block,
                details = details,
                onOpenDetails = openDetails,
                onLongPress = when {
                    listSelection == null -> onToggleBlockSelection
                    listSelection.isSelecting -> listSelection.onToggle
                    else -> listSelection.onStartSelecting
                },
                onStatusClick = onStatusClick
            )
        }

        BookCardCorner(
            block = block,
            details = details,
            editor = editor,
            isCardHovered = isHovered,
            isInReadingList = isInReadingList,
            listSelection = listSelection,
            onDelete = onDelete,
            runAfterKeyboardCloses = runAfterKeyboardCloses
        )
    }
}

/** Shows the options button in the card's corner, or a checkbox there while books are being picked. */
@Composable
private fun BoxScope.BookCardCorner(
    block: BookBlock,
    details: BookDetails,
    editor: BookBlockEditor?,
    isCardHovered: Boolean,
    isInReadingList: Boolean,
    listSelection: TitleCardSelection?,
    onDelete: () -> Unit,
    runAfterKeyboardCloses: (() -> Unit) -> Unit
) {
    val tailWidth = if (isDesktopPlatform) TicketStubWidth else 0.dp
    val cornerModifier = Modifier.align(Alignment.TopEnd).padding(top = OptionsButtonInset, end = tailWidth + OptionsButtonInset)
    if (listSelection?.isSelecting == true) {
        TitleSelectionClickArea(onToggle = listSelection.onToggle)
        TitleSelectionCheckbox(isSelected = listSelection.isSelected, modifier = cornerModifier)
    } else if (editor != null) {
        TitleCardOptionsButton(
            title = details.title,
            isCardHovered = isCardHovered,
            onChangeTitle = if (isInReadingList) null else ({ editor.changeBook(block.id) }),
            changeTitleLabel = stringResource(Res.string.book_change_book),
            onRefreshDetails = { editor.refreshDetails(block.id, details) },
            deleteLabel = stringResource(if (isInReadingList) Res.string.book_remove_from_list else Res.string.movie_delete_block),
            onDelete = onDelete,
            runAfterKeyboardCloses = runAfterKeyboardCloses,
            modifier = cornerModifier
        )
    }
}

/** Shows the cover beside the title lines, the facts and the Show details link. */
@Composable
private fun DesktopMainPart(block: BookBlock, details: BookDetails, onOpenDetails: () -> Unit, modifier: Modifier) {
    PosterBesideText(
        gap = TicketPosterGap,
        minPosterHeight = TicketPosterWidth / PosterAspectRatio,
        modifier = modifier
            .background(MaterialTheme.colorScheme.surface)
            .padding(TicketPadding),
        poster = {
            BookTicketCover(
                details = details,
                width = TicketPosterWidth,
                cornerRadius = TicketPosterCornerRadius,
                modifier = Modifier
                    .clip(RoundedCornerShape(TicketPosterCornerRadius))
                    .clickable(onClick = onOpenDetails)
            )
        }
    ) {
        Column(verticalArrangement = Arrangement.SpaceBetween) {
            BookTitleLines(
                details = details,
                isFinished = block.readingStatus == ReadingStatus.FINISHED,
                verticalArrangement = Arrangement.spacedBy(cardTextLineGap()),
                modifier = Modifier.padding(end = DesktopTitleEndSpace),
                creditStyle = MaterialTheme.typography.bodyLarge,
                kindAndYearModifier = Modifier.marksBlockGutterLine()
            )
            TicketFactsRow(onOpenDetails = onOpenDetails) {
                details.pageCount?.let { pageCount -> TicketFact(label = stringResource(Res.string.book_pages), value = pageCount.toString()) }
                if (details.genres.isNotEmpty()) {
                    val genreNames = details.genres.map { bookGenreDisplayName(it) }
                    TicketFact(label = stringResource(Res.string.movie_genre), value = genreNames.joinToString(" / "))
                }
            }
        }
    }
}

/** Shows the big rating, its label and the reading status on the back cover. */
@Composable
private fun DesktopTail(block: BookBlock, details: BookDetails, onStatusClick: (() -> Unit)?) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = TailHorizontalPadding, vertical = TicketPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        RatingNumber(rating = details.openLibraryRating, style = bigRatingStyle())
        SpacedLabel(text = OPEN_LIBRARY_LABEL, shrinksToFit = true)
        Spacer(modifier = Modifier.height(RatingToStatusGap))
        ReadingStatusPill(status = block.readingStatus, onClick = onStatusClick)
    }
}

/** Shows the phone ticket: cover and title lines on top, rating and reading status on the back cover below. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PhoneBookTicket(
    block: BookBlock,
    details: BookDetails,
    onOpenDetails: () -> Unit,
    onLongPress: () -> Unit,
    onStatusClick: (() -> Unit)?
) {
    BottomTailBookLayout(
        details = details,
        tailHeight = phoneStubHeight(),
        tailHorizontalPadding = TicketPadding,
        modifier = Modifier.fillMaxWidth(),
        mainPart = {
            PosterBesideText(
                gap = PhonePosterGap,
                minPosterHeight = PhonePosterWidth / PosterAspectRatio,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .combinedClickable(onClick = onOpenDetails, onLongClick = onLongPress)
                    .padding(TicketPadding),
                poster = { BookTicketCover(details = details, width = PhonePosterWidth, cornerRadius = TicketPosterCornerRadius) }
            ) {
                BookTitleLines(
                    details = details,
                    isFinished = block.readingStatus == ReadingStatus.FINISHED,
                    verticalArrangement = Arrangement.spacedBy(PhoneTextLineGap, Alignment.CenterVertically),
                    modifier = Modifier.padding(end = PhoneTitleEndSpace),
                    kindAndYearModifier = Modifier.marksBlockGutterLine()
                )
            }
        }
    ) {
        RatingBesideStatus(
            modifier = Modifier.fillMaxSize(),
            rating = { RatingBesideLabel(rating = details.openLibraryRating, label = OPEN_LIBRARY_LABEL) },
            fullStatus = { ReadingStatusPill(status = block.readingStatus, onClick = onStatusClick) },
            shortStatus = { ReadingStatusPill(status = block.readingStatus, onClick = onStatusClick, showsLabel = false) }
        )
    }
}
