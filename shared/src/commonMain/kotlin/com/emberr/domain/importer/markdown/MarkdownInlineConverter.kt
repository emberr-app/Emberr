// Turns the inline parts of a Markdown paragraph into styled text, attachments and web images.
package com.emberr.domain.importer.markdown

import com.emberr.domain.importer.ImportLinkResolver
import com.emberr.domain.importer.ImportPaths
import com.emberr.domain.util.export.customColorHexOrNull
import com.emberr.domain.util.export.textColorNameForMarkdownHex
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.flavours.gfm.GFMElementTypes
import org.intellij.markdown.flavours.gfm.GFMTokenTypes

private const val EMBERR_NOTE_LINK_PREFIX = "emberr://note/"
private val charactersThatBreakNoteLinks = Regex("""[\[\]\n]""")

private val htmlTagPattern = Regex("""^<(/?)([a-zA-Z][a-zA-Z0-9]*)([^>]*)>$""")
private val classAttributePattern = Regex("""class\s*=\s*["']([^"']*)["']""")
private val textColorStylePattern = Regex("""(?<![-\w])color\s*:\s*(#[0-9a-fA-F]{6})""")
private val htmlAttributePattern = Regex("""([a-zA-Z_:][-a-zA-Z0-9_:.]*)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'=<>`]+))""")

/** A piece of a paragraph that becomes its own block. */
internal sealed interface InlinePart {
    /** Text with its formatting. */
    data class Words(val styledText: StyledText) : InlinePart
    /** An imported file; plainLinkFileName is the name to show when the text only links to it. */
    data class Attachment(val relativePath: String, val plainLinkFileName: String? = null) : InlinePart
    /** A picture to download from its web address. */
    data class WebImage(val url: String, val altText: String) : InlinePart
}

/** The media of an HTML tag, and the text shown when it can't be used. */
internal class HtmlMedia(val part: InlinePart?, val fallbackText: String)

/** Reads an img or iframe tag, or returns null for other tags and tags without a source. */
internal fun htmlMediaOf(tagName: String, tagAttributes: String, linkResolver: ImportLinkResolver): HtmlMedia? {
    val attributes = htmlAttributesOf(tagAttributes)
    val source = attributes["src"]?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return when (tagName.lowercase()) {
        "img" -> {
            val altText = attributes["alt"].orEmpty().trim()
            val fileName = if (isExternalDestination(source)) "" else internalPathOf(source).substringAfterLast('/')
            HtmlMedia(imagePartOf(source, altText, linkResolver), fallbackText = altText.ifEmpty { fileName })
        }
        "iframe" -> HtmlMedia(part = null, fallbackText = source)
        else -> null
    }
}

/** Returns the tag's attributes by lowercase name, with escapes decoded. */
private fun htmlAttributesOf(tagAttributes: String): Map<String, String> =
    htmlAttributePattern.findAll(tagAttributes).associate { match ->
        val (name, doubleQuotedValue, singleQuotedValue, unquotedValue) = match.destructured
        name.lowercase() to decodeMarkdownEscapes(doubleQuotedValue + singleQuotedValue + unquotedValue)
    }

/** Returns the web image or attachment a picture points to, or null when there is none. */
private fun imagePartOf(destination: String, altText: String, linkResolver: ImportLinkResolver): InlinePart? {
    val webAddress = webAddressOf(destination)
    return when {
        webAddress != null -> InlinePart.WebImage(webAddress, altText)
        isExternalDestination(destination) -> null
        else -> attachmentPathOf(destination, linkResolver)?.let(InlinePart::Attachment)
    }
}

/** Returns the link's text when it is a file name of the same type, or else the attachment's own name. */
private fun plainLinkFileNameOf(labelText: String, attachmentPath: String): String {
    val fileName = attachmentPath.substringAfterLast('/')
    val extension = fileName.substringAfterLast('.', missingDelimiterValue = "")
    val label = labelText.trim()
    return if (extension.isNotEmpty() && label.endsWith(".$extension", ignoreCase = true)) label else fileName
}

/** Returns the imported attachment at the destination, or null when there is none. */
private fun attachmentPathOf(destination: String, linkResolver: ImportLinkResolver): String? =
    internalPathOf(destination).takeIf { it.isNotEmpty() }?.let(linkResolver::attachmentPathFor)

/** Writes a link to a note the way Emberr saves it inside text. */
internal fun noteLinkText(shownText: String, noteId: String): String {
    val safeText = shownText.replace(charactersThatBreakNoteLinks, " ").trim()
    return "[$safeText]($EMBERR_NOTE_LINK_PREFIX$noteId)"
}

