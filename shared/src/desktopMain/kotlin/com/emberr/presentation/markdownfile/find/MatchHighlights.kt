// Colors the matches of a search and scrolls the page to the current one.
package com.emberr.presentation.markdownfile.find

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import com.emberr.presentation.markdownfile.preview.PreviewTableCell
import com.emberr.presentation.markdownfile.preview.cursorEdgesAt
import com.emberr.ui.theme.HighlightColor
import com.emberr.ui.theme.LocalAppIsDark
import com.emberr.ui.theme.highlightBackgroundFor
import com.emberr.ui.theme.noteHighlightColorFor
import kotlin.math.roundToInt

/** The colors behind the current match and behind all the others. */
private data class MatchColors(val current: Color, val other: Color)

/** Colors the matches that are in this text: the page's own text, or the given table cell's. */
@Composable
fun rememberTextWithMatches(text: AnnotatedString, result: TextSearchResult, tableCell: PreviewTableCell? = null): AnnotatedString {
    val isDarkTheme = LocalAppIsDark.current
    return remember(text, result, tableCell, isDarkTheme) {
        val colors = MatchColors(
            current = highlightBackgroundFor(HighlightColor.ORANGE.storageName, isDarkTheme),
            other = noteHighlightColorFor(HighlightColor.YELLOW.storageName, isDarkTheme)
        )
        textWithMatches(text, result, tableCell, colors)
    }
}

/** Adds a color behind each match in the text. */
private fun textWithMatches(
    text: AnnotatedString,
    result: TextSearchResult,
    tableCell: PreviewTableCell?,
    colors: MatchColors
): AnnotatedString {
    val matchesInText = result.matches.filter { match -> match.tableCell == tableCell }
    if (matchesInText.isEmpty()) return text
    val builder = AnnotatedString.Builder(text)
    for (match in matchesInText) {
        val color = if (match == result.currentMatch) colors.current else colors.other
        builder.addStyle(SpanStyle(background = color), match.shownRange.start, match.shownRange.end)
    }
    return builder.toAnnotatedString()
}

/** Scrolls the page each time the search asks for its current match, but not while the text is being edited. */
@Composable
fun ScrollToCurrentMatch(
    search: TextSearch,
    result: TextSearchResult,
    scrollState: ScrollState,
    textLayout: State<TextLayoutResult?>,
    textTop: Dp,
    coveredHeight: Dp
) {
    val density = LocalDensity.current
    // Shows the current match after each change of the searched words and each step to another match.
    LaunchedEffect(search.jumpCount) {
        val match = result.currentMatch ?: return@LaunchedEffect
        val currentLayout = textLayout.value ?: return@LaunchedEffect
        with(density) { scrollState.showMatch(match, currentLayout, textTop.toPx(), coveredHeight.toPx()) }
    }
}

/** Scrolls a match to the middle of the window, unless it is already in the part the search bar leaves free. */
private suspend fun ScrollState.showMatch(match: TextMatch, textLayout: TextLayoutResult, textTop: Float, coveredHeight: Float) {
    val letterEdges = textLayout.cursorEdgesAt(match.pageOffset)
    val lettersTop = textTop + letterEdges.top
    val lettersBottom = textTop + letterEdges.bottom
    val isVisible = lettersTop >= value + coveredHeight && lettersBottom <= value + viewportSize
    if (isVisible) return
    val lettersMiddle = (lettersTop + lettersBottom) / 2
    animateScrollTo((lettersMiddle - viewportSize / 2f).roundToInt())
}
