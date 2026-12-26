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
import com.emberr.presentation.markdownfile.sections.MarkdownFileState
import com.emberr.presentation.markdownfile.sections.SectionPreviews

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

/** The matches in one section, and the current match when it is one of them. */
data class SectionMatches(val matches: List<TextMatch>, val currentMatch: TextMatch?)

/** Remembers the matches of one section, which stay equal while only other sections change. */
@Composable
fun rememberSectionMatches(result: TextSearchResult, sectionId: String): SectionMatches = remember(result, sectionId) {
    val matches = result.matches.filter { match -> match.sectionId == sectionId }
    val isCurrentMatchHere = result.currentMatch?.sectionId == sectionId
    SectionMatches(matches, currentMatch = if (isCurrentMatchHere) result.currentMatch else null)
}

/** Finds the matches while the search is open, starting from the selection in the text when it opens. */
@Composable
fun rememberTextSearchResult(search: TextSearch, state: MarkdownFileState, previews: SectionPreviews): TextSearchResult {
    // Starts at the selected words each time the search bar opens.
    LaunchedEffect(search.isOpen) {
        if (search.isOpen) search.startFrom(state.selectedRange.min, selectedWordsOf(state, previews))
    }
    val query = if (search.isOpen) search.query.text else ""
    val searchedSections = if (query.isBlank()) emptyList() else state.sections.all
    val matches = remember(query, searchedSections, previews) {
        if (searchedSections.isNotEmpty()) previews.keepOnly(searchedSections)
        searchedSections.flatMap { section ->
            textMatchesOf(query, section, previews.previewOf(section)) { cellText -> previews.previewOfCell(cellText) }
        }
    }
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
private fun selectedWordsOf(state: MarkdownFileState, previews: SectionPreviews): String {
    val selection = state.selectedRange
    val section = state.sections.sectionAt(selection.min)
    if (selection.max > section.end || '\n' in state.value.text.substring(selection.min, selection.max)) return ""
    val preview = previews.previewOf(section)
    val shownStart = preview.offsetMapping.originalToTransformed(selection.min - section.start)
    val shownEnd = preview.offsetMapping.originalToTransformed(selection.max - section.start)
    return preview.shownText.text.substring(shownStart, shownEnd).filter { character -> character != LINE_ROOM_CHARACTER }
}
