package com.emberr.domain.util.export

import com.emberr.domain.model.defaultHighlightColorName
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.html.HtmlGenerator
import org.intellij.markdown.parser.CancellationToken
import org.intellij.markdown.parser.MarkdownParser

private val yellowHighlight = Regex("""(?<!\\)==(?=\S)(.+?)(?<=\S)(?<!\\)==""")

object MarkdownClipboardHtml {

    fun htmlOf(markdown: String): String? = runCatching {
        val markdownWithHighlightTags = withYellowHighlightsAsTags(MarkdownEmptyLines.withExtraBlankLinesMarked(markdown))
        val markdownToParse: CharSequence = markdownWithHighlightTags
        val flavour = GFMFlavourDescriptor()
        val root = MarkdownParser(flavour, cancellationToken = CancellationToken.NonCancellable).buildMarkdownTreeFromString(markdownToParse)
        HtmlGenerator(markdownWithHighlightTags, root, flavour).generateHtml()
    }.getOrNull()

    private fun withYellowHighlightsAsTags(markdown: String): String {
        val background = markdownHighlightBackgroundFor(defaultHighlightColorName) ?: return markdown
        val codeFences = CodeFenceTracker()
        return markdown.lines().joinToString("\n") { line ->
            val wasInsideCodeBlock = codeFences.isInsideCodeBlock
            codeFences.readLine(line)
            if (wasInsideCodeBlock || codeFences.isInsideCodeBlock) {
                line
            } else {
                line.replace(yellowHighlight) { match -> "<mark style=\"background: $background\">${match.groupValues[1]}</mark>" }
            }
        }
    }
}