/** Converts inline Markdown; keepsLinksAsText leaves only the words of media and note links, for table cells, which can't show them. */
internal class MarkdownInlineConverter(
    private val document: MarkdownDocument,
    private val linkResolver: ImportLinkResolver,
    private val inlineTags: MutableCollection<String>,
    private val keepsLinksAsText: Boolean = false,
    private val keepsEmberrNoteLinks: Boolean = false
) {

    private val parts = mutableListOf<InlinePart>()
    private var words = StyledTextBuilder()
    private var htmlStyle = CharacterStyle()
    private val openSpanTextColorNames = mutableListOf<String?>()

    /** Converts the nodes into text and media, in their order in the paragraph. */
    fun convert(nodes: List<ASTNode>): List<InlinePart> {
        nodes.forEach { node -> visit(node, CharacterStyle()) }
        finishWords()
        return parts.toList()
    }

    /** Adds one node in the style of the nodes around it. */
    private fun visit(node: ASTNode, style: CharacterStyle) {
        when (node.type) {
            MarkdownElementTypes.STRONG -> visitAll(node.children.drop(2).dropLast(2), style.copy(bold = true))
            MarkdownElementTypes.EMPH -> visitAll(node.children.drop(1).dropLast(1), style.copy(italic = true))
            GFMElementTypes.STRIKETHROUGH -> visitAll(
                node.children.dropWhile { it.type == GFMTokenTypes.TILDE }.dropLastWhile { it.type == GFMTokenTypes.TILDE },
                style.copy(strikeThrough = true)
            )
            MarkdownElementTypes.CODE_SPAN -> appendCodeSpan(node, style)
            MarkdownElementTypes.INLINE_LINK,
            MarkdownElementTypes.FULL_REFERENCE_LINK,
            MarkdownElementTypes.SHORT_REFERENCE_LINK -> visitLink(node, style)
            MarkdownElementTypes.AUTOLINK, GFMTokenTypes.GFM_AUTOLINK -> appendLiteral(document.destinationOf(node).orEmpty(), style)
            MarkdownElementTypes.IMAGE -> visitImage(node, style)
            GFMElementTypes.INLINE_MATH, GFMElementTypes.BLOCK_MATH -> appendLiteral(document.textOf(node), style)
            MarkdownTokenTypes.HTML_TAG -> applyHtmlTag(document.textOf(node), style)
            MarkdownTokenTypes.EOL -> appendLiteral("\n", style)
            MarkdownTokenTypes.HARD_LINE_BREAK, MarkdownTokenTypes.BLOCK_QUOTE -> Unit
            else -> if (node.children.isEmpty()) appendSourceText(node, style) else visitAll(node.children, style)
        }
    }

    /** Adds several nodes in the same style. */
    private fun visitAll(nodes: List<ASTNode>, style: CharacterStyle) {
        nodes.forEach { node -> visit(node, style) }
    }

    /** Adds a link as a web address, an attachment, a note link, or only its label when its target is unknown. */
    private fun visitLink(linkNode: ASTNode, style: CharacterStyle) {
        val destination = document.destinationOf(linkNode)
        if (destination == null) {
            appendSourceText(linkNode, style)
            return
        }

        if (keepsEmberrNoteLinks && destination.startsWith(EMBERR_NOTE_LINK_PREFIX)) {
            appendLiteral(document.textOf(linkNode), style)
            return
        }

        val labelNodes = document.labelNodesOf(linkNode)
        if (isExternalDestination(destination)) {
            val labelText = document.plainTextOf(labelNodes)
            if (labelText.isBlank()) {
                appendLiteral(destination, style)
            } else {
                visitAll(labelNodes, style)
                if (!isSameAddress(labelText, destination)) appendLiteral(" ($destination)", style)
            }
            return
        }

        val attachmentPath = attachmentPathOf(destination, linkResolver)
        if (attachmentPath != null) {
            val labelText = document.plainTextOf(labelNodes)
            addMedia(InlinePart.Attachment(attachmentPath, plainLinkFileName = plainLinkFileNameOf(labelText, attachmentPath)), labelText, style)
            return
        }

        val notePath = internalPathOf(destination)
        val noteId = noteIdFor(notePath)
        if (noteId != null) {
            val shownText = document.plainTextOf(labelNodes).ifBlank { ImportPaths.noteTitleOf(notePath) }
            appendLiteral(noteLinkText(shownText, noteId), style)
        } else {
            visitAll(labelNodes, style)
        }
    }

    /** Returns the imported note a link points to, or null where note links can't be shown. */
    private fun noteIdFor(linkTarget: String): String? {
        if (keepsLinksAsText || linkTarget.isEmpty()) return null
        return linkResolver.noteIdFor(linkTarget)
    }

    /** Adds a picture, or its text when the picture isn't part of the import. */
    private fun visitImage(imageNode: ASTNode, style: CharacterStyle) {
        val linkNode = imageNode.children.firstOrNull { it.type in linkNodeTypes }
        val destination = linkNode?.let(document::destinationOf)
        if (linkNode == null || destination == null) {
            appendSourceText(imageNode, style)
            return
        }

        val altText = document.plainTextOf(document.labelNodesOf(linkNode))
        val imagePart = imagePartOf(destination, altText, linkResolver)
        when {
            imagePart != null -> addMedia(imagePart, altText, style)
            isExternalDestination(destination) -> appendLiteral(altText, style)
            else -> appendSourceText(imageNode, style)
        }
    }

    /** Adds inline code as plain text without its backticks and padding. */
    private fun appendCodeSpan(codeSpan: ASTNode, style: CharacterStyle) {
        val code = codeSpan.children.drop(1).dropLast(1)
            .joinToString("") { child -> document.textOf(child) }
            .replace('\n', ' ')
        val withoutPadding = if (code.length >= 2 && code.startsWith(' ') && code.endsWith(' ') && code.isNotBlank()) {
            code.substring(1, code.length - 1)
        } else {
            code
        }
        appendLiteral(withoutPadding, style)
    }

    /** Turns formatting on or off for the text after an HTML tag, or adds its line break or media. */
    private fun applyHtmlTag(tag: String, style: CharacterStyle) {
        val match = htmlTagPattern.matchEntire(tag.trim()) ?: return
        val isOpening = match.groupValues[1].isEmpty()
        when (match.groupValues[2].lowercase()) {
            "br" -> appendLiteral("\n", style)
            "u", "ins" -> htmlStyle = htmlStyle.copy(underline = isOpening)
            "b", "strong" -> htmlStyle = htmlStyle.copy(bold = isOpening)
            "i", "em" -> htmlStyle = htmlStyle.copy(italic = isOpening)
            "s", "del", "strike" -> htmlStyle = htmlStyle.copy(strikeThrough = isOpening)
            "mark" -> htmlStyle = htmlStyle.copy(
                highlight = isOpening,
                highlightColorName = if (isOpening) highlightColorNameIn(match.groupValues[3]) else null
            )
            "span" -> {
                if (isOpening) {
                    openSpanTextColorNames += textColorNameIn(match.groupValues[3]) ?: htmlStyle.textColorName
                } else {
                    openSpanTextColorNames.removeLastOrNull()
                }
                htmlStyle = htmlStyle.copy(textColorName = openSpanTextColorNames.lastOrNull())
            }
            "img", "iframe" -> addHtmlMedia(match.groupValues[2], match.groupValues[3], style)
        }
    }

    /** Adds the media of an HTML tag, or its text when it can't be used. */
    private fun addHtmlMedia(tagName: String, tagAttributes: String, style: CharacterStyle) {
        val media = htmlMediaOf(tagName, tagAttributes, linkResolver) ?: return
        val mediaPart = media.part
        if (mediaPart != null) addMedia(mediaPart, media.fallbackText, style) else appendLiteral(media.fallbackText, style)
    }

    /** Returns the highlight color named in a mark tag's class. */
    private fun highlightColorNameIn(tagAttributes: String): String? =
        classAttributePattern.find(tagAttributes)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }?.let { className ->
            customColorHexOrNull(className) ?: className.lowercase()
        }

    /** Returns the text color that matches the hex color in a span tag's style. */
    private fun textColorNameIn(tagAttributes: String): String? =
        textColorStylePattern.find(tagAttributes)?.groupValues?.get(1)?.let(::textColorNameForMarkdownHex)

    /** Adds the media as its own part, or only its label where media can't be shown. */
    private fun addMedia(part: InlinePart, labelText: String, style: CharacterStyle) {
        if (keepsLinksAsText) {
            appendLiteral(labelText, style)
            return
        }
        finishWords()
        parts += part
    }

    /** Adds the node as written, so its Markdown markers are read later. */
    private fun appendSourceText(node: ASTNode, style: CharacterStyle) {
        words.appendMarkdown(document.textOf(node), style.combinedWith(htmlStyle))
    }

    /** Adds text whose characters are never read as Markdown. */
    private fun appendLiteral(text: String, style: CharacterStyle) {
        words.appendLiteral(text, style.combinedWith(htmlStyle))
    }

    /** Ends the current run of text and adds it to the parts. */
    private fun finishWords() {
        val finishedParts = if (keepsLinksAsText) {
            listOf(InlinePart.Words(words.build(::noteIdFor))).filter { it.styledText.text.isNotEmpty() }
        } else {
            words.buildAroundAttachmentEmbeds(linkResolver::attachmentPathFor, ::noteIdFor)
        }
        finishedParts.forEach { part -> if (part is InlinePart.Words) inlineTags += part.styledText.tags }
        parts += finishedParts
        words = StyledTextBuilder()
    }
}
