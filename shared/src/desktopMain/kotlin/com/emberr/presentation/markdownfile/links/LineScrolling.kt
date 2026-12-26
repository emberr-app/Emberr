// Scrolls to the heading or footnote that a clicked link leads to.
package com.emberr.presentation.markdownfile.links

import androidx.compose.foundation.gestures.animateScrollBy
import com.emberr.presentation.markdownfile.sections.MarkdownFileState

/** Scrolls until the line at a position is the given distance below the top of the page. */
suspend fun MarkdownFileState.scrollToLineAt(position: Int, distanceFromTop: Float) {
    val section = sections.sectionAt(position)
    val field = fieldOnScreen(section.id) ?: return
    val lineRect = field.cursorRectInWindow(position - section.start) ?: return
    val page = pageCoordinates ?: return
    listState.animateScrollBy(page.windowToLocal(lineRect.topLeft).y - distanceFromTop)
}
