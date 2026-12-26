// Builds the text on screen piece by piece and remembers which file position each character came from.
package com.emberr.presentation.markdownfile.preview

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import com.emberr.presentation.shared.editor.links.WEB_LINK_TAG

private const val EXTRA_SHOWN_CHARACTERS = 16
private const val RAISED_TEXT_SIZE = 0.7f
private const val RAISED_TEXT_SHIFT = 0.3f

/** Raised so little that the line hardly gets taller; its size counts in the size of the text around it. */
private val raisedTextStyle = SpanStyle(fontSize = RAISED_TEXT_SIZE.em, baselineShift = BaselineShift(RAISED_TEXT_SHIFT))

/** Collects shown text in file order. Every part of the file must be passed to keep or replace exactly once. */
internal class PreviewTextBuilder(private val source: String) {

    private val shownText = StringBuilder()
    private val styles = mutableListOf<AnnotatedString.Range<SpanStyle>>()
    private val raisedParts = mutableListOf<ShownRange>()
    private val links = mutableListOf<AnnotatedString.Range<String>>()
    private val shownOffsetBySourceOffset = IntArray(source.length + 1)
    private val hangingIndentByLineStart = mutableMapOf<Int, TextUnit>()
    private val roomAboveOffsets = mutableListOf<Int>()
    private var sourceOffsetByShownOffset = IntArray(source.length + EXTRA_SHOWN_CHARACTERS)

    private var hiddenEndStart: Int? = null

    val shownLength: Int get() = shownText.length

    /** Shows a part of the file as written. */
    fun keep(start: Int, end: Int) {
        for (sourceOffset in start until end) {
            shownOffsetBySourceOffset[sourceOffset] = shownText.length
            appendCharacter(source[sourceOffset], sourceOffset)
        }
    }

    /** Shows other text in place of a part of the file; empty text hides the part. */
    fun replace(start: Int, end: Int, replacement: String) {
        for (sourceOffset in start until end) shownOffsetBySourceOffset[sourceOffset] = shownText.length
        for (character in replacement) appendCharacter(character, end)
    }

    /** Hides everything from a position to the end of the file, so the end of the shown text stands for that position. */
    fun hideEndFrom(start: Int) {
        replace(start, source.length, "")
        hiddenEndStart = start
    }

    /** Adds room above the line that starts here, with a character that counts as the first shown one of the line. */
    fun addRoomAbove(sourceOffset: Int, room: Float) {
        roomAboveOffsets += shownText.length
        addRoomCharacter(sourceOffset, roomAboveStyle(room))
    }

    /** Adds room below the line that ends here. */
    fun addRoomBelow(sourceOffset: Int, room: Float) {
        addRoomCharacter(sourceOffset, roomBelowStyle(room))
    }

    /** Adds room between the rows of the text shown from a position on, for when it wraps. */
    fun addRoomBetweenRows(shownStart: Int, room: Float, fontSize: Float) {
        if (room == 0f) return
        for (index in shownStart until shownText.length) {
            if (shownText[index] == ' ') styleRange(index, index + 1, roomBetweenRowsStyle(room, fontSize))
        }
    }

    /** Indents the wrapped rows of the line that got room above it last. */
    fun indentWrappedRows(indent: TextUnit) {
        hangingIndentByLineStart[roomAboveOffsets.last()] = indent
    }

    /** Styles the shown text from a position up to what was added last. */
    fun styleFrom(shownStart: Int, style: SpanStyle) {
        styleRange(shownStart, shownText.length, style)
    }

    /** Styles part of the shown text. */
    fun styleRange(shownStart: Int, shownEnd: Int, style: SpanStyle) {
        if (shownStart < shownEnd) styles += AnnotatedString.Range(style, shownStart, shownEnd)
    }

    /** Makes the shown text from a position up to what was added last open a web address or another file. */
    fun linkFrom(shownStart: Int, address: String) {
        if (shownStart < shownText.length) links += AnnotatedString.Range(address, shownStart, shownText.length)
    }

    /** Makes the shown text from a position up to what was added last small and raised, whatever other styles it gets. */
    fun raiseFrom(shownStart: Int) {
        if (shownStart < shownText.length) raisedParts += ShownRange(shownStart, shownText.length)
    }

    /** Returns the shown text with its styles and links. */
    fun buildShownText(): AnnotatedString {
        val paragraphs = indentedParagraphs()
        for (paragraph in paragraphs) {
            replaceLineBreakAt(paragraph.start - 1)
            replaceLineBreakAt(paragraph.end - 1)
        }
        val builder = AnnotatedString.Builder(shownText.toString())
        for (paragraph in paragraphs) builder.addStyle(paragraph.item, paragraph.start, paragraph.end)
        for (style in styles) builder.addStyle(style.item, style.start, style.end)
        for (part in raisedParts) builder.addStyle(raisedTextStyle, part.start, part.end)
        for (link in links) builder.addStringAnnotation(WEB_LINK_TAG, link.item, link.start, link.end)
        return builder.toAnnotatedString()
    }

    /** Returns the conversion between file positions and screen positions. */
    fun buildOffsetMapping(): OffsetMapping {
        val shownOffsets = shownOffsetBySourceOffset.copyOf()
        shownOffsets[source.length] = shownText.length
        val sourceOffsets = sourceOffsetByShownOffset.copyOf(shownText.length + 1)
        sourceOffsets[shownText.length] = hiddenEndStart ?: source.length
        for (roomOffset in roomAboveOffsets) sourceOffsets[roomOffset] = sourceOffsets[roomOffset + 1]
        return object : OffsetMapping {
            /** Converts a position in the file to one on screen. */
            override fun originalToTransformed(offset: Int): Int = shownOffsets[offset.coerceIn(0, shownOffsets.lastIndex)]

            /** Converts a position on screen to one in the file. */
            override fun transformedToOriginal(offset: Int): Int = sourceOffsets[offset.coerceIn(0, sourceOffsets.lastIndex)]
        }
    }

    /** Finds where each indented line starts and ends, with its line break included. */
    private fun indentedParagraphs(): List<AnnotatedString.Range<ParagraphStyle>> =
        hangingIndentByLineStart.map { (lineStart, indent) ->
            val lineBreak = shownText.indexOf("\n", lineStart)
            val lineEnd = if (lineBreak == -1) shownText.length else lineBreak + 1
            AnnotatedString.Range(hangingIndentStyle(indent), lineStart, lineEnd)
        }

    /** Swaps a line break for its narrow stand-in, which keeps every position the same. */
    private fun replaceLineBreakAt(index: Int) {
        if (index < 0 || shownText[index] != '\n') return
        shownText.setCharAt(index, PARAGRAPH_BREAK_CHARACTER)
        styleRange(index, index + 1, paragraphBreakStyle)
    }

    /** Adds one invisible character. */
    private fun addRoomCharacter(sourceOffset: Int, style: SpanStyle) {
        appendCharacter(LINE_ROOM_CHARACTER, sourceOffset)
        styleRange(shownText.length - 1, shownText.length, style)
    }

    /** Adds one shown character that stands for a file position. */
    private fun appendCharacter(character: Char, sourceOffset: Int) {
        if (shownText.length == sourceOffsetByShownOffset.size) {
            sourceOffsetByShownOffset = sourceOffsetByShownOffset.copyOf(sourceOffsetByShownOffset.size * 2)
        }
        sourceOffsetByShownOffset[shownText.length] = sourceOffset
        shownText.append(character)
    }
}
