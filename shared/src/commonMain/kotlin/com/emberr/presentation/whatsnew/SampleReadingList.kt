// Shows sample books in the app's own reading list block, for the What's New preview.
package com.emberr.presentation.whatsnew

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import com.emberr.domain.model.BookBlock
import com.emberr.domain.model.DEFAULT_WATCHLIST_LOAD_LIMIT
import com.emberr.domain.model.ReadingStatus
import com.emberr.domain.model.WatchlistView
import com.emberr.domain.movie.TitleFilterValues
import com.emberr.presentation.shared.editor.blockViews.book.BookBoardCard
import com.emberr.presentation.shared.editor.blockViews.book.BookGalleryCard
import com.emberr.presentation.shared.editor.blockViews.book.BookTicketShape
import com.emberr.presentation.shared.editor.blockViews.book.ReadingListGalleryCellMinWidth
import com.emberr.presentation.shared.editor.blockViews.book.bookTitleSearch
import com.emberr.presentation.shared.editor.blockViews.book.displayName
import com.emberr.presentation.shared.editor.blockViews.book.dotColor
import com.emberr.presentation.shared.editor.blockViews.book.readingListWords
import com.emberr.presentation.shared.editor.blockViews.movie.shownListViewName
import com.emberr.presentation.shared.editor.blockViews.titleList.ShownListView
import com.emberr.presentation.shared.editor.blockViews.titleList.ShownTitleList
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleCardSelection
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleListActions
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleListBlock
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleListKind
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.editor_block_reading_list
import org.jetbrains.compose.resources.stringResource

private const val BOOK_FADE_IN_MILLIS = 300

/** The reading list block in its gallery view, keeping the books in the given order. */
@Composable
internal fun SampleReadingList(books: List<BookBlock>, cardModifierOf: (bookId: String) -> Modifier) {
    val gallery = sampleView(WatchlistView.GALLERY)
    val list = ShownTitleList(
        blockId = "reading_list",
        name = stringResource(Res.string.editor_block_reading_list),
        views = listOf(gallery, sampleView(WatchlistView.LIST)),
        openView = gallery,
        sortNames = emptyList(),
        chosenSortIndex = 0,
        sortsDescending = false,
        filterFieldNames = emptyList(),
        filters = emptyList(),
        titles = books,
        lastAddedBlockId = null,
        titlesMatching = { books }
    )
    TitleListBlock(
        list = list,
        statuses = ReadingStatus.entries,
        kind = remember(cardModifierOf) { SampleBookKind(cardModifierOf) },
        actions = NoListActions,
        titleSearch = remember { bookTitleSearch { emptyList() } },
        titleKeysInList = emptySet(),
        onAddTitle = {},
        inSelectionMode = false,
        onToggleSelection = {},
        onDelete = {},
        runAfterKeyboardCloses = {}
    )
}

/** Describes a view tab with the app's own name for its layout. */
@Composable
private fun sampleView(layout: WatchlistView): ShownListView =
    ShownListView(id = layout.name, name = shownListViewName(layout.label), layout = layout, loadLimit = DEFAULT_WATCHLIST_LOAD_LIMIT)

/** Shows books as the app's gallery cards, which fade in when they are added; nothing can be changed. */
private class SampleBookKind(private val cardModifierOf: (bookId: String) -> Modifier) : TitleListKind<BookBlock, ReadingStatus> {
    override val words = readingListWords
    override val galleryCellMinWidth = ReadingListGalleryCellMinWidth

    /** Returns the reading status. */
    override fun statusOf(title: BookBlock) = title.readingStatus

    /** Returns when the reading status last changed. */
    override fun statusChangedAt(title: BookBlock) = title.readingStateChangedAt

    /** Does nothing. */
    override fun changeStatus(title: BookBlock, status: ReadingStatus) = Unit

    /** Does nothing. */
    override fun moveToNextStatus(title: BookBlock) = Unit

    /** Does nothing. */
    override fun refreshDetails(title: BookBlock) = Unit

    /** Returns the reading status name. */
    @Composable
    override fun statusName(status: ReadingStatus): String = status.displayName()

    /** Returns the reading status color. */
    @Composable
    override fun statusColor(status: ReadingStatus): Color = status.dotColor()

    /** Shows nothing, because the preview has no list view. */
    @Composable
    override fun ListCard(
        title: BookBlock,
        isNewlyAdded: Boolean,
        inBlockSelectionMode: Boolean,
        onToggleBlockSelection: () -> Unit,
        onRemove: () -> Unit,
        selection: TitleCardSelection?,
        runAfterKeyboardCloses: (() -> Unit) -> Unit
    ) = Unit

    /** Shows the small ticket card. */
    @Composable
    override fun BoardCard(title: BookBlock, modifier: Modifier) {
        title.details?.let { details -> BookBoardCard(block = title, details = details, modifier = modifier) }
    }

    /** Returns the small card's outline. */
    @Composable
    override fun boardCardShape(): Shape = BookTicketShape

    /** Shows the tall cover card, fading in the first time. */
    @Composable
    override fun GalleryCard(title: BookBlock, width: Dp, selection: TitleCardSelection?, onStatusClick: () -> Unit, clickModifier: Modifier) {
        val details = title.details ?: return
        val cardAlpha = remember(title.id) { Animatable(0f) }
        // Fades the card in when its book is added.
        LaunchedEffect(title.id) { cardAlpha.animateTo(1f, tween(BOOK_FADE_IN_MILLIS)) }
        Box(modifier = cardModifierOf(title.id).graphicsLayer { alpha = cardAlpha.value }) {
            BookGalleryCard(
                block = title,
                details = details,
                width = width,
                selection = selection,
                onStatusClick = onStatusClick,
                clickModifier = clickModifier
            )
        }
    }

    /** Shows nothing, because the preview's cards don't open. */
    @Composable
    override fun Details(title: BookBlock, onDismiss: () -> Unit) = Unit
}

/** Leaves the list as it is, because a preview can't be changed. */
private object NoListActions : TitleListActions {
    /** Does nothing. */
    override fun rename(name: String) = Unit

    /** Does nothing. */
    override fun showView(viewId: String) = Unit

    /** Does nothing. */
    override fun reorderViews(viewIds: List<String>) = Unit

    /** Does nothing. */
    override fun addView(layout: WatchlistView) = Unit

    /** Does nothing. */
    override fun duplicateView(viewId: String) = Unit

    /** Does nothing. */
    override fun renameView(viewId: String, name: String) = Unit

    /** Does nothing. */
    override fun removeView(viewId: String) = Unit

    /** Does nothing. */
    override fun sortBy(sortIndex: Int) = Unit

    /** Does nothing. */
    override fun changeSortDirection(sortsDescending: Boolean) = Unit

    /** Does nothing. */
    override fun changeLoadLimit(loadLimit: Int) = Unit

    /** Does nothing. */
    override fun addFilter(fieldIndex: Int) = Unit

    /** Does nothing. */
    override fun changeFilter(filterId: String, change: (TitleFilterValues) -> TitleFilterValues) = Unit

    /** Does nothing. */
    override fun removeFilter(filterId: String) = Unit

    /** Does nothing. */
    override fun clearFilters() = Unit

    /** Does nothing. */
    override fun removeTitles(blockIds: Set<String>) = Unit

    /** Does nothing. */
    override fun forgetLastAddedTitle() = Unit
}
