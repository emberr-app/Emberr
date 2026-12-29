// The pill on a book card that shows how far the user is with the book.
package com.emberr.presentation.shared.editor.blockViews.book

import androidx.compose.runtime.Composable
import com.emberr.domain.model.ReadingStatus
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.StatusPill

/** Shows the reading status in the same pill as the watch status; a click moves to the next status. */
@Composable
internal fun ReadingStatusPill(status: ReadingStatus, onClick: (() -> Unit)?, showsLabel: Boolean = true) {
    StatusPill(name = status.displayName(), dotColor = status.dotColor(), onClick = onClick, showsLabel = showsLabel)
}
