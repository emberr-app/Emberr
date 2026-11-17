package com.emberr.domain.importer.html

import com.emberr.domain.model.InlineSpan
import com.emberr.domain.util.export.InlineMarkdownFormatter
import com.emberr.domain.util.export.MARKDOWN_EMPTY_LINE
import com.emberr.domain.util.export.NON_BREAKING_SPACE
import com.emberr.domain.util.export.codeFenceFor
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

private val skippedTags = setOf("head", "script", "style", "title", "meta", "link", "img", "svg", "picture", "video", "audio", "iframe", "button", "noscript")
private val headingTags = setOf("h1", "h2", "h3", "h4", "h5", "h6")
private val inlineTagsThatMayCarryHighlight = setOf("span", "mark", "font", "b", "strong", "i", "em", "u", "ins", "s", "strike", "del", "a", "code", "sub", "sup", "small")
private val whitespaceRun = Regex("\\s+")

object PastedHtmlToMarkdown {

    fun markdownOf(html: String): String? {
        val writer = MarkdownLineWriter()
        writer.visitChildren(Jsoup.parse(html).body(), InlineStyle(), BlockContext())
        writer.finishLine()
        return writer.markdownIfFormatted()
    }
}

private data class InlineStyle(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strikeThrough: Boolean = false,
    val highlightColorName: String? = null
)

private data class BlockContext(val listDepth: Int = 0, val quoteDepth: Int = 0)

private sealed interface LineKind {
    data object Paragraph : LineKind
    data object EmptyLine : LineKind
    data class Heading(val level: Int) : LineKind
    data class ListItem(val isOrdered: Boolean, val number: Int, val depth: Int, val checked: Boolean? = null) : LineKind
}

private class MarkdownLineWriter {
    private val finishedLines = mutableListOf<Pair<LineKind?, String>>()
    private var kind: LineKind = LineKind.Paragraph
    private var quoteDepth = 0
    private val text = StringBuilder()
    private val spans = mutableListOf<InlineSpan>()
    private var foundFormatting = false
    private var isInsideTableCell = false

    fun visitChildren(element: Element, style: InlineStyle, context: BlockContext) {
        element.childNodes().forEach { child -> visit(child, style, context) }
    }

    private fun visit(node: Node, style: InlineStyle, context: BlockContext) {
        when (node) {
            is TextNode -> appendText(node.wholeText, style, context)
            is Element -> visitElement(node, style, context)
        }
    }

    private fun visitElement(element: Element, parentStyle: InlineStyle, context: BlockContext) {
        val tag = element.normalName()
        if (tag in skippedTags) return
        val style = styleOf(element, parentStyle)
        when {
            isInsideTableCell && (tag == "br" || element.isBlock) -> {
                appendText(" ", style, context)
                visitChildren(element, style, context)
            }
            tag == "br" -> if (text.isBlank()) addEmptyLine(context) else finishLine()
            tag == "hr" -> {
                finishLine()
                addLine(null, "---")
                foundFormatting = true
            }
            tag in headingTags -> {
                startLine(LineKind.Heading(tag.last().digitToInt()), context)
                visitChildren(element, style, context)
                finishLine()
                foundFormatting = true
            }
            tag == "ul" || tag == "ol" -> visitList(element, style, context, isOrdered = tag == "ol")
            tag == "blockquote" -> {
                finishLine()
                visitChildren(element, style, context.copy(quoteDepth = context.quoteDepth + 1))
                finishLine()
                foundFormatting = true
            }
            tag == "pre" -> {
                finishLine()
                val code = element.wholeText().trimEnd('\n')
                val fence = codeFenceFor(code)
                addLine(null, "$fence\n$code\n$fence")
                foundFormatting = true
            }
            tag == "table" -> visitTable(element, style, context)
            tag == "input" && element.attr("type").equals("checkbox", ignoreCase = true) -> markLineAsTask(element.hasAttr("checked"))
            element.attr("role") == "checkbox" -> {
                markLineAsTask(element.attr("aria-checked") == "true")
                visitChildren(element, style, context)
            }
            tag == "a" -> visitLink(element, style, context)
            element.isBlock -> {
                if (text.isNotBlank()) finishLine()
                quoteDepth = context.quoteDepth
                if (holdsOnlyASpace(element)) addEmptyLine(context)
                visitChildren(element, style, context)
                finishLine()
            }
            else -> visitChildren(element, style, context)
        }
    }

