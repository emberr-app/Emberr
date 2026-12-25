// Reads Markdown line by line and works out what the preview shows, hides and draws for it.
package com.emberr.presentation.markdownfile.preview

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.emberr.domain.code.codeLanguageFor
import com.emberr.domain.code.codeTokensFor
import com.emberr.domain.importer.markdown.FrontMatter
import com.emberr.domain.model.CalloutType
import com.emberr.domain.util.export.ASIDE_CLOSING_TAG
import com.emberr.domain.util.export.ASIDE_OPENING_TAG
import com.emberr.presentation.markdownfile.editing.numberedMarker
import com.emberr.presentation.markdownfile.editing.tableCellPiecesOf
import com.emberr.presentation.markdownfile.pictures.PictureLine
import com.emberr.presentation.markdownfile.pictures.ShownPicture
import com.emberr.presentation.markdownfile.pictures.pictureLineIn
import com.emberr.presentation.shared.editor.blockViews.callout.accentColor
import com.emberr.presentation.shared.editor.blockViews.code.codeColorsFor

private const val EM_SPACE = "\u2003"
private const val ICON_GAP = EM_SPACE + EM_SPACE
private const val BULLET = "\u2022\u2002"
private const val TABLE_LINE_PLACEHOLDER = "\u00A0"
private const val SPACES_PER_INDENT = 2
private val codeLanguageFontSize = 13.sp
private val headingFontSizes = listOf(32f, 24f, 20f, 16f, 16f, 16f)

private val headingPrefix = Regex("""^(#{1,6})[ \t]+""")
private val calloutPrefix = Regex("""^>[ \t]?\[!([A-Za-z][A-Za-z0-9_-]*)][+-]?[ \t]*""")
private val quotePrefix = Regex("""^(?:>[ \t]?)+""")
private val codeFenceStart = Regex("""^[ \t]*(`{3,}|~{3,})([^`]*)$""")
private val checkboxPrefix = Regex("""^([ \t]*)[-*+] \[([ xX])] """)
private val bulletPrefix = Regex("""^([ \t]*)[-*+] """)
private val dividerLine = Regex("""^(-{3,}|\*{3,}|_{3,})[ \t]*$""")
private val tableDelimiterLine = Regex("""^[ \t]*\|?[ \t]*:?-+:?[ \t]*(\|[ \t]*:?-+:?[ \t]*)*\|?[ \t]*$""")

/** Turns Markdown into its preview; the marker widths move in wrapped rows of list items, and pictures that aren't found show as names. */
fun markdownPreviewOf(
    source: String,
    colors: MarkdownPreviewColors,
    listMarkerWidthOf: (String) -> TextUnit = { 0.sp },
    pictureAt: (address: String) -> ShownPicture? = { null }
): MarkdownPreview =
    MarkdownPreviewReader(source, colors, listMarkerWidthOf, pictureAt).read()

/** Turns the text of a table cell into its preview, where only formatting inside the line counts. */
fun tableCellPreviewOf(source: String, colors: MarkdownPreviewColors): MarkdownPreview {
    val output = PreviewTextBuilder(source)
    val inlineReader = InlinePreviewReader(source, output, colors)
    inlineReader.read(0, source.length)
    return textOnlyPreview(output, inlineReader.markers, inlineReader.formatRanges)
}

/** Shows text exactly as written, for files that aren't Markdown. */
fun plainTextPreviewOf(source: String): MarkdownPreview {
    val output = PreviewTextBuilder(source)
    output.keep(0, source.length)
    return textOnlyPreview(output, inlineMarkers = emptyList(), inlineFormats = emptyList())
}

