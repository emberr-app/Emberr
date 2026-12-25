// Reads text, links and labels from a parsed Markdown document, and tells the kinds of link destinations apart.
package com.emberr.domain.importer.markdown

import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.ast.findChildOfType
import org.intellij.markdown.ast.getTextInNode
import org.intellij.markdown.flavours.gfm.GFMTokenTypes
import org.intellij.markdown.parser.LinkMap

private val urlSchemeAtStart = Regex("^[a-zA-Z][a-zA-Z0-9+.-]+:")
private val standaloneWikiLinkPattern = Regex("""^(!?)\[\[([^\[\]\n]+)]]$""")
private val markupTokenTypes = setOf(
    MarkdownTokenTypes.EMPH,
    MarkdownTokenTypes.BACKTICK,
    MarkdownTokenTypes.HTML_TAG,
    GFMTokenTypes.TILDE
)

internal val linkNodeTypes = setOf(
    MarkdownElementTypes.INLINE_LINK,
    MarkdownElementTypes.FULL_REFERENCE_LINK,
    MarkdownElementTypes.SHORT_REFERENCE_LINK,
    MarkdownElementTypes.AUTOLINK,
    GFMTokenTypes.GFM_AUTOLINK
)

/** Reads the parts of a parsed document from its source text. */
internal class MarkdownDocument(private val text: CharSequence, private val linkMap: LinkMap) {

    /** Returns the node exactly as written. */
    fun textOf(node: ASTNode): String = node.getTextInNode(text).toString()

    /** Returns where the link points, or null when the node isn't a complete link. */
    fun destinationOf(linkNode: ASTNode): String? = when (linkNode.type) {
        MarkdownElementTypes.INLINE_LINK ->
            linkNode.findChildOfType(MarkdownElementTypes.LINK_DESTINATION)
                ?.let { destination -> cleanInlineDestination(textOf(destination)) }
                ?: ""
        MarkdownElementTypes.FULL_REFERENCE_LINK, MarkdownElementTypes.SHORT_REFERENCE_LINK ->
            linkNode.findChildOfType(MarkdownElementTypes.LINK_LABEL)
                ?.let { label -> textOf(label) }
                ?.takeUnless(::isFootnoteLabel)
                ?.let { label -> linkMap.getLinkInfo(label) }
                ?.destination
                ?.toString()
        MarkdownElementTypes.AUTOLINK -> textOf(linkNode).removeSurrounding("<", ">")
        GFMTokenTypes.GFM_AUTOLINK -> textOf(linkNode)
        else -> null
    }

    /** Returns the nodes between the link's square brackets. */
    fun labelNodesOf(linkNode: ASTNode): List<ASTNode> {
        val labelHolder = linkNode.findChildOfType(MarkdownElementTypes.LINK_TEXT)
            ?: linkNode.findChildOfType(MarkdownElementTypes.LINK_LABEL)
            ?: return emptyList()
        return labelHolder.children.withoutSurroundingBrackets()
    }

    /** Returns the text of the nodes without Markdown markers. */
    fun plainTextOf(nodes: List<ASTNode>): String {
        val builder = StyledTextBuilder()
        /** Adds the text at the ends of the node's tree, skipping markers. */
        fun appendLeaves(node: ASTNode) {
            if (node.children.isEmpty()) {
                if (node.type !in markupTokenTypes) builder.appendMarkdown(textOf(node), CharacterStyle())
            } else {
                node.children.forEach { child -> appendLeaves(child) }
            }
        }
        nodes.forEach { node -> appendLeaves(node) }
        return builder.build(noteIdFor = { null }).text
    }

    /** Removes spaces, angle brackets and escapes around a destination. */
    private fun cleanInlineDestination(rawDestination: String): String {
        val trimmed = rawDestination.trim()
        val withoutAngleBrackets = if (trimmed.startsWith('<') && trimmed.endsWith('>')) {
            trimmed.substring(1, trimmed.length - 1)
        } else {
            trimmed
        }
        return decodeMarkdownEscapes(withoutAngleBrackets)
    }