    private fun visitList(list: Element, style: InlineStyle, context: BlockContext, isOrdered: Boolean) {
        finishLine()
        var number = list.attr("start").toIntOrNull() ?: 1
        list.children().filter { it.normalName() == "li" }.forEach { listItem ->
            startLine(LineKind.ListItem(isOrdered, number, context.listDepth), context)
            if (listItem.attr("role") == "checkbox") markLineAsTask(listItem.attr("aria-checked") == "true")
            visitChildren(listItem, styleOf(listItem, style), context.copy(listDepth = context.listDepth + 1))
            finishLine()
            number++
        }
        foundFormatting = true
    }

    private fun visitTable(table: Element, style: InlineStyle, context: BlockContext) {
        finishLine()
        val cellsByRow = rowsOf(table).map { row -> row.children().filter { it.normalName() == "td" || it.normalName() == "th" } }
        if (isSimpleGrid(cellsByRow)) {
            addLine(null, markdownTableOf(cellsByRow, style))
            foundFormatting = true
            return
        }
        cellsByRow.forEach { cells ->
            startLine(LineKind.Paragraph, context)
            cells.forEachIndexed { index, cell ->
                if (index > 0) appendText(" | ", InlineStyle(), context)
                isInsideTableCell = true
                visitChildren(cell, styleOf(cell, style), context)
                isInsideTableCell = false
            }
            finishLine()
        }
    }

    private fun rowsOf(table: Element): List<Element> = table.children().flatMap { child ->
        when (child.normalName()) {
            "tr" -> listOf(child)
            "thead", "tbody", "tfoot" -> child.children().filter { it.normalName() == "tr" }
            else -> emptyList()
        }
    }

    private fun isSimpleGrid(cellsByRow: List<List<Element>>): Boolean {
        val columnCount = cellsByRow.firstOrNull()?.size ?: return false
        if (cellsByRow.size < 2 || columnCount < 2) return false
        return cellsByRow.all { cells ->
            cells.size == columnCount && cells.all { cell ->
                spanOf(cell, "colspan") == 1 && spanOf(cell, "rowspan") == 1 && cell.selectFirst("table") == null
            }
        }
    }

    private fun spanOf(cell: Element, attribute: String): Int = cell.attr(attribute).toIntOrNull() ?: 1

    private fun markdownTableOf(cellsByRow: List<List<Element>>, style: InlineStyle): String {
        val columnCount = cellsByRow.first().size
        val rowLines = cellsByRow.map { cells ->
            cells.joinToString(" | ", prefix = "| ", postfix = " |") { cell -> markdownOfCell(cell, style) }
        }
        val separatorLine = List(columnCount) { "---" }.joinToString(" | ", prefix = "| ", postfix = " |")
        return (listOf(rowLines.first(), separatorLine) + rowLines.drop(1)).joinToString("\n")
    }

    private fun markdownOfCell(cell: Element, style: InlineStyle): String {
        val cellWriter = MarkdownLineWriter()
        cellWriter.isInsideTableCell = true
        cellWriter.visitChildren(cell, styleOf(cell, style), BlockContext())
        return cellWriter.markdownOfCurrentLine().replace("|", "\\|")
    }

    private fun markdownOfCurrentLine(): String {
        val lineText = text.toString().trimEnd()
        val lineSpans = spans.mapNotNull { span ->
            val end = span.end.coerceAtMost(lineText.length)
            if (span.start >= end) null else span.copy(end = end)
        }
        return InlineMarkdownFormatter.toMarkdown(lineText, lineSpans)
    }

    private fun visitLink(link: Element, style: InlineStyle, context: BlockContext) {
        val labelStart = text.length
        visitChildren(link, style, context)
        val address = link.attr("href").trim()
        val label = text.substring(labelStart).trim()
        val isWebAddress = address.startsWith("http://") || address.startsWith("https://") || address.startsWith("mailto:")
        if (!isWebAddress) return
        when {
            label.isEmpty() -> appendText(address, InlineStyle(), context)
            label != address && label != address.removePrefix("mailto:") -> {
                appendText(" ($address)", InlineStyle(), context)
                foundFormatting = true
            }
        }
    }

    private fun markLineAsTask(isChecked: Boolean) {
        val currentKind = kind
        kind = if (currentKind is LineKind.ListItem) currentKind.copy(checked = isChecked) else LineKind.ListItem(false, 1, 0, isChecked)
        foundFormatting = true
    }

    private fun startLine(lineKind: LineKind, context: BlockContext) {
        finishLine()
        kind = lineKind
        quoteDepth = context.quoteDepth
    }

