// Colors the matches of a search and scrolls the page to the current one.
package com.emberr.presentation.markdownfile.find

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.unit.Dp
import com.emberr.presentation.markdownfile.preview.PreviewTableCell
import com.emberr.presentation.markdownfile.preview.cursorEdgesAt
import com.emberr.presentation.markdownfile.sections.MarkdownFileState
import com.emberr.ui.theme.HighlightColor
import com.emberr.ui.theme.LocalAppIsDark
import com.emberr.ui.theme.highlightBackgroundFor
import com.emberr.ui.theme.noteHighlightColorFor

/** The colors behind the current match and behind all the others. */
private data class MatchColors(val current: Color, val other: Color)

/** Colors the matches that are in this text: the section's own text, or the given table cell's. */
@Composable
fun rememberTextWithMatches(text: AnnotatedString, matches: SectionMatches, tableCell: PreviewTableCell? = null): AnnotatedString {
    val isDarkTheme = LocalAppIsDark.current
    return remember(text, matches, tableCell, isDarkTheme) {
        val colors = MatchColors(
            current = highlightBackgroundFor(HighlightColor.ORANGE.storageName, isDarkTheme),
            other = noteHighlightColorFor(HighlightColor.YELLOW.storageName, isDarkTheme)
        )
        textWithMatches(text, matches, tableCell, colors)
    }
}

/** Adds a color behind each match in the text. */
private fun textWithMatches(
    text: AnnotatedString,
    matches: SectionMatches,
    tableCell: PreviewTableCell?,
    colors: MatchColors
): AnnotatedString {
    val matchesInText = matches.matches.filter { match -> match.tableCell == tableCell }
    if (matchesInText.isEmpty()) return text
    val builder = AnnotatedString.Builder(text)
    for (match in matchesInText) {
        val color = if (match == matches.currentMatch) colors.current else colors.other
        builder.addStyle(SpanStyle(background = color), match.shownRange.start, match.shownRange.end)
    }
    return builder.toAnnotatedString()
}

/** Scrolls the page each time the search asks for its current match, but not while the text is being edited. */
@Composable
fun ScrollToCurrentMatch(search: TextSearch, result: TextSearchResult, state: MarkdownFileState, coveredHeight: Dp) {
    val coveredHeightPx = with(LocalDensity.current) { coveredHeight.toPx() }
    // Shows the current match after each change of the searched words and each step to another match.
    LaunchedEffect(search.jumpCount) {
        val match = result.currentMatch ?: return@LaunchedEffect
        state.showMatch(match, coveredHeightPx)
    }
}

/** Scrolls a match to the middle of the window, unless it is already in the part the search bar leaves free. */
private suspend fun MarkdownFileState.showMatch(match: TextMatch, coveredHeight: Float) {
    val field = fieldOnScreen(match.sectionId) ?: return
    val letterEdges = field.textLayout.value?.cursorEdgesAt(match.pageOffset) ?: return
    val fieldCoordinates = field.coordinates ?: return
    val page = pageCoordinates ?: return
    val fieldTop = page.localPositionOf(fieldCoordinates, Offset.Zero).y
    val lettersTop = fieldTop + letterEdges.top
    val lettersBottom = fieldTop + letterEdges.bottom
    val isVisible = lettersTop >= coveredHeight && lettersBottom <= page.size.height
    if (isVisible) return
    val lettersMiddle = (lettersTop + lettersBottom) / 2
    listState.animateScrollBy(lettersMiddle - page.size.height / 2f)
}