    /** Drops the square brackets at both ends. */
    private fun List<ASTNode>.withoutSurroundingBrackets(): List<ASTNode> {
        val withoutOpening = if (firstOrNull()?.type == MarkdownTokenTypes.LBRACKET) drop(1) else this
        return if (withoutOpening.lastOrNull()?.type == MarkdownTokenTypes.RBRACKET) withoutOpening.dropLast(1) else withoutOpening
    }
}

/** An Obsidian link like [[Note#Heading|shown text]], where an embed starts with "!". */
internal class WikiLink(val target: String, private val alias: String?, val isEmbed: Boolean, private val innerText: String) {

    val shownText: String
        get() = when {
            !isEmbed && alias != null -> alias
            target.isNotEmpty() -> target
            else -> innerText.trim().removePrefix("#")
        }

    companion object {
        /** Reads the text between the double brackets. */
        fun fromInnerText(innerText: String, isEmbed: Boolean) = WikiLink(
            target = innerText.substringBefore('|').substringBefore('#').trim(),
            alias = innerText.substringAfter('|', missingDelimiterValue = "").trim().takeIf { it.isNotEmpty() },
            isEmbed = isEmbed,
            innerText = innerText
        )

        /** Returns the link when it is all the paragraph holds, or null. */
        fun standaloneIn(paragraphText: String): WikiLink? =
            standaloneWikiLinkPattern.matchEntire(paragraphText.trim())?.let { match ->
                fromInnerText(match.groupValues[2], isEmbed = match.groupValues[1] == "!")
            }
    }
}

/** Tells whether the label belongs to a footnote, like [^1]. */
internal fun isFootnoteLabel(label: String): Boolean = label.startsWith("[^")

/** Tells whether the destination is an address outside the import, such as a website or an email. */
internal fun isExternalDestination(destination: String): Boolean =
    destination.startsWith("www.", ignoreCase = true) || urlSchemeAtStart.containsMatchIn(destination)

/** Returns the full web address, or null when the destination isn't a website. */
internal fun webAddressOf(destination: String): String? = when {
    destination.startsWith("http://", ignoreCase = true) || destination.startsWith("https://", ignoreCase = true) -> destination
    destination.startsWith("www.", ignoreCase = true) -> "https://$destination"
    else -> null
}

/** Tells whether the label is the address itself, with or without its beginning. */
internal fun isSameAddress(label: String, address: String): Boolean =
    label == address || listOf("https://", "http://", "mailto:").any { prefix -> prefix + label == address }

/** Returns the file path in the destination, without its heading and with %20-style codes decoded. */
internal fun internalPathOf(destination: String): String = percentDecode(destination.substringBefore('#')).trim()

/** Turns codes like %20 back into characters, leaving broken codes as they are. */
internal fun percentDecode(text: String): String {
    if ('%' !in text) return text

    val output = StringBuilder()
    val pendingBytes = mutableListOf<Byte>()
    /** Adds the decoded bytes as text; one character can take several bytes. */
    fun flushPendingBytes() {
        if (pendingBytes.isEmpty()) return
        output.append(pendingBytes.toByteArray().decodeToString())
        pendingBytes.clear()
    }

    var index = 0
    while (index < text.length) {
        val highDigit = if (text[index] == '%') text.getOrNull(index + 1)?.digitToIntOrNull(16) else null
        val lowDigit = if (highDigit != null) text.getOrNull(index + 2)?.digitToIntOrNull(16) else null
        if (highDigit != null && lowDigit != null) {
            pendingBytes += (highDigit * 16 + lowDigit).toByte()
            index += 3
        } else {
            flushPendingBytes()
            output.append(text[index])
            index++
        }
    }
    flushPendingBytes()
    return output.toString()
}
