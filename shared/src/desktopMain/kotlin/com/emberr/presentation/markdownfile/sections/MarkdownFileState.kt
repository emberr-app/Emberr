// Holds the text of one open file, split into sections, and everything the page around it remembers.
package com.emberr.presentation.markdownfile.sections

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.emberr.presentation.markdownfile.editing.TextEditHistory
import com.emberr.presentation.markdownfile.pictures.OpenedPicture
import com.emberr.presentation.markdownfile.slash.SlashPosition
import com.emberr.presentation.markdownfile.slash.WaitingFormat
import com.emberr.presentation.shared.editor.selection.BlockTextPosition
import com.emberr.presentation.shared.editor.selection.CrossBlockSelectionState

private const val FRAMES_BEFORE_SCROLLING_TO_SECTION = 2
private const val MOST_FRAMES_TO_WAIT_FOR_SECTION = 10

/** What the text field of one section shows; its selection counts from the section's start. */
data class SectionContent(
    val value: TextFieldValue,
    val hasCursor: Boolean,
    val isStartOfFile: Boolean,
    val isBox: Boolean,
    val isOnlySection: Boolean
)

/** The text, the cursor and the open menus of one file; positions count from the start of the file unless they say otherwise. */
@Stable
class MarkdownFileState(
    loadedText: String,
    private var loadNumber: Int,
    isMarkdown: Boolean,
    private val onTextChange: (text: String, loadNumber: Int) -> Unit
) {
    var value by mutableStateOf(TextFieldValue(loadedText))
        private set
    var sections by mutableStateOf(fileSectionsOf(loadedText, isMarkdown))
        private set

    /** Whether the file shows as its preview, and not as the text that is written in it. */
    var showsPreview by mutableStateOf(isMarkdown)
        private set

    /** The selection while it reaches over more than one section; the sections are its blocks. */
    val selectionAcrossSections = CrossBlockSelectionState()

    val history = TextEditHistory(value)
    val slashPosition = SlashPosition()
    val listState = LazyListState()

    /** Takes the keyboard while text in more than one section is selected. */
    val pageFocus = FocusRequester()
    var pageCoordinates: LayoutCoordinates? = null

    /** How wide a line of text outside of the boxes can be. */
    var textWidthPx by mutableIntStateOf(0)

    /** The section whose text field has the keyboard, or null when none has. */
    var focusedSectionId by mutableStateOf<String?>(null)
        private set

    /** Goes up each time the section with the cursor should take the keyboard. */
    var cursorFocusRequestCount by mutableIntStateOf(0)
        private set

    /** The format that the next typed words get, or null when none waits. */
    var waitingFormat by mutableStateOf<WaitingFormat?>(null)

    /** The picture shown over the whole page, or null when none is. */
    var openedPicture by mutableStateOf<OpenedPicture?>(null)

    private val fieldBySectionId = mutableMapOf<String, SectionField>()

    init {
        selectionAcrossSections.blockIdsInOrder = sections.all.map { section -> section.id }
    }

    /** What is selected in the file, or the cursor when nothing is. */
    val selectedRange: TextRange
        get() {
            val range = selectionAcrossSections.range ?: return value.selection
            val start = filePositionOf(range.start) ?: return value.selection
            val end = filePositionOf(range.end) ?: return value.selection
            return TextRange(start, end)
        }

    /** Whether typing goes into the file's text, and not into a table cell or the search. */
    val hasKeyboard: Boolean get() = focusedSectionId != null || selectionAcrossSections.isActive

    /** Shows a new value and passes changed text on to be saved. */
    fun show(newValue: TextFieldValue) {
        val isTextChanged = newValue.text != value.text
        replaceValue(newValue)
        if (isTextChanged) onTextChange(newValue.text, loadNumber)
    }

    /** Swaps in the text when the file was read again, keeping the cursor near its place. */
    fun showLoadedText(text: String, newLoadNumber: Int) {
        if (newLoadNumber == loadNumber) return
        loadNumber = newLoadNumber
        val cursor = value.selection.start.coerceAtMost(text.length)
        replaceValue(TextFieldValue(text, TextRange(cursor)))
    }

    /** Changes between the preview and the written text, and scrolls near the given position, or to the top when it is null. */
    fun switchPreview(positionAtTop: Int?) {
        val cursor = selectedRange.end
        slashPosition.close()
        waitingFormat = null
        openedPicture = null
        selectionAcrossSections.clear()
        showsPreview = !showsPreview
        sections = sections.splitAgain(asMarkdown = showsPreview)
        selectionAcrossSections.blockIdsInOrder = sections.all.map { section -> section.id }
        value = value.copy(selection = TextRange(cursor), composition = null)
        val sectionAtTop = sections.sectionAt(positionAtTop ?: 0)
        listState.requestScrollToItem(sections.all.indexOf(sectionAtTop))
    }

    /** Asks for the keyboard to go to the section with the cursor, which scrolls there when it isn't on screen. */
    fun requestCursorFocus() {
        cursorFocusRequestCount++
    }

    /** Returns what a section shows, or null when it is gone. */
    fun contentOf(sectionId: String): SectionContent? {
        val section = sections.sectionWith(sectionId) ?: return null
        val hasCursor = value.selection.end in section.start..section.end
        return SectionContent(
            value = TextFieldValue(
                text = section.text,
                selection = if (hasCursor) selectionIn(section) else TextRange(positionNearestToCursor(section)),
                composition = if (hasCursor) compositionIn(section) else null
            ),
            hasCursor = hasCursor,
            isStartOfFile = section.start == 0,
            isBox = section.isBox,
            isOnlySection = sections.all.size == 1
        )
    }

    /** Turns a position in a section into one in the file, or returns null when the section is gone. */
    fun filePositionOf(position: BlockTextPosition): Int? {
        val section = sections.sectionWith(position.blockId) ?: return null
        return section.start + position.offset.coerceIn(0, section.text.length)
    }

    /** Remembers which section has the keyboard. */
    fun onFieldFocusChanged(sectionId: String, isFocused: Boolean) {
        if (isFocused) {
            focusedSectionId = sectionId
        } else if (focusedSectionId == sectionId) {
            focusedSectionId = null
        }
    }

    /** Adds a section that came on screen. */
    fun addField(field: SectionField) {
        fieldBySectionId[field.sectionId] = field
        selectionAcrossSections.registerTextField(field.sectionId, field)
    }

    /** Forgets a section that left the screen. */
    fun removeField(field: SectionField) {
        if (fieldBySectionId[field.sectionId] === field) fieldBySectionId.remove(field.sectionId)
        selectionAcrossSections.forgetTextField(field.sectionId, field)
        selectionAcrossSections.forgetBlockCoordinates(field.sectionId)
        onFieldFocusChanged(field.sectionId, isFocused = false)
    }

    /** Whether the line with the cursor is in the part of the file that is on screen. */
    fun isCursorOnPage(): Boolean {
        val page = pageCoordinates ?: return false
        val cursor = value.selection.end
        val section = sections.sectionAt(cursor)
        val field = fieldBySectionId[section.id] ?: return false
        val lineRect = field.cursorRectInWindow(cursor - section.start) ?: return false
        val lineTop = page.windowToLocal(lineRect.topLeft).y
        return lineTop >= 0f && lineTop + lineRect.height <= page.size.height
    }

    /** Whether a height on the page is in the empty space below the last section. */
    fun isBelowText(heightOnPage: Float): Boolean {
        val layout = listState.layoutInfo
        val lastVisibleItem = layout.visibleItemsInfo.lastOrNull() ?: return false
        val isLastSection = lastVisibleItem.index == layout.totalItemsCount - 1
        val bottomOnPage = lastVisibleItem.offset + lastVisibleItem.size - layout.viewportStartOffset
        return isLastSection && heightOnPage > bottomOnPage
    }

    /** Waits until a section is on screen, scrolling to it when it doesn't show up by itself, and returns its field. */
    suspend fun fieldOnScreen(sectionId: String): SectionField? {
        repeat(MOST_FRAMES_TO_WAIT_FOR_SECTION) { frame ->
            val isOnScreen = listState.layoutInfo.visibleItemsInfo.any { item -> item.key == sectionId }
            val field = fieldBySectionId[sectionId]
            if (isOnScreen && field != null && field.isReady) return field
            if (!isOnScreen && frame == FRAMES_BEFORE_SCROLLING_TO_SECTION) {
                val index = sections.all.indexOfFirst { section -> section.id == sectionId }
                if (index == -1) return null
                listState.scrollToItem(index)
            }
            withFrameNanos {}
        }
        return null
    }

    /** Takes over a value, splits it into sections and selects across them when it needs to. */
    private fun replaceValue(newValue: TextFieldValue) {
        sections = sections.changedTo(newValue.text, oldCursor = value.selection.min, newCursor = newValue.selection.end)
        selectionAcrossSections.blockIdsInOrder = sections.all.map { section -> section.id }

        val start = sectionPositionOf(newValue.selection.start)
        val end = sectionPositionOf(newValue.selection.end)
        if (start.blockId == end.blockId) {
            value = newValue
            selectionAcrossSections.clear()
        } else {
            value = newValue.copy(selection = TextRange(newValue.selection.end), composition = null)
            selectionAcrossSections.startAt(start)
            selectionAcrossSections.extendTo(end)
        }
    }

    /** Turns a position in the file into one in its section. */
    private fun sectionPositionOf(filePosition: Int): BlockTextPosition {
        val section = sections.sectionAt(filePosition)
        return BlockTextPosition(section.id, filePosition - section.start)
    }

    /** Gives the end of a section that is nearer to the cursor, so a field that is about to lose the keyboard doesn't scroll away. */
    private fun positionNearestToCursor(section: FileSection): Int =
        if (value.selection.end > section.end) section.text.length else 0

    /** Gives the selection in the section with the cursor; one that reaches into other sections is drawn separately. */
    private fun selectionIn(section: FileSection): TextRange {
        val end = value.selection.end - section.start
        return if (selectionAcrossSections.isActive) TextRange(end) else TextRange(value.selection.start - section.start, end)
    }

    /** Gives the letters that an input method is still putting together, when all of them are in the section. */
    private fun compositionIn(section: FileSection): TextRange? {
        val composition = value.composition ?: return null
        if (composition.min < section.start || composition.max > section.end) return null
        return TextRange(composition.start - section.start, composition.end - section.start)
    }
}