    private fun appendText(rawText: String, style: InlineStyle, context: BlockContext) {
        val collapsed = rawText.replace(whitespaceRun, " ")
        val textToAdd = if (text.isEmpty() || text.last() == ' ') collapsed.trimStart() else collapsed
        if (textToAdd.isEmpty()) return
        if (text.isEmpty()) quoteDepth = context.quoteDepth
        val start = text.length
        text.append(textToAdd)
        val hasStyle = style.bold || style.italic || style.underline || style.strikeThrough || style.highlightColorName != null
        if (!hasStyle) return
        foundFormatting = true
        spans += InlineSpan(
            start = start,
            end = text.length,
            bold = style.bold,
            italic = style.italic,
            strikeThrough = style.strikeThrough,
            underline = style.underline,
            highlight = style.highlightColorName != null,
            highlightColorName = style.highlightColorName
        )
    }

    fun finishLine() {
        if (text.isNotBlank()) {
            val quotePrefix = "> ".repeat(quoteDepth)
            addLine(kind, quotePrefix + prefixOf(kind) + markdownOfCurrentLine())
            if (quoteDepth > 0) foundFormatting = true
        }
        text.clear()
        spans.clear()
        kind = LineKind.Paragraph
    }

    private fun addLine(lineKind: LineKind?, line: String) {
        finishedLines += lineKind to line
    }

    private fun addEmptyLine(context: BlockContext) {
        if (kind == LineKind.Paragraph && context.quoteDepth == 0 && finishedLines.isNotEmpty()) addLine(LineKind.EmptyLine, MARKDOWN_EMPTY_LINE)
    }

    private fun holdsOnlyASpace(element: Element): Boolean {
        val wholeText = element.wholeText()
        return NON_BREAKING_SPACE in wholeText && wholeText.isBlank() && element.selectFirst("br, img") == null
    }

    private fun prefixOf(lineKind: LineKind): String = when (lineKind) {
        LineKind.Paragraph, LineKind.EmptyLine -> ""
        is LineKind.Heading -> "#".repeat(lineKind.level) + " "
        is LineKind.ListItem -> {
            val marker = if (lineKind.isOrdered) "${lineKind.number}. " else "- "
            val checkbox = when (lineKind.checked) {
                true -> "[x] "
                false -> "[ ] "
                null -> ""
            }
            "    ".repeat(lineKind.depth) + marker + checkbox
        }
    }

    fun markdownIfFormatted(): String? {
        val lines = finishedLines.dropLastWhile { (lineKind, _) -> lineKind == LineKind.EmptyLine }
        val keepsEmptyLines = lines.any { (lineKind, _) -> lineKind == LineKind.EmptyLine }
        if (!(foundFormatting || keepsEmptyLines) || lines.isEmpty()) return null
        return buildString {
            lines.forEachIndexed { index, (lineKind, line) ->
                if (index > 0) {
                    val previousKind = lines[index - 1].first
                    append(if (lineKind is LineKind.ListItem && previousKind is LineKind.ListItem) "\n" else "\n\n")
                }
                append(line)
            }
        }
    }

    private fun styleOf(element: Element, parentStyle: InlineStyle): InlineStyle {
        val tag = element.normalName()
        var style = when (tag) {
            "b", "strong" -> parentStyle.copy(bold = true)
            "i", "em" -> parentStyle.copy(italic = true)
            "u", "ins" -> parentStyle.copy(underline = true)
            "s", "strike", "del" -> parentStyle.copy(strikeThrough = true)
            "mark" -> parentStyle.copy(highlightColorName = parentStyle.highlightColorName ?: "yellow")
            else -> parentStyle
        }
        val declarations = cssDeclarationsOf(element.attr("style"))
        declarations["font-weight"]?.let { weight ->
            style = style.copy(bold = weight == "bold" || weight == "bolder" || (weight.toIntOrNull() ?: 0) >= 600)
        }
        declarations["font-style"]?.let { fontStyle -> style = style.copy(italic = fontStyle == "italic" || fontStyle == "oblique") }
        (declarations["text-decoration"] ?: declarations["text-decoration-line"])?.let { decoration ->
            if ("underline" in decoration) style = style.copy(underline = true)
            if ("line-through" in decoration) style = style.copy(strikeThrough = true)
        }
        if (tag in inlineTagsThatMayCarryHighlight) {
            (declarations["background-color"] ?: declarations["background"])?.let { background ->
                PastedHighlightColors.nearestHighlightColorName(background)?.let { colorName ->
                    style = style.copy(highlightColorName = colorName)
                }
            }
        }
        return style
    }

    private fun cssDeclarationsOf(styleAttribute: String): Map<String, String> =
        styleAttribute.split(';').mapNotNull { declaration ->
            val name = declaration.substringBefore(':', "").trim().lowercase()
            val value = declaration.substringAfter(':', "").trim().lowercase()
            if (name.isEmpty() || value.isEmpty()) null else name to value
        }.toMap()
}
