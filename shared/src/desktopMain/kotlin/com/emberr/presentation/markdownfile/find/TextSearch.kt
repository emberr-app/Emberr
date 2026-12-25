// Holds what is searched for in a file and which match is the current one.
package com.emberr.presentation.markdownfile.find

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.emberr.presentation.markdownfile.preview.LINE_ROOM_CHARACTER
import com.emberr.presentation.markdownfile.preview.MarkdownPreview

/** The search of one window; the current match is the first one at or after startPosition in the file. */
@Stable
class TextSearch {
    var isOpen by mutableStateOf(false)
        private set
    var query by mutableStateOf(TextFieldValue())
        private set
    var startPosition by mutableIntStateOf(0)
        private set

    /** Goes up each time the search bar should take the keyboard. */
    var focusRequestCount by mutableIntStateOf(0)
        private set

    /** Goes up each time the page should scroll to the current match. */
    var jumpCount by mutableIntStateOf(0)
        private set

    /** Shows the search bar with its text selected, so typing replaces it. */
    fun open() {
        isOpen = true
        query = query.copy(selection = TextRange(0, query.text.length))
        focusRequestCount++
    }

    /** Hides the search bar. */
    fun close() {
        isOpen = false
    }

    /** Searches from a place in the file, for the given words unless there are none. */
    fun startFrom(position: Int, words: String) {
        startPosition = position
        if (words.isNotBlank()) query = TextFieldValue(words, TextRange(0, words.length))
        jumpCount++
    }

    /** Takes over what is typed in the search bar. */
    fun changeQuery(newQuery: TextFieldValue) {
        val isTextChanged = newQuery.text != query.text
        query = newQuery
        if (isTextChanged) jumpCount++
    }

    /** Makes a match the current one. */
    fun goTo(match: TextMatch?) {
        if (match == null) return
        startPosition = match.fileRange.start
        jumpCount++
    }
}

/** Every match of a search; currentIndex is -1 when there are none. */
class TextSearchResult(val matches: List<TextMatch>, startPosition: Int) {
    val currentIndex: Int = currentIndexFrom(startPosition)
    val currentMatch: TextMatch? = matches.getOrNull(currentIndex)

    /** The match after the current one, or the first one after the last. */
    val nextMatch: TextMatch? get() = matchAtDistance(1)

    /** The match before the current one, or the last one before the first. */
    val previousMatch: TextMatch? get() = matchAtDistance(-1)

    /** Finds the first match from a place in the file on, or the first one of all when none follow. */
    private fun currentIndexFrom(startPosition: Int): Int {
        if (matches.isEmpty()) return -1
        val index = matches.indexOfFirst { match -> match.fileRange.start >= startPosition }
        return if (index == -1) 0 else index
    }

    /** Counts matches from the current one, going around at both ends. */
    private fun matchAtDistance(distance: Int): TextMatch? {
        if (matches.isEmpty()) return null
        return matches[(currentIndex + distance).mod(matches.size)]
    }
}

/** Finds the matches while the search is open, starting from the selection in the text when it opens. */
@Composable
fun rememberTextSearchResult(
    search: TextSearch,
    value: TextFieldValue,
    preview: MarkdownPreview,
    cellPreviewOf: (String) -> MarkdownPreview
): TextSearchResult {
    // Starts at the selected words each time the search bar opens.
    LaunchedEffect(search.isOpen) {
        if (search.isOpen) search.startFrom(value.selection.min, selectedWordsOf(value, preview))
    }
    val query = if (search.isOpen) search.query.text else ""
    val matches = remember(query, preview) { textMatchesOf(query, preview, cellPreviewOf) }
    return remember(matches, search.startPosition) { TextSearchResult(matches, search.startPosition) }
}

/** Opens the search for Ctrl+F, and returns whether the key was it. */
fun handleOpenSearchShortcut(event: KeyEvent, search: TextSearch): Boolean {
    val isCommandPressed = event.isCtrlPressed || event.isMetaPressed
    if (!isCommandPressed || event.isShiftPressed || event.isAltPressed || event.key != Key.F) return false
    if (event.type == KeyEventType.KeyDown) search.open()
    return true
}

/** Gives the selected words as they look on screen, or nothing when the selection covers more than one line. */
private fun selectedWordsOf(value: TextFieldValue, preview: MarkdownPreview): String {
    val selection = value.selection
    if ('\n' in value.text.substring(selection.min, selection.max)) return ""
    val shownStart = preview.offsetMapping.originalToTransformed(selection.min)
    val shownEnd = preview.offsetMapping.originalToTransformed(selection.max)
    return preview.shownText.text.substring(shownStart, shownEnd).filter { character -> character != LINE_ROOM_CHARACTER }
}
