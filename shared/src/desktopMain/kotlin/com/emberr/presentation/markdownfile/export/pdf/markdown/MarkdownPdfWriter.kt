// Writes a Markdown file as the rows of a PDF, which look like the preview on a light background.
package com.emberr.presentation.markdownfile.export.pdf.markdown

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import com.emberr.domain.code.codeTokensFor
import com.emberr.presentation.markdownfile.editing.columnAlignmentsIn
import com.emberr.presentation.markdownfile.editing.tableCellTextsOf
import com.emberr.presentation.markdownfile.export.pdf.page.PdfMarker
import com.emberr.presentation.markdownfile.export.pdf.page.PdfRowList
import com.emberr.presentation.markdownfile.export.pdf.pictures.PdfIcons
import com.emberr.presentation.markdownfile.export.pdf.pictures.PdfPicture
import com.emberr.presentation.markdownfile.export.pdf.pictures.PdfPictures
import com.emberr.presentation.markdownfile.export.pdf.text.PdfTextLayout
import com.emberr.presentation.markdownfile.export.pdf.text.PdfTextStyle
import com.emberr.presentation.markdownfile.links.LinkTargets
import com.emberr.presentation.markdownfile.links.linkDefinitionIn
import com.emberr.presentation.markdownfile.pictures.PictureLine
import com.emberr.presentation.markdownfile.pictures.TALLEST_PICTURE
import com.emberr.presentation.markdownfile.pictures.pictureLineIn
import com.emberr.presentation.markdownfile.preview.CodeBlock
import com.emberr.presentation.markdownfile.preview.MarkdownLines
import com.emberr.presentation.markdownfile.preview.calloutPrefix
import com.emberr.presentation.markdownfile.preview.calloutTypeFor
import com.emberr.presentation.markdownfile.preview.dividerLine
import com.emberr.presentation.markdownfile.preview.footnoteMarker
import com.emberr.presentation.markdownfile.preview.headingFontSizes
import com.emberr.presentation.markdownfile.preview.headingPrefix
import com.emberr.presentation.markdownfile.preview.headingRoomFor
import com.emberr.presentation.markdownfile.preview.quoteBarColor
import com.emberr.presentation.markdownfile.preview.shownCodeLanguageFor
import com.emberr.presentation.markdownfile.preview.tableCellPreviewOf
import com.emberr.presentation.shared.editor.blockViews.callout.accentColor
import com.emberr.presentation.shared.editor.blockViews.callout.backgroundColor
import com.emberr.presentation.shared.editor.blockViews.code.codeColorsFor

/** How many points one sp of the preview is on paper, where normal text has 11 points instead of 16 sp. */
private const val POINTS_PER_SP = 11f / 16f
private const val CODE_SIZE = 9.5f
private const val LABEL_SIZE = 9f
private const val ROOM_BETWEEN_LINES = 3f
private const val ROOM_AROUND_BOX = 8f
private const val ROOM_AT_BOX_EDGE = 8f
private const val DIVIDER_ROW_HEIGHT = 12f
private const val LINE_THICKNESS = 0.7f
private const val SPACES_FOR_TAB = "    "

