// Scrolls the page to a line of the file.
package com.emberr.presentation.markdownfile.sections

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy

/** Scrolls until the line at a position is the given distance below the top of the page. */
suspend fun MarkdownFileState.scrollToLineAt(position: Int, distanceFromTop: Float, isAnimated: Boolean = true) {
    val section = sections.sectionAt(position)
    val field = fieldOnScreen(section.id) ?: return
    val lineRect = field.cursorRectInWindow(position - section.start) ?: return
    val page = pageCoordinates ?: return
    val distance = page.windowToLocal(lineRect.topLeft).y - distanceFromTop
    if (isAnimated) listState.animateScrollBy(distance) else listState.scrollBy(distance)
}
