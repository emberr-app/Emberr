// Shows a sample book's details in the app's own layout, for the What's New reading list preview.
package com.emberr.presentation.whatsnew

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.BookBlock
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.sheets.BottomSheetShape
import com.emberr.presentation.shared.components.sheets.sheetCardColor
import com.emberr.presentation.shared.editor.blockViews.book.BookDetailsTabs
import com.emberr.presentation.shared.editor.blockViews.book.BookDetailsTicket
import com.emberr.presentation.shared.editor.blockViews.book.readingStatusChoices
import com.emberr.presentation.shared.editor.blockViews.titleList.DialogShape
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleDetailsLayout
import com.emberr.presentation.shared.editor.blockViews.titleList.YourRatingRow
import com.emberr.presentation.shared.editor.blockViews.titleList.detailsBackgroundColor
import com.emberr.presentation.whatsnew.shared.UpdatePreviewOverlay
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.whatsnew_preview_book_description
import org.jetbrains.compose.resources.stringResource

private val DesktopDetailsWidth = 620.dp
private val DesktopDetailsHeight = 480.dp

/** Opens the book's details over the preview: a window on desktop and a sheet on phones. */
@Composable
internal fun BoxScope.SampleBookDetails(isShown: Boolean, book: BookBlock) {
    UpdatePreviewOverlay(isShown = isShown) {
        Box(modifier = detailsCardModifier()) {
            BookDetailsContent(book)
        }
    }
}

/** The details' shape and color as in the app, sized for the preview and without room for the phone's own navigation bar. */
@Composable
private fun detailsCardModifier(): Modifier =
    if (isDesktopPlatform) {
        Modifier.size(width = DesktopDetailsWidth, height = DesktopDetailsHeight).clip(DialogShape).background(detailsBackgroundColor())
    } else {
        Modifier.fillMaxWidth().consumeWindowInsets(WindowInsets.navigationBars).clip(BottomSheetShape).background(sheetCardColor())
    }

/** The app's own ticket, rating, tabs and status bar for the book. */
@Composable
private fun BookDetailsContent(book: BookBlock) {
    val details = book.details?.copy(description = stringResource(Res.string.whatsnew_preview_book_description)) ?: return
    TitleDetailsLayout(
        statusChoices = readingStatusChoices(book, editor = null),
        modifier = if (isDesktopPlatform) Modifier.fillMaxSize() else Modifier.fillMaxWidth()
    ) {
        BookDetailsTicket(details = details, onClose = {})
        YourRatingRow(ratingHalfStars = book.ratingHalfStars, onRate = null)
        BookDetailsTabs(details = details, isLoading = false, onOpenBook = {})
    }
}
