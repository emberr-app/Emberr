package com.emberr.domain.util.export

import com.emberr.domain.model.defaultHighlightColorName
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.html.HtmlGenerator
import org.intellij.markdown.parser.MarkdownParser

private const val CODE_FENCE = "```"
private val yellowHighlight = Regex("""(?<!\\)==(?=\S)(.+?)(?<=\S)(?<!\\)==""")

object MarkdownClipboardHtml {

    fun htmlOf(markdown: String): String? = runCatching {
        val markdownWithHighlightTags = withYellowHighlightsAsTags(MarkdownEmptyLines.withExtraBlankLinesMarked(markdown))
        val flavour = GFMFlavourDescriptor()
        val root = MarkdownParser(flavour).buildMarkdownTreeFromString(markdownWithHighlightTags)
        HtmlGenerator(markdownWithHighlightTags, root, flavour).generateHtml()
    }.getOrNull()

    private fun withYellowHighlightsAsTags(markdown: String): String {
        val background = markdownHighlightBackgroundFor(defaultHighlightColorName) ?: return markdown
        var isInsideCodeBlock = false
        return markdown.lines().joinToString("\n") { line ->
            if (line.trimStart().startsWith(CODE_FENCE)) {
                isInsideCodeBlock = !isInsideCodeBlock
                line
            } else if (isInsideCodeBlock) {
                line
            } else {
                line.replace(yellowHighlight) { match -> "<mark style=\"background: $background\">${match.groupValues[1]}</mark>" }
            }
        }
    }
}