/** Builds a preview with nothing drawn around its text. */
private fun textOnlyPreview(
    output: PreviewTextBuilder,
    inlineMarkers: List<SourceRange>,
    inlineFormats: List<InlineFormatRange>
): MarkdownPreview =
    MarkdownPreview(
        shownText = output.buildShownText(),
        offsetMapping = output.buildOffsetMapping(),
        decorations = emptyList(),
        checkboxes = emptyList(),
        calloutIcons = emptyList(),
        tables = emptyList(),
        pictures = emptyList(),
        linePrefixes = emptyList(),
        inlineMarkers = inlineMarkers,
        lockedRanges = emptyList(),
        inlineFormats = inlineFormats,
        linePairs = emptyList(),
        drawnLines = emptyList(),
        literalRanges = emptyList()
    )

/** Reads one file's text; made for a single use. */
private class MarkdownPreviewReader(
    private val source: String,
    private val colors: MarkdownPreviewColors,
    private val listMarkerWidthOf: (String) -> TextUnit,
    private val pictureAt: (address: String) -> ShownPicture?
) {

    private val lines: List<SourceRange> = linesOf(source)
    private val output = PreviewTextBuilder(source)
    private val decorations = mutableListOf<PreviewDecoration>()
    private val checkboxes = mutableListOf<PreviewCheckbox>()
    private val calloutIcons = mutableListOf<PreviewCalloutIcon>()
    private val tables = mutableListOf<PreviewTable>()
    private val pictures = mutableListOf<PreviewPicture>()
    private val linePrefixes = mutableListOf<SourceRange>()
    private val inlineReader = InlinePreviewReader(source, output, colors)
    private val lockedRanges = mutableListOf<SourceRange>()
    private val linePairs = mutableListOf<LinePair>()
    private val drawnLines = mutableListOf<SourceRange>()
    private val literalRanges = mutableListOf<SourceRange>()

    private val codeColors = codeColorsFor(colors.isDarkTheme)
    private val codeStyle = SpanStyle(fontFamily = FontFamily.Monospace)

    /** Reads every line and returns the finished preview. */
    fun read(): MarkdownPreview {
        readLines(readFrontMatter(), lines.size)
        return MarkdownPreview(
            shownText = output.buildShownText(),
            offsetMapping = output.buildOffsetMapping(),
            decorations = decorations,
            checkboxes = checkboxes,
            calloutIcons = calloutIcons,
            tables = tables,
            pictures = pictures,
            linePrefixes = linePrefixes,
            inlineMarkers = inlineReader.markers,
            lockedRanges = lockedRanges,
            inlineFormats = inlineReader.formatRanges,
            linePairs = linePairs,
            drawnLines = drawnLines,
            literalRanges = literalRanges
        )
    }

    /** Reads blocks until the end line and returns the first line not read, which is later when the last block runs past the end. */
    private fun readLines(firstLineIndex: Int, endLineIndex: Int): Int {
        var lineIndex = firstLineIndex
        while (lineIndex < endLineIndex) lineIndex = readBlockAt(lineIndex)
        return lineIndex
    }

    /** Shows the settings some files start with, between two "---" lines, as a code box and returns the line after them. */
    private fun readFrontMatter(): Int {
        val length = source.length - FrontMatter.split(source).body.length
        if (length == 0) return 0
        val endsWithLineBreak = source[length - 1] == '\n'
        val textEnd = if (endsWithLineBreak) length - 1 else length
        val shownStart = output.shownLength
        output.addRoomAbove(0, BOX_EDGE_ROOM)
        val textStart = output.shownLength
        output.keep(0, textEnd)
        output.styleFrom(textStart, codeStyle.copy(color = colors.mutedText))
        output.addRoomBelow(textEnd, BOX_EDGE_ROOM)
        literalRanges += SourceRange(0, length - 1)
        val shownRange = ShownRange(shownStart, output.shownLength)
        decorations += PreviewDecoration.CodeBox(shownRange, OuterGaps(), textStart, code = "")
        output.keep(textEnd, length)
        return if (endsWithLineBreak) lines.indexOfFirst { line -> line.start == length } else lines.size
    }

    /** Reads the block that starts on the line and returns the index of the line after it. */
    private fun readBlockAt(lineIndex: Int): Int {
        val lineText = textOf(lines[lineIndex])
        val codeFenceMatch = codeFenceStart.find(lineText)
        val calloutMatch = calloutPrefix.find(lineText)
        val asideEndIndex = if (isAsideTag(lineIndex, ASIDE_OPENING_TAG)) asideEndIndexFrom(lineIndex) else null
        return when {
            codeFenceMatch != null -> readCodeBlock(lineIndex, codeFenceMatch)
            asideEndIndex != null -> readAside(lineIndex, asideEndIndex)
            isTableStart(lineIndex) -> readTable(lineIndex)
            calloutMatch != null -> readCallout(lineIndex, calloutMatch)
            quotePrefix.containsMatchIn(lineText) -> readQuote(lineIndex)
            else -> {
                val line = lines[lineIndex]
                readLineWithRoom(line, lineRoomFor(lineText)) { readSingleLine(line) }
                keepLineBreak(line)
                lineIndex + 1
            }
        }
    }

    /** Shows a line, without its line break, with room above and below it. */
    private fun readLineWithRoom(line: SourceRange, room: LineRoom, readLine: () -> Unit) {
        output.addRoomAbove(line.start, room.above)
        readLine()
        output.addRoomBelow(line.end, room.below)
    }

    /** Gives the room around a line, which is more for headings and pictures. */
    private fun lineRoomFor(lineText: String): LineRoom {
        val pictureLine = pictureLineIn(lineText)
        val shownPicture = pictureLine?.let { line -> pictureAt(line.address) }
        if (pictureLine != null && shownPicture != null) return pictureRoomFor(shownPicture.height, pictureLine.caption != null)
        val headingMatch = headingPrefix.find(lineText) ?: return textLineRoom
        return headingRoomFor(headingMatch.groupValues[1].length)
    }

    /** Reads a picture, heading, divider, list item or plain line, without its line break. */
    private fun readSingleLine(line: SourceRange) {
        val lineText = textOf(line)
        val pictureLine = pictureLineIn(lineText)
        val headingMatch = headingPrefix.find(lineText)
        val checkboxMatch = checkboxPrefix.find(lineText)
        val bulletMatch = bulletPrefix.find(lineText)
        val numberMatch = numberedMarker.find(lineText)
        when {
            pictureLine != null -> readPicture(line, pictureLine)
            headingMatch != null -> readHeading(line, headingMatch)
            dividerLine.matches(lineText) -> readDivider(line)
            checkboxMatch != null -> readCheckbox(line, checkboxMatch)
            bulletMatch != null -> {
                val shownMarker = indentOf(bulletMatch.groupValues[1]) + BULLET
                output.indentWrappedRows(listMarkerWidthOf(shownMarker))
                replaceLinePrefix(line, bulletMatch.value.length, shownMarker)
                inlineReader.read(line.start + bulletMatch.value.length, line.end)
            }
            numberMatch != null -> {
                output.indentWrappedRows(listMarkerWidthOf(numberMatch.value))
                inlineReader.read(line.start, line.end)
            }
            else -> inlineReader.read(line.start, line.end)
        }
    }

    /** Shows a heading in its size without the "#" marks. */
    private fun readHeading(line: SourceRange, match: MatchResult) {
        val shownStart = output.shownLength
        val level = match.groupValues[1].length
        replaceLinePrefix(line, match.value.length, "")
        inlineReader.read(line.start + match.value.length, line.end)
        val fontSize = headingFontSizes[level - 1]
        output.styleFrom(shownStart, SpanStyle(fontSize = fontSize.sp, fontWeight = FontWeight.Bold))
        output.addRoomBetweenRows(shownStart, headingRoomFor(level).betweenRows, fontSize)
    }

    /** Shows a picture's caption, or no words when it can't have one; a picture that can't be shown is shown by its name. */
    private fun readPicture(line: SourceRange, pictureLine: PictureLine) {
        val shownPicture = pictureAt(pictureLine.address)
        val caption = pictureLine.caption?.let { range -> SourceRange(line.start + range.start, line.start + range.end) }
        pictures += PreviewPicture(line, output.shownLength, pictureLine.address, caption, shownPicture)
        val hasWords = caption != null && source.substring(caption.start, caption.end).isNotBlank()
        when {
            shownPicture == null || hasWords -> inlineReader.read(line.start, line.end)
            caption != null -> inlineReader.readEmptyCaption(line, caption)
            else -> {
                output.replace(line.start, line.end, "")
                lockedRanges += line
                drawnLines += line
            }
        }
    }

    /** Leaves an empty line where a divider is drawn. */
    private fun readDivider(line: SourceRange) {
        val shownStart = output.shownLength
        output.replace(line.start, line.end, "")
        lockedRanges += line
        drawnLines += line
        decorations += PreviewDecoration.DividerLine(ShownRange(shownStart, shownStart))
    }

    /** Leaves a gap for the checkbox and dims the text of a checked one. */
    private fun readCheckbox(line: SourceRange, match: MatchResult) {
        val indent = indentOf(match.groupValues[1])
        val checkboxOffset = output.shownLength + indent.length
        val isChecked = match.groupValues[2] != " "
        val stateIndex = line.start + match.value.indexOf('[') + 1
        output.indentWrappedRows(listMarkerWidthOf(indent + ICON_GAP))
        replaceLinePrefix(line, match.value.length, indent + ICON_GAP)
        checkboxes += PreviewCheckbox(checkboxOffset, stateIndex, isChecked)
        val textStart = output.shownLength
        inlineReader.read(line.start + match.value.length, line.end)
        if (isChecked) {
            output.styleFrom(textStart, SpanStyle(color = colors.mutedText, textDecoration = TextDecoration.LineThrough))
        }
    }

    /** Shows the lines between two code fences, with the language's name in the empty line above the code. */
    private fun readCodeBlock(firstLineIndex: Int, openingMatch: MatchResult): Int {
        val shownStart = output.shownLength
        val writtenLanguage = openingMatch.groupValues[2].trim().substringBefore(' ')
        val shownLanguage = codeLanguageFor(writtenLanguage)?.displayName ?: writtenLanguage
        val shownLanguageStart = readCodeLanguage(lines[firstLineIndex], shownLanguage)

        val codeStart = output.shownLength
        val closingLineIndex = readCodeLines(firstLineIndex + 1, openingFence = openingMatch.groupValues[1])
        val code = codeBetween(firstLineIndex, closingLineIndex)
        colorCode(code, writtenLanguage, codeStart)

        val isClosed = closingLineIndex < lines.size
        decorations += PreviewDecoration.CodeBox(
            shownRange = ShownRange(shownStart, output.shownLength),
            outerGaps = OuterGaps(above = BOX_OUTER_GAP, below = if (isClosed) BOX_OUTER_GAP else 0f),
            firstTextOffset = if (shownLanguage.isEmpty()) codeStart else shownLanguageStart,
            code = code
        )
        literalRanges += SourceRange(lines[firstLineIndex].start, lines[minOf(closingLineIndex, lines.lastIndex)].end)
        if (!isClosed) return closingLineIndex
        linePairs += LinePair(lines[firstLineIndex], lines[closingLineIndex])
        replaceWholeLine(lines[closingLineIndex], "")
        return closingLineIndex + 1
    }

    /** Shows the language's name in place of the opening fence and returns where it starts on screen. */
    private fun readCodeLanguage(openingLine: SourceRange, shownLanguage: String): Int {
        output.addRoomAbove(openingLine.start, if (shownLanguage.isEmpty()) 0f else CODE_LANGUAGE_ROOM)
        val shownLanguageStart = output.shownLength
        replaceWholeLine(openingLine, shownLanguage)
        output.styleFrom(shownLanguageStart, SpanStyle(color = colors.mutedText, fontSize = codeLanguageFontSize))
        return shownLanguageStart
    }

    /** Shows the lines of code as written and returns the index of the closing fence, or of the end of the file. */
    private fun readCodeLines(firstCodeLineIndex: Int, openingFence: String): Int {
        val codeStart = output.shownLength
        var lineIndex = firstCodeLineIndex
        while (lineIndex < lines.size && !closesCodeBlock(lineIndex, openingFence)) {
            val line = lines[lineIndex]
            output.keep(line.start, line.end)
            keepLineBreak(line)
            lineIndex++
        }
        output.styleFrom(codeStart, codeStyle)
        return lineIndex
    }

    /** Returns the lines between the two fences, or nothing when there are none. */
    private fun codeBetween(openingLineIndex: Int, closingLineIndex: Int): String {
        if (closingLineIndex == openingLineIndex + 1) return ""
        return source.substring(lines[openingLineIndex + 1].start, lines[closingLineIndex - 1].end)
    }

    /** Colors the words of the code by what they mean in its language. */
    private fun colorCode(code: String, writtenLanguage: String, codeStart: Int) {
        for (token in codeTokensFor(code, writtenLanguage)) {
            val tokenStyle = SpanStyle(color = codeColors.getValue(token.kind))
            output.styleRange(codeStart + token.start, codeStart + token.end, tokenStyle)
        }
    }

    /** Whether the line holds only a fence at least as long as the one that opened the code block. */
    private fun closesCodeBlock(lineIndex: Int, openingFence: String): Boolean {
        val lineText = textOf(lines[lineIndex]).trim()
        return lineText.length >= openingFence.length && lineText.all { character -> character == openingFence.first() }
    }

    /** Shows the blocks between two aside tags inside one box, the way Emberr exports its plain callout box. */
    private fun readAside(openingLineIndex: Int, closingLineIndex: Int): Int {
        val shownStart = output.shownLength
        val positionBehindInnerBoxes = decorations.size
        replaceWholeLine(lines[openingLineIndex], "")
        val firstTextOffset = output.shownLength
        val nextLineIndex = readLines(openingLineIndex + 1, closingLineIndex)
        val hasClosingLine = nextLineIndex <= closingLineIndex
        val box = PreviewDecoration.PlainBox(
            shownRange = ShownRange(shownStart, output.shownLength),
            outerGaps = OuterGaps(above = BOX_OUTER_GAP, below = if (hasClosingLine) BOX_OUTER_GAP else 0f),
            firstTextOffset = firstTextOffset
        )
        decorations.add(positionBehindInnerBoxes, box)
        if (!hasClosingLine) return nextLineIndex
        linePairs += LinePair(lines[openingLineIndex], lines[closingLineIndex])
        replaceWholeLine(lines[closingLineIndex], "")
        return closingLineIndex + 1
    }

    /** Finds the closing aside tag, or returns null when it's missing or another box opens first. */
    private fun asideEndIndexFrom(openingLineIndex: Int): Int? {
        for (lineIndex in openingLineIndex + 1 until lines.size) {
            if (isAsideTag(lineIndex, ASIDE_CLOSING_TAG)) return lineIndex
            if (isAsideTag(lineIndex, ASIDE_OPENING_TAG)) return null
        }
        return null
    }

    /** Whether the line holds only the given aside tag. */
    private fun isAsideTag(lineIndex: Int, tag: String): Boolean =
        textOf(lines[lineIndex]).trim().equals(tag, ignoreCase = true)

    /** Shows a callout's title beside its icon and its other lines below, all inside one box. */
    private fun readCallout(firstLineIndex: Int, match: MatchResult): Int {
        val line = lines[firstLineIndex]
        val typeName = match.groupValues[1]
        val calloutType = CalloutType.entries.firstOrNull { it.name.equals(typeName, ignoreCase = true) } ?: CalloutType.NOTE
        val shownStart = output.shownLength
        val hasTitle = line.start + match.value.length < line.end
        val shownTypeName = if (hasTitle) "" else typeName.replaceFirstChar { it.uppercase() }
        var lastLineIndex = firstLineIndex
        while (lastLineIndex + 1 < lines.size && isQuoteLine(lastLineIndex + 1)) lastLineIndex++
        output.addRoomAbove(line.start, BOX_OUTER_GAP + BOX_EDGE_ROOM)
        replaceLinePrefix(line, match.value.length, ICON_GAP + shownTypeName)
        calloutIcons += PreviewCalloutIcon(shownStart, calloutType)
        inlineReader.read(line.start + match.value.length, line.end)
        output.styleFrom(shownStart, SpanStyle(color = calloutType.accentColor(), fontWeight = FontWeight.SemiBold))
        output.addRoomBelow(line.end, if (lastLineIndex == firstLineIndex) BOX_EDGE_ROOM + BOX_OUTER_GAP else textLineRoom.below)
        var shownEnd = output.shownLength
        keepLineBreak(line)

        for (lineIndex in firstLineIndex + 1..lastLineIndex) {
            shownEnd = readQuotedLine(lines[lineIndex], isAtBoxEdge = lineIndex == lastLineIndex)
        }
        decorations += PreviewDecoration.CalloutBox(
            shownRange = ShownRange(shownStart, shownEnd),
            outerGaps = OuterGaps(above = BOX_OUTER_GAP, below = BOX_OUTER_GAP),
            calloutType = calloutType
        )
        return lastLineIndex + 1
    }

    /** Shows quoted lines in italics beside one bar. */
    private fun readQuote(firstLineIndex: Int): Int {
        val shownStart = output.shownLength
        var shownEnd = shownStart
        var lineIndex = firstLineIndex
        while (lineIndex < lines.size && isQuoteLine(lineIndex)) {
            shownEnd = readQuotedLine(lines[lineIndex], isAtBoxEdge = false)
            lineIndex++
        }
        output.styleFrom(shownStart, SpanStyle(fontStyle = FontStyle.Italic))
        decorations += PreviewDecoration.QuoteBar(ShownRange(shownStart, shownEnd))
        return lineIndex
    }

    /** Shows one line without its ">", with any heading or list item inside, and returns where its text ends on screen. */
    private fun readQuotedLine(line: SourceRange, isAtBoxEdge: Boolean): Int {
        val prefixLength = quotePrefix.find(textOf(line))?.value?.length ?: 0
        val lineInside = SourceRange(line.start + prefixLength, line.end)
        val normalRoom = lineRoomFor(textOf(lineInside))
        val room = if (isAtBoxEdge) normalRoom.copy(below = BOX_EDGE_ROOM + BOX_OUTER_GAP) else normalRoom
        readLineWithRoom(line, room) {
            replaceLinePrefix(line, prefixLength, "")
            readSingleLine(lineInside)
        }
        val shownEnd = output.shownLength
        keepLineBreak(line)
        return shownEnd
    }

    /** Leaves tall empty lines where the table and its "New Row" button are drawn, and hides the "---" line. */
    private fun readTable(headerLineIndex: Int): Int {
        val shownStart = output.shownLength
        var nextLineIndex = headerLineIndex + 2
        while (nextLineIndex < lines.size && '|' in textOf(lines[nextLineIndex])) nextLineIndex++
        val lastLine = lines[nextLineIndex - 1]
        val rowLines = listOf(lines[headerLineIndex]) + lines.subList(headerLineIndex + 2, nextLineIndex)

        val sourceRange = SourceRange(lines[headerLineIndex].start, lastLine.end)
        output.replace(sourceRange.start, sourceRange.end, "")
        repeat(rowLines.size + 1) { emptyLineIndex ->
            if (emptyLineIndex > 0) output.replace(sourceRange.end, sourceRange.end, "\n")
            output.addRoomAbove(sourceRange.end, tableRowRoom.above)
            output.replace(sourceRange.end, sourceRange.end, TABLE_LINE_PLACEHOLDER)
            output.addRoomBelow(sourceRange.end, tableRowRoom.below)
        }
        tables += PreviewTable(
            sourceRange = sourceRange,
            sourceText = textOf(sourceRange),
            shownRange = ShownRange(shownStart, output.shownLength),
            rows = rowLines.map { line -> tableCellsOf(line) }
        )
        lockedRanges += sourceRange
        keepLineBreak(lastLine)
        return nextLineIndex
    }

    /** Finds the cells of a table line. */
    private fun tableCellsOf(line: SourceRange): List<PreviewTableCell> =
        tableCellPiecesOf(textOf(line)).map { piece ->
            tableCellIn(SourceRange(line.start + piece.start, line.start + piece.end))
        }

    /** Finds the cell's text between two "|" marks, or the place to type it when the cell is empty. */
    private fun tableCellIn(piece: SourceRange): PreviewTableCell {
        var start = piece.start
        var end = piece.end
        while (start < end && source[start].isWhitespace()) start++
        while (end > start && source[end - 1].isWhitespace()) end--
        if (start == end) {
            val typingPosition = minOf(piece.start + 1, piece.end)
            return PreviewTableCell(SourceRange(typingPosition, typingPosition), "")
        }
        return PreviewTableCell(SourceRange(start, end), source.substring(start, end).replace("\\|", "|"))
    }

    /** Shows other text in place of the marker that starts a line. */
    private fun replaceLinePrefix(line: SourceRange, prefixLength: Int, replacement: String) {
        val prefix = SourceRange(line.start, line.start + prefixLength)
        output.replace(prefix.start, prefix.end, replacement)
        linePrefixes += prefix
    }

    /** Shows other text on a line, or nothing, and makes the cursor skip the line. */
    private fun replaceWholeLine(line: SourceRange, shownText: String) {
        output.replace(line.start, line.end, shownText)
        lockedRanges += line
        keepLineBreak(line)
    }

    /** Shows the line break after a line, which the last line doesn't have. */
    private fun keepLineBreak(line: SourceRange) {
        if (line.end < source.length) output.keep(line.end, line.end + 1)
    }

    /** Whether a table starts here: a row with "|" and a "---" line with as much under it. */
    private fun isTableStart(lineIndex: Int): Boolean {
        val delimiterLine = lines.getOrNull(lineIndex + 1) ?: return false
        if ('|' !in textOf(lines[lineIndex])) return false
        val delimiterText = textOf(delimiterLine)
        return '|' in delimiterText && tableDelimiterLine.matches(delimiterText)
    }

    /** Whether the line starts with ">". */
    private fun isQuoteLine(lineIndex: Int): Boolean = source.startsWith(">", lines[lineIndex].start)

    /** Turns the spaces before a list item into wider ones, two for each level. */
    private fun indentOf(spaces: String): String {
        val tabCount = spaces.count { character -> character == '\t' }
        val spaceCount = spaces.length - tabCount
        return ICON_GAP.repeat(tabCount + spaceCount / SPACES_PER_INDENT)
    }

    /** Returns the file's text in the range. */
    private fun textOf(range: SourceRange): String = source.substring(range.start, range.end)
}

/** Splits the text into lines without their line breaks. */
private fun linesOf(source: String): List<SourceRange> {
    val lines = mutableListOf<SourceRange>()
    var lineStart = 0
    while (true) {
        val lineBreak = source.indexOf('\n', lineStart)
        if (lineBreak == -1) break
        lines += SourceRange(lineStart, lineBreak)
        lineStart = lineBreak + 1
    }
    lines += SourceRange(lineStart, source.length)
    return lines
}
