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
import com.emberr.domain.model.CalloutType
import com.emberr.presentation.markdownfile.editing.columnAlignmentsIn
import com.emberr.presentation.markdownfile.editing.tableCellPiecesOf
import com.emberr.presentation.markdownfile.links.LinkTargets
import com.emberr.presentation.markdownfile.links.linkDefinitionIn
import com.emberr.presentation.markdownfile.links.openableAddressOf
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

/** The text sizes of the six heading levels, in sp. */
internal val headingFontSizes = listOf(32f, 24f, 20f, 16f, 16f, 16f)

/** Turns Markdown into its preview; pictures that aren't found show as names, and tables without a layout get rows of one line. */
fun markdownPreviewOf(
    source: String,
    colors: MarkdownPreviewColors,
    listMarkerWidthOf: (String) -> TextUnit = { 0.sp },
    pictureAt: (address: String) -> ShownPicture? = { null },
    isStartOfFile: Boolean = true,
    linkTargets: LinkTargets = LinkTargets(),
    tableLayoutOf: (rows: List<List<PreviewTableCell>>, isInQuote: Boolean) -> TableLayout? = { _, _ -> null }
): MarkdownPreview =
    MarkdownPreviewReader(source, colors, listMarkerWidthOf, pictureAt, linkTargets, tableLayoutOf).read(isStartOfFile)

/** Turns the text of a table cell into its preview, where only formatting inside the line counts. */
fun tableCellPreviewOf(
    source: String,
    colors: MarkdownPreviewColors,
    linkTargets: LinkTargets = LinkTargets(),
    linkAddressOf: (destination: String) -> String? = { destination -> openableAddressOf(destination) }
): MarkdownPreview {
    val output = PreviewTextBuilder(source)
    val inlineReader = InlinePreviewReader(source, output, colors, linkTargets, linkAddressOf = linkAddressOf)
    inlineReader.read(0, source.length)
    return textOnlyPreview(output, inlineReader.markers, inlineReader.formatRanges)
}

/** Shows text exactly as written, for files that aren't Markdown. */
fun plainTextPreviewOf(source: String): MarkdownPreview {
    val output = PreviewTextBuilder(source)
    output.keep(0, source.length)
    return textOnlyPreview(output, inlineMarkers = emptyList(), inlineFormats = emptyList())
}

/** Shows Markdown exactly as written, with only its links in color; they don't open, so a click can put the cursor in them. */
fun writtenMarkdownPreviewOf(source: String, colors: MarkdownPreviewColors, linkTargets: LinkTargets): MarkdownPreview {
    val output = PreviewTextBuilder(source)
    val inlineReader = InlinePreviewReader(source, output, colors, linkTargets, showsTextAsWritten = true)
    val lines = MarkdownLines(source)
    for ((lineIndex, line) in lines.all.withIndex()) {
        val unquotedText = lines.unquotedTextOf(lineIndex)
        val textStart = line.end - unquotedText.length
        val linkDefinition = linkDefinitionIn(unquotedText)
        output.keep(line.start, textStart)
        if (linkDefinition == null) {
            inlineReader.read(textStart, line.end)
        } else {
            inlineReader.keepLinkDefinitionAsWritten(SourceRange(textStart, line.end), linkDefinition)
        }
        val nextLineStart = minOf(line.end + 1, source.length)
        output.keep(line.end, nextLineStart)
    }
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
        literalRanges = emptyList(),
        underlinedHeadings = emptyList()
    )

/** Returns how deep a list item is, from the spaces before it. */
internal fun listLevelOf(spaces: String): Int {
    val tabCount = spaces.count { character -> character == '\t' }
    val spaceCount = spaces.length - tabCount
    return tabCount + spaceCount / SPACES_PER_INDENT
}

/** Returns the kind of callout with a name, which is a note when Emberr doesn't know it. */
internal fun calloutTypeFor(typeName: String): CalloutType =
    CalloutType.entries.firstOrNull { type -> type.name.equals(typeName, ignoreCase = true) } ?: CalloutType.NOTE

/** Returns the full name of a code language, or its written name when Emberr doesn't know it. */
internal fun shownCodeLanguageFor(writtenLanguage: String): String =
    codeLanguageFor(writtenLanguage)?.displayName ?: writtenLanguage