/** Writes one file; made for a single use. */
internal class MarkdownPdfWriter(
    markdown: String,
    private val rowList: PdfRowList,
    private val textLayout: PdfTextLayout,
    private val linkTargets: LinkTargets,
    private val pictures: PdfPictures,
    private val icons: PdfIcons
) {
    private val lines = MarkdownLines(markdown)
    private val listItems = PdfListItems(textLayout, icons)
    private val tableWriter = PdfTableWriter(rowList, textLayout, lineColor)
    private val codeColors = codeColorsFor(isDarkTheme = false)

    /** Adds the rows of the whole file; the settings at its start become a code box. */
    fun write() {
        val firstLineIndex = lines.frontMatterEndIndex()
        if (firstLineIndex > 0) addSettings(firstLineIndex)
        addBlocks(firstLineIndex, lines.all.size)
    }

    /** Adds blocks until the end line and returns the first line not added, which is later when the last block runs past the end. */
    private fun addBlocks(firstLineIndex: Int, endLineIndex: Int): Int {
        var lineIndex = firstLineIndex
        while (lineIndex < endLineIndex) lineIndex = addBlockAt(lineIndex)
        return lineIndex
    }

    /** Adds the block that starts on a line and returns the line after it. */
    private fun addBlockAt(lineIndex: Int): Int {
        val lineText = textOf(lineIndex)
        val codeBlock = lines.codeBlockAt(lineIndex)
        val asideClosingIndex = lines.asideClosingIndexFor(lineIndex)
        val callout = calloutPrefix.find(lineText)
        rowList.startLineOfFile(lines.all[lineIndex].start)
        return when {
            callout != null -> addCallout(lineIndex, callout)
            lines.isQuoteLine(lineIndex) -> addQuote(lineIndex)
            codeBlock != null -> {
                addCode(codeBlock, boxColor)
                codeBlock.endIndex
            }
            asideClosingIndex != null -> addAside(lineIndex, asideClosingIndex)
            lines.isTableStart(lineIndex) -> addTable(lineIndex)
            lines.isUnderlinedHeading(lineIndex) -> {
                addHeading(lineText, level = if ('=' in textOf(lineIndex + 1)) 1 else 2)
                lineIndex + 2
            }
            else -> {
                addLine(lineText, paperTextStyle)
                lineIndex + 1
            }
        }
    }

    /** Adds the settings some files start with, in a box. */
    private fun addSettings(endLineIndex: Int) {
        val settings = (0 until endLineIndex).joinToString("\n") { lineIndex -> textOf(lineIndex) }
        addCodeBox(AnnotatedString(withoutTabs(settings)), label = "", textColor = mutedColor, background = boxColor)
    }

    /** Adds the lines between two code fences in a box, colored by what the words mean. */
    private fun addCode(codeBlock: CodeBlock, background: Color) {
        val writtenLanguage = codeBlock.writtenLanguage
        val code = withoutTabs(lines.codeLinesOf(codeBlock).joinToString("\n"))
        val coloredCode = buildAnnotatedString {
            append(code)
            for (token in codeTokensFor(code, writtenLanguage)) {
                addStyle(SpanStyle(color = codeColors.getValue(token.kind)), token.start, token.end)
            }
        }
        addCodeBox(coloredCode, shownCodeLanguageFor(writtenLanguage), textColor = Color.Black, background = background)
    }

    /** Adds a box with the language's name above the code; code keeps its own line breaks. */
    private fun addCodeBox(code: AnnotatedString, label: String, textColor: Color, background: Color) {
        val codeStyle = PdfTextStyle(CODE_SIZE, textColor, isCode = true)
        addBox(background) {
            if (label.isNotEmpty()) {
                rowList.addText(AnnotatedString(label), PdfTextStyle(LABEL_SIZE, mutedColor), staysWithNext = true)
                rowList.addGap(ROOM_BETWEEN_LINES, staysWithNext = true)
            }
            var lineStart = 0
            for (lineText in code.text.split('\n')) {
                val lineEnd = lineStart + lineText.length
                rowList.addText(code.subSequence(lineStart, lineEnd), codeStyle)
                lineStart = lineEnd + 1
            }
        }
    }

    /** Adds the blocks between two aside tags in one box. */
    private fun addAside(openingLineIndex: Int, closingLineIndex: Int): Int {
        var nextLineIndex = closingLineIndex
        addBox(boxColor) { nextLineIndex = addBlocks(openingLineIndex + 1, closingLineIndex) }
        return if (nextLineIndex == closingLineIndex) closingLineIndex + 1 else nextLineIndex
    }

    /** Adds a callout's title beside its icon and its other lines below, in a box of its color. */
    private fun addCallout(firstLineIndex: Int, callout: MatchResult): Int {
        val endLineIndex = lines.quoteEndIndexFrom(firstLineIndex)
        val typeName = callout.groupValues[1]
        val calloutType = calloutTypeFor(typeName)
        val title = textOf(firstLineIndex).substring(callout.value.length)
        val shownTitle = title.ifEmpty { typeName.replaceFirstChar { character -> character.uppercase() } }
        val icon = PdfMarker(ICON_INDENT) { page, left, top, lineHeight ->
            page.drawIcon(icons.iconOf(calloutType), left, top, lineHeight, ICON_SIZE, calloutType.accentColor())
        }
        addBox(calloutType.backgroundColor(boxColor)) {
            val titleStyle = paperTextStyle.copy(color = calloutType.accentColor(), isBold = true)
            rowList.addText(wordsOf(shownTitle), titleStyle, icon, staysWithNext = firstLineIndex + 1 < endLineIndex)
            addQuotedLines(firstLineIndex + 1, endLineIndex, paperTextStyle, codeBackground = Color.White)
        }
        return endLineIndex
    }

    /** Adds quoted lines in italics beside a bar. */
    private fun addQuote(firstLineIndex: Int): Int {
        val endLineIndex = lines.quoteEndIndexFrom(firstLineIndex)
        rowList.insideBox(background = null, barColor = quoteBarColor) {
            addQuotedLines(firstLineIndex, endLineIndex, paperTextStyle.copy(isItalic = true), codeBackground = boxColor)
        }
        return endLineIndex
    }

    /** Adds lines without their ">" marks, with any code and tables between them. */
    private fun addQuotedLines(firstLineIndex: Int, endLineIndex: Int, style: PdfTextStyle, codeBackground: Color) {
        var lineIndex = firstLineIndex
        while (lineIndex < endLineIndex) {
            rowList.startLineOfFile(lines.all[lineIndex].start)
            val codeBlock = lines.codeBlockAt(lineIndex)
            if (codeBlock != null) {
                addCode(codeBlock, codeBackground)
                lineIndex = codeBlock.endIndex
            } else if (lines.isTableStart(lineIndex)) {
                lineIndex = addTable(lineIndex)
            } else {
                addLine(lines.unquotedTextOf(lineIndex), style)
                lineIndex++
            }
        }
    }

    /** Adds a table; rows with too few cells get empty ones. */
    private fun addTable(headerLineIndex: Int): Int {
        val endLineIndex = lines.tableEndIndexFrom(headerLineIndex)
        val rowLineIndexes = listOf(headerLineIndex) + (headerLineIndex + 2 until endLineIndex)
        val cellTexts = rowLineIndexes.map { lineIndex -> tableCellTextsOf(textOf(lineIndex)) }
        val columnCount = cellTexts.maxOf { cells -> cells.size }
        val rows = cellTexts.map { cells -> List(columnCount) { index -> wordsOf(cells.getOrElse(index) { "" }) } }
        rowList.addGap(ROOM_AROUND_BOX)
        tableWriter.write(PdfTable(rows, columnAlignmentsIn(textOf(headerLineIndex + 1))), paperTextStyle)
        rowList.addGap(ROOM_AROUND_BOX)
        return endLineIndex
    }

    /** Adds a picture, heading, divider, link address, footnote, list item or plain line. */
    private fun addLine(lineText: String, style: PdfTextStyle) {
        val pictureLine = pictureLineIn(lineText, linkTargets)
        val picture = if (pictureLine == null) null else pictures.pictureAt(pictureLine.address)
        val heading = headingPrefix.find(lineText)
        when {
            picture != null -> addPicture(picture, captionOn(lineText, pictureLine), style)
            heading != null -> addHeading(lineText.substring(heading.value.length), heading.groupValues[1].length, style)
            dividerLine.matches(lineText) -> addDivider()
            linkDefinitionIn(lineText) != null -> addTextLine(AnnotatedString(lineText), style.copy(color = mutedColor))
            footnoteMarker.containsMatchIn(lineText) -> addFootnote(lineText, style)
            else -> {
                val item = listItems.itemIn(lineText, style)
                if (item == null) addTextLine(wordsOf(lineText), style) else addTextLine(wordsOf(item.text), item.style, item.marker)
            }
        }
    }

    /** Adds a heading in its size, which never stands alone at the bottom of a page. */
    private fun addHeading(headingText: String, level: Int, style: PdfTextStyle = paperTextStyle) {
        val room = headingRoomFor(level)
        val headingStyle = style.copy(size = headingFontSizes[level - 1] * POINTS_PER_SP, isBold = true)
        rowList.addGap(room.above * POINTS_PER_SP)
        rowList.addText(wordsOf(headingText), headingStyle, staysWithNext = true)
        rowList.addGap(room.below * POINTS_PER_SP, staysWithNext = true)
    }

    /** Adds a line across the page. */
    private fun addDivider() {
        val left = rowList.left
        val width = rowList.width
        rowList.addRow(DIVIDER_ROW_HEIGHT) { page, top ->
            page.fillArea(left, top + DIVIDER_ROW_HEIGHT / 2, width, LINE_THICKNESS, lineColor)
        }
    }

    /** Adds a picture at the size it has in the preview, with its caption under it. */
    private fun addPicture(picture: PdfPicture, caption: String, style: PdfTextStyle) {
        val left = rowList.left
        val tallestHeight = TALLEST_PICTURE * POINTS_PER_SP
        val scale = minOf(POINTS_PER_SP, rowList.width / picture.width, tallestHeight / picture.height)
        val width = picture.width * scale
        val height = picture.height * scale
        rowList.addGap(ROOM_BETWEEN_LINES)
        rowList.addRow(height, staysWithNext = caption.isNotBlank()) { page, top -> page.drawPicture(picture, left, top, width, height) }
        rowList.addGap(ROOM_BETWEEN_LINES, staysWithNext = caption.isNotBlank())
        if (caption.isNotBlank()) addTextLine(wordsOf(caption), style)
    }

    /** Returns the caption written on a picture's line, or nothing when it has none. */
    private fun captionOn(lineText: String, pictureLine: PictureLine?): String {
        val range = pictureLine?.caption ?: return ""
        return lineText.substring(range.start, range.end)
    }

    /** Adds a footnote with its name in a muted color. */
    private fun addFootnote(lineText: String, style: PdfTextStyle) {
        val marker = footnoteMarker.find(lineText)?.value.orEmpty()
        val footnote = buildAnnotatedString {
            append(marker)
            addStyle(SpanStyle(color = mutedColor), 0, marker.length)
            append(wordsOf(lineText.substring(marker.length)))
        }
        addTextLine(footnote, style)
    }

    /** Adds a line of text with a little room under it. */
    private fun addTextLine(text: AnnotatedString, style: PdfTextStyle, marker: PdfMarker? = null) {
        rowList.addText(text, style, marker)
        rowList.addGap(ROOM_BETWEEN_LINES)
    }

    /** Adds a filled box with room inside its edges and around it. */
    private fun addBox(background: Color, addRows: () -> Unit) {
        rowList.addGap(ROOM_AROUND_BOX)
        rowList.insideBox(background) {
            rowList.addRow(ROOM_AT_BOX_EDGE, staysWithNext = true) { _, _ -> }
            addRows()
            rowList.addRow(ROOM_AT_BOX_EDGE) { _, _ -> }
        }
        rowList.addGap(ROOM_AROUND_BOX)
    }

    /** Returns text without its marks and with its formatting; every link keeps its address. */
    private fun wordsOf(text: String): AnnotatedString =
        tableCellPreviewOf(withoutTabs(text), paperColors, linkTargets, linkAddressOf = { destination -> destination }).shownText

    /** Returns the text of a line. */
    private fun textOf(lineIndex: Int): String = lines.textOf(lines.all[lineIndex])
}

/** Replaces tabs, which fonts can't write, with spaces. */
internal fun withoutTabs(text: String): String = text.replace("\t", SPACES_FOR_TAB)
