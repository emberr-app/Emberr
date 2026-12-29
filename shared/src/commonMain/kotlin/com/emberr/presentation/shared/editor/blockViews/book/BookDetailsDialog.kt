// A book's details: its ticket, the user's rating, the tabs and the status bar.
package com.emberr.presentation.shared.editor.blockViews.book

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.emberr.domain.model.BookBlock
import com.emberr.domain.model.BookDetails
import com.emberr.domain.model.BookSearchResult
import com.emberr.domain.model.ReadingStatus
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.editor.blockViews.titleList.StatusChoice
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleDetailsLayout
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleDetailsWindow
import com.emberr.presentation.shared.editor.blockViews.titleList.YourRatingRow
import kotlinx.coroutines.flow.MutableStateFlow

private val noLoadingBlocks = MutableStateFlow(emptySet<String>())

/** Shows everything known about a book, and lets the user change the status and rating; a preview shows neither. */
@Composable
internal fun BookDetailsDialog(
    block: BookBlock,
    details: BookDetails,
    editor: BookBlockEditor?,
    onDismiss: () -> Unit,
    previewedBook: BookSearchResult? = null,
    isDescriptionLoading: Boolean = false
) {
    val loadingBlockIds by (editor?.loadingBlockIds ?: noLoadingBlocks).collectAsState()
    val readingListAdder = LocalReadingListAdder.current
    var bookToPreview by remember { mutableStateOf<BookSearchResult?>(null) }

    // Downloads the parts that an earlier try did not finish.
    LaunchedEffect(details.openLibraryId) { editor?.loadMissingDetails(block.id, details) }

    TitleDetailsWindow(
        onDismiss = onDismiss,
        popups = { bookToPreview?.let { book -> BookPreviewDialog(book = book, onDismiss = { bookToPreview = null }) } }
    ) { onClose ->
        TitleDetailsLayout(
            statusChoices = if (previewedBook == null) readingStatusChoices(block, editor) else emptyList(),
            modifier = if (isDesktopPlatform) Modifier.fillMaxSize() else Modifier.fillMaxWidth()
        ) {
            BookDetailsTicket(details = details, onClose = onClose)
            if (previewedBook == null) {
                YourRatingRow(
                    ratingHalfStars = block.ratingHalfStars,
                    onRate = editor?.let { { halfStars: Int? -> it.setRating(block, halfStars) } }
                )
            } else if (readingListAdder != null) {
                AddToReadingListButton(book = previewedBook, adder = readingListAdder)
            }
            BookDetailsTabs(
                details = details,
                isLoading = isDescriptionLoading || block.id in loadingBlockIds,
                onOpenBook = { book -> bookToPreview = book }
            )
        }
    }
}

/** Lists the reading statuses for the bar at the bottom. */
@Composable
internal fun readingStatusChoices(block: BookBlock, editor: BookBlockEditor?): List<StatusChoice> =
    ReadingStatus.entries.map { status ->
        StatusChoice(
            name = status.displayName(),
            dotColor = status.dotColor(),
            isSelected = status == block.readingStatus,
            onChoose = editor?.let { { it.setReadingStatus(block, status) } }
        )
    }