/** The line after a part of a quote that was read, and where that part ends on screen. */
private class QuotedBlock(val endLineIndex: Int, val shownEnd: Int)

/** Reads one text; made for a single use. */
private class MarkdownPreviewReader(
    private val source: String,
    private val colors: MarkdownPreviewColors,
    private val listMarkerWidthOf: (String) -> TextUnit,
    private val pictureAt: (address: String) -> ShownPicture?,
    private val linkTargets: LinkTargets,
    private val tableLayoutOf: (rows: List<List<PreviewTableCell>>, isInQuote: Boolean) -> TableLayout?
) {

    private val markdownLines = MarkdownLines(source)
    private val lines: List<SourceRange> = markdownLines.all
    private val output = PreviewTextBuilder(source)
    private val decorations = mutableListOf<PreviewDecoration>()
    private val checkboxes = mutableListOf<PreviewCheckbox>()
    private val calloutIcons = mutableListOf<PreviewCalloutIcon>()
    private val tables = mutableListOf<PreviewTable>()
    private val pictures = mutableListOf<PreviewPicture>()
    private val linePrefixes = mutableListOf<SourceRange>()
    private val inlineReader = InlinePreviewReader(source, output, colors, linkTargets)
    private val lockedRanges = mutableListOf<SourceRange>()
    private val linePairs = mutableListOf<LinePair>()
    private val drawnLines = mutableListOf<SourceRange>()
    private val literalRanges = mutableListOf<SourceRange>()
    private val underlinedHeadings = mutableListOf<UnderlinedHeading>()

    private val codeColors = codeColorsFor(colors.isDarkTheme)
    private val codeStyle = SpanStyle(fontFamily = FontFamily.Monospace)

    /** Reads every line and returns the finished preview; only the start of a file can hold settings. */
    fun read(isStartOfFile: Boolean): MarkdownPreview {
        val firstLineIndex = if (isStartOfFile) readFrontMatter() else 0
        readLines(firstLineIndex, lines.size)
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
            literalRanges = literalRanges,
            underlinedHeadings = underlinedHeadings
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
        val length = markdownLines.frontMatterLength()
        if (length == 0) return 0
        val textEnd = if (source[length - 1] == '\n') length - 1 else length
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
        return markdownLines.frontMatterEndIndex()
    }

    /** Reads the block that starts on the line and returns the index of the line after it. */
    private fun readBlockAt(lineIndex: Int): Int {
        val lineText = textOf(lines[lineIndex])
        val codeBlock = markdownLines.codeBlockAt(lineIndex)
        val calloutMatch = calloutPrefix.find(lineText)
        val asideClosingIndex = markdownLines.asideClosingIndexFor(lineIndex)
        return when {
            calloutMatch != null -> readCallout(lineIndex, calloutMatch)
            markdownLines.isQuoteLine(lineIndex) -> readQuote(lineIndex)
            codeBlock != null -> {
                readCodeBlock(codeBlock, BoxPlace.PAGE)
                codeBlock.endIndex
            }
            asideClosingIndex != null -> readAside(lineIndex, asideClosingIndex)
            markdownLines.isTableStart(lineIndex) -> {
                val endLineIndex = markdownLines.tableEndIndexFrom(lineIndex)
                readTable(lineIndex, endLineIndex)
                endLineIndex
            }
            markdownLines.isUnderlinedHeading(lineIndex) -> readUnderlinedHeading(lineIndex)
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
        val pictureLine = pictureLineIn(lineText, linkTargets)
        val shownPicture = pictureLine?.let { line -> pictureAt(line.address) }
        if (pictureLine != null && shownPicture != null) return pictureRoomFor(shownPicture.height, pictureLine.caption != null)
        val headingMatch = headingPrefix.find(lineText) ?: return textLineRoom
        return headingRoomFor(headingMatch.groupValues[1].length)
    }

    /** Reads a picture, heading, divider, list item, link address, footnote or plain line, without its line break. */
    private fun readSingleLine(line: SourceRange) {
        val lineText = textOf(line)
        val pictureLine = pictureLineIn(lineText, linkTargets)
        val headingMatch = headingPrefix.find(lineText)
        val checkboxMatch = checkboxPrefix.find(lineText)
        val bulletMatch = bulletPrefix.find(lineText)
        val numberMatch = numberedMarker.find(lineText)
        val linkDefinition = linkDefinitionIn(lineText)
        val footnoteMatch = footnoteMarker.find(lineText)
        when {
            pictureLine != null -> readPicture(line, pictureLine)
            headingMatch != null -> readHeading(line, headingMatch)
            dividerLine.matches(lineText) -> readDivider(line)
            linkDefinition != null -> inlineReader.readLinkDefinition(line, linkDefinition)
            footnoteMatch != null -> inlineReader.readFootnote(line, footnoteMatch.value.length)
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
        styleHeadingFrom(shownStart, level)
    }

    /** Shows a title in its size and hides the "===" or "---" line under it. */
    private fun readUnderlinedHeading(titleLineIndex: Int): Int {
        val title = lines[titleLineIndex]
        val underline = lines[titleLineIndex + 1]
        val level = if ('=' in textOf(underline)) 1 else 2
        readLineWithRoom(title, headingRoomFor(level)) {
            val shownStart = output.shownLength
            inlineReader.read(title.start, title.end)
            styleHeadingFrom(shownStart, level)
        }
        if (underline.end == source.length) {
            output.hideEndFrom(title.end)
        } else {
            keepLineBreak(title)
            output.replace(underline.start, underline.end + 1, "")
        }
        lockedRanges += underline
        underlinedHeadings += UnderlinedHeading(title, underline)
        return titleLineIndex + 2
    }

    /** Makes the text shown from a position on look like a heading. */
    private fun styleHeadingFrom(shownStart: Int, level: Int) {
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

    /** Shows code with its language's name in the empty line above it, and returns where the box ends on screen. */
    private fun readCodeBlock(codeBlock: CodeBlock, place: BoxPlace, roomBelow: Float = 0f): Int {
        val shownStart = output.shownLength
        val openingLine = lines[codeBlock.openingIndex]
        val shownLanguage = shownCodeLanguageFor(codeBlock.writtenLanguage)
        val shownLanguageStart = readCodeLanguage(openingLine, shownLanguage)

        val codeStart = output.shownLength
        readCodeLines(codeBlock)
        val code = markdownLines.codeLinesOf(codeBlock).joinToString("\n")
        colorCode(code, codeBlock.writtenLanguage, codeStart)

        val shownEnd = output.shownLength
        decorations += PreviewDecoration.CodeBox(
            shownRange = ShownRange(shownStart, shownEnd),
            outerGaps = OuterGaps(above = BOX_OUTER_GAP, below = if (codeBlock.isClosed) BOX_OUTER_GAP + roomBelow else 0f),
            firstTextOffset = if (shownLanguage.isEmpty()) codeStart else shownLanguageStart,
            code = code,
            place = place
        )
        literalRanges += SourceRange(openingLine.start, lines[codeBlock.endIndex - 1].end)
        if (codeBlock.isClosed) {
            val closingLine = lines[codeBlock.closingIndex]
            linePairs += LinePair(openingLine, closingLine)
            replaceWholeLine(closingLine, "", roomBelow)
        }
        return shownEnd
    }

    /** Shows the language's name in place of the opening fence and returns where it starts on screen. */
    private fun readCodeLanguage(openingLine: SourceRange, shownLanguage: String): Int {
        output.addRoomAbove(openingLine.start, if (shownLanguage.isEmpty()) 0f else CODE_LANGUAGE_ROOM)
        val shownLanguageStart = output.shownLength
        replaceWholeLine(openingLine, shownLanguage)
        output.styleFrom(shownLanguageStart, SpanStyle(color = colors.mutedText, fontSize = codeLanguageFontSize))
        return shownLanguageStart
    }

    /** Shows the lines of code as written, without the ">" marks of the quote they are in. */
    private fun readCodeLines(codeBlock: CodeBlock) {
        val shownStart = output.shownLength
        for (lineIndex in codeBlock.codeIndexes) {
            val line = lines[lineIndex]
            val codeStart = markdownLines.codeStartOn(lineIndex, codeBlock)
            if (codeStart > line.start) replaceLinePrefix(line, codeStart - line.start, "")
            output.keep(codeStart, line.end)
            keepLineBreak(line)
        }
        output.styleFrom(shownStart, codeStyle)
    }

    /** Colors the words of the code by what they mean in its language. */
    private fun colorCode(code: String, writtenLanguage: String, codeStart: Int) {
        for (token in codeTokensFor(code, writtenLanguage)) {
            val tokenStyle = SpanStyle(color = codeColors.getValue(token.kind))
            output.styleRange(codeStart + token.start, codeStart + token.end, tokenStyle)
        }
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

    /** Shows a callout's title beside its icon and its other lines below, all inside one box. */
    private fun readCallout(firstLineIndex: Int, match: MatchResult): Int {
        val line = lines[firstLineIndex]
        val typeName = match.groupValues[1]
        val calloutType = calloutTypeFor(typeName)
        val shownStart = output.shownLength
        val positionBehindInnerBoxes = decorations.size
        val hasTitle = line.start + match.value.length < line.end
        val shownTypeName = if (hasTitle) "" else typeName.replaceFirstChar { it.uppercase() }
        val lastLineIndex = markdownLines.quoteEndIndexFrom(firstLineIndex) - 1
        output.addRoomAbove(line.start, BOX_OUTER_GAP + BOX_EDGE_ROOM)
        replaceLinePrefix(line, match.value.length, ICON_GAP + shownTypeName)
        calloutIcons += PreviewCalloutIcon(shownStart, calloutType)
        inlineReader.read(line.start + match.value.length, line.end)
        output.styleFrom(shownStart, SpanStyle(color = calloutType.accentColor(), fontWeight = FontWeight.SemiBold))
        output.addRoomBelow(line.end, if (lastLineIndex == firstLineIndex) BOX_EDGE_ROOM + BOX_OUTER_GAP else textLineRoom.below)
        var shownEnd = output.shownLength
        keepLineBreak(line)

        if (lastLineIndex > firstLineIndex) {
            shownEnd = readQuotedLines(firstLineIndex + 1, lastLineIndex + 1, BoxPlace.CALLOUT)
        }
        val box = PreviewDecoration.CalloutBox(
            shownRange = ShownRange(shownStart, shownEnd),
            outerGaps = OuterGaps(above = BOX_OUTER_GAP, below = BOX_OUTER_GAP),
            calloutType = calloutType
        )
        decorations.add(positionBehindInnerBoxes, box)
        return lastLineIndex + 1
    }

    /** Shows quoted lines in italics beside one bar. */
    private fun readQuote(firstLineIndex: Int): Int {
        val shownStart = output.shownLength
        val endLineIndex = markdownLines.quoteEndIndexFrom(firstLineIndex)
        val shownEnd = readQuotedLines(firstLineIndex, endLineIndex, BoxPlace.QUOTE)
        decorations += PreviewDecoration.QuoteBar(ShownRange(shownStart, shownEnd))
        return endLineIndex
    }

    /** Shows the lines of a quote or callout, with any code and tables between them, and returns where the last one ends on screen. */
    private fun readQuotedLines(firstLineIndex: Int, endLineIndex: Int, place: BoxPlace): Int {
        val calloutEndIndex = if (place == BoxPlace.CALLOUT) endLineIndex else null
        var shownEnd = output.shownLength
        var lineIndex = firstLineIndex
        while (lineIndex < endLineIndex) {
            val block = readQuotedBlockAt(lineIndex, place, calloutEndIndex)
            shownEnd = block.shownEnd
            lineIndex = block.endLineIndex
        }
        return shownEnd
    }

    /** Shows the code, table or line that starts on a quoted line, with more room below it when it is the last one in a callout. */
    private fun readQuotedBlockAt(lineIndex: Int, place: BoxPlace, calloutEndIndex: Int?): QuotedBlock {
        val codeBlock = markdownLines.codeBlockAt(lineIndex)
        if (codeBlock != null) {
            val roomBelow = if (codeBlock.endIndex == calloutEndIndex) NESTED_BOX_GAP else 0f
            return QuotedBlock(codeBlock.endIndex, readCodeBlock(codeBlock, place, roomBelow))
        }
        if (markdownLines.isTableStart(lineIndex)) {
            val tableEndIndex = markdownLines.tableEndIndexFrom(lineIndex)
            val roomBelow = if (tableEndIndex == calloutEndIndex) NESTED_BOX_GAP + BOX_OUTER_GAP else 0f
            return QuotedBlock(tableEndIndex, readTable(lineIndex, tableEndIndex, roomBelow))
        }
        val isAtBoxEdge = lineIndex + 1 == calloutEndIndex
        return QuotedBlock(lineIndex + 1, readQuotedLine(lines[lineIndex], isAtBoxEdge, isItalic = place == BoxPlace.QUOTE))
    }

    /** Shows one line without its ">", with any heading or list item inside, and returns where its text ends on screen. */
    private fun readQuotedLine(line: SourceRange, isAtBoxEdge: Boolean, isItalic: Boolean): Int {
        val shownStart = output.shownLength
        val prefixLength = quoteMarksOf(textOf(line)).length
        val lineInside = SourceRange(line.start + prefixLength, line.end)
        val normalRoom = lineRoomFor(textOf(lineInside))
        val room = if (isAtBoxEdge) normalRoom.copy(below = BOX_EDGE_ROOM + BOX_OUTER_GAP) else normalRoom
        readLineWithRoom(line, room) {
            replaceLinePrefix(line, prefixLength, "")
            readSingleLine(lineInside)
        }
        if (isItalic) output.styleFrom(shownStart, SpanStyle(fontStyle = FontStyle.Italic))
        val shownEnd = output.shownLength
        keepLineBreak(line)
        return shownEnd
    }

    /** Leaves tall empty lines where the table and its "New Row" button are drawn, and returns where the last one ends on screen. */
    private fun readTable(headerLineIndex: Int, endLineIndex: Int, roomBelow: Float = 0f): Int {
        val shownStart = output.shownLength
        val lastLine = lines[endLineIndex - 1]
        val rowLines = listOf(lines[headerLineIndex]) + lines.subList(headerLineIndex + 2, endLineIndex)
        val rows = rowLines.map { line -> tableCellsOf(line) }
        val layout = tableLayoutOf(rows, markdownLines.isQuoteLine(headerLineIndex))

        val sourceRange = SourceRange(lines[headerLineIndex].start, lastLine.end)
        output.replace(sourceRange.start, sourceRange.end, "")
        repeat(rows.size + 1) { emptyLineIndex ->
            val extraRoom = if (layout == null || emptyLineIndex == rows.size) 0f else layout.extraHeightOf(emptyLineIndex)
            if (emptyLineIndex > 0) output.replace(sourceRange.end, sourceRange.end, "\n")
            output.addRoomAbove(sourceRange.end, tableRowRoom.above + extraRoom)
            output.replace(sourceRange.end, sourceRange.end, TABLE_LINE_PLACEHOLDER)
            val isLastEmptyLine = emptyLineIndex == rows.size
            output.addRoomBelow(sourceRange.end, tableRowRoom.below + if (isLastEmptyLine) roomBelow else 0f)
        }
        val shownEnd = output.shownLength
        tables += PreviewTable(
            sourceRange = sourceRange,
            sourceText = textOf(sourceRange),
            shownRange = ShownRange(shownStart, shownEnd),
            rows = rows,
            columnAlignments = columnAlignmentsIn(textOf(lines[headerLineIndex + 1])),
            layout = layout,
            linkTargets = linkTargets,
            roomBelow = roomBelow
        )
        lockedRanges += sourceRange
        keepLineBreak(lastLine)
        return shownEnd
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
    private fun replaceWholeLine(line: SourceRange, shownText: String, roomBelow: Float = 0f) {
        output.replace(line.start, line.end, shownText)
        if (roomBelow > 0f) output.addRoomBelow(line.end, roomBelow)
        lockedRanges += line
        keepLineBreak(line)
    }

    /** Shows the line break after a line, which the last line doesn't have. */
    private fun keepLineBreak(line: SourceRange) {
        if (line.end < source.length) output.keep(line.end, line.end + 1)
    }

    /** Turns the spaces before a list item into wider ones, two for each level. */
    private fun indentOf(spaces: String): String = ICON_GAP.repeat(listLevelOf(spaces))

    /** Returns the text in the range. */
    private fun textOf(range: SourceRange): String = markdownLines.textOf(range)
}
