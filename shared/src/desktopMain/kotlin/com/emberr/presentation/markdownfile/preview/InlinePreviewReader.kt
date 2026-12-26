// Works out how formatting inside a line is shown: bold, links, colors and the like, without their markers.
package com.emberr.presentation.markdownfile.preview

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.emberr.domain.util.export.customColorHexOrNull
import com.emberr.domain.util.export.textColorNameForMarkdownHex
import com.emberr.presentation.markdownfile.links.LinkDefinition
import com.emberr.presentation.markdownfile.links.LinkTargets
import com.emberr.presentation.markdownfile.links.footnoteAddressOf
import com.emberr.presentation.markdownfile.links.openableAddressOf
import com.emberr.presentation.markdownfile.links.wikiLinkAddressOf
import com.emberr.ui.theme.noteHighlightColorFor
import com.emberr.ui.theme.noteTextColorFor

private const val WHOLE_MATCH = 0

private val escapePattern = Regex("""\\([!-/:-@\[-`{-~])""")
private val doubleBacktickCodePattern = Regex("""(?<!`)``(?!`)(.+?)(?<!`)``(?!`)""")
private val codePattern = Regex("""(?<!`)`([^`]+)`(?!`)""")
private val linkedImagePattern = Regex("""\[!\[([^\[\]]+)]\([^()]*\)]\(([^()\s]+)\)""")
private val namedImagePattern = Regex("""!\[([^\[\]]+)]\([^()]*\)""")
private val unnamedImagePattern = Regex("""!\[]\((?:[^()]*/)?([^()/]+)\)""")
private val linkPattern = Regex("""\[([^\[\]]+)]\(([^()\s]*(?:\([^()\s]*\)[^()\s]*)*)(?:\s+"[^"]*")?\)""")
private val footnotePattern = Regex(FOOTNOTE_REFERENCE)
private val referenceLinkPattern = Regex("""(?<![!\]])\[([^\[\]]+)](?:\[([^\[\]]*)]|(?![\[(]))""")
private val namedWikiLinkPattern = Regex("""!?\[\[[^\[\]|]+\|([^\[\]|]+)]]""")
private val wikiLinkPattern = Regex("""!?\[\[([^\[\]|]+)]]""")
private val bracketedAddressPattern = Regex("""<(https?://[^\s<>]+)>""")
private val addressPattern = Regex("""https?://[^\s<>()\[\]]*[^\s<>()\[\].,;:!?'"*_~=]""")
private val textColorPattern = Regex("""<span style="color:\s*(#[0-9A-Fa-f]{6});?">(.+?)</span>""")
private val coloredHighlightPattern = Regex("""<mark class="([^"]+)"[^<>]*>(.+?)</mark>""")
private val underlinePattern = Regex("""<u>(.+?)</u>""")
private val htmlPattern = Regex("""<!--.*?-->|</?[A-Za-z][^<>]*>""")
private val boldItalicPattern = Regex("""\*\*\*(?=[^\s*])(.+?)(?<=\S)\*\*\*""")
private val boldPattern = Regex("""\*\*(?=[^\s*])(.+?)(?<=\S)\*\*(?!\*(?!\*))""")
private val italicPattern = Regex("""(?<!\*)\*(?=[^\s*])([^*]+?)(?<=\S)\*(?!\*)""")
private val underscoreBoldPattern = Regex("""(?<![\w])__(?=[^\s_])(.+?)(?<=\S)__(?![\w])""")
private val underscoreItalicPattern = Regex("""(?<![\w])_(?=[^\s_])([^_]+?)(?<=\S)_(?![\w])""")
private val strikethroughPattern = Regex("""~~(?=\S)(.+?)(?<=\S)~~""")
private val highlightPattern = Regex("""==(?=\S)(.+?)(?<=\S)==""")

/** One kind of formatting; only lines containing the hint are searched for it, and shownGroup is the part of a match that stays visible. */
private class InlineFormat(
    val hint: String,
    val pattern: Regex,
    val shownGroup: Int = 1,
    val canHoldOtherFormats: Boolean = true,
    val isFootnote: Boolean = false,
    val addressIn: (MatchResult) -> String? = { null },
    val canUseMatch: (MatchResult) -> Boolean = { true },
    val styleOf: (MatchResult) -> SpanStyle?
) {
    /** Finds the next place with this formatting, skipping text that only looks like it. */
    fun nextMatchIn(text: String, position: Int): MatchResult? = pattern.findAll(text, position).firstOrNull(canUseMatch)
}

/** Adds formatted text to the output and remembers which markers it hid. */
internal class InlinePreviewReader(
    private val source: String,
    private val output: PreviewTextBuilder,
    private val colors: MarkdownPreviewColors,
    linkTargets: LinkTargets
) {

    val markers = mutableListOf<SourceRange>()
    val formatRanges = mutableListOf<InlineFormatRange>()

    private val formats = inlineFormatsWith(colors, linkTargets)

    /** Shows part of a line without the marks around its formatted words. */
    fun read(start: Int, end: Int) {
        val text = source.substring(start, end)
        val possibleFormats = formats.filter { format -> format.hint in text }
        var position = 0
        while (position < text.length) {
            val nextMatch = possibleFormats
                .mapNotNull { format -> format.nextMatchIn(text, position)?.let { match -> format to match } }
                .minByOrNull { (_, match) -> match.range.first }
            if (nextMatch == null) break
            val (format, match) = nextMatch
            output.keep(start + position, start + match.range.first)
            readMatch(format, match, start)
            position = match.range.last + 1
        }
        output.keep(start + position, end)
    }

    /** Hides a picture's line except for its caption, which is still empty or only has spaces. */
    fun readEmptyCaption(line: SourceRange, caption: SourceRange) {
        val opening = SourceRange(line.start, caption.start)
        val closing = SourceRange(caption.end, line.end)
        formatRanges += InlineFormatRange(opening, closing)
        hideMarker(opening)
        output.keep(caption.start, caption.end)
        hideMarker(closing)
    }

    /** Shows a line that gives a link its address as it is written, with the address as a link. */
    fun readLinkDefinition(line: SourceRange, definition: LinkDefinition) {
        val addressStart = line.start + definition.textBeforeAddress.length
        val addressEnd = addressStart + definition.writtenAddress.length
        keepStyled(line.start, addressStart, SpanStyle(color = colors.mutedText))
        val shownAddressStart = output.shownLength
        keepStyled(addressStart, addressEnd, SpanStyle(color = colors.link))
        openableAddressOf(definition.address)?.let { address -> output.linkFrom(shownAddressStart, address) }
        keepStyled(addressEnd, line.end, SpanStyle(color = colors.mutedText))
    }

    /** Shows a footnote with a muted "[^1]:", and the formatting of its words. */
    fun readFootnote(line: SourceRange, markerLength: Int) {
        val wordsStart = line.start + markerLength
        keepStyled(line.start, wordsStart, SpanStyle(color = colors.mutedText))
        read(wordsStart, line.end)
    }

    /** Shows text as it is written, in one style. */
    private fun keepStyled(start: Int, end: Int, style: SpanStyle) {
        val shownStart = output.shownLength
        output.keep(start, end)
        output.styleFrom(shownStart, style)
    }

    /** Hides the marks on both sides of a match and styles the text between them. */
    private fun readMatch(format: InlineFormat, match: MatchResult, textStart: Int) {
        val shownRange = match.groups[format.shownGroup]?.range ?: match.range
        val shownTextStart = textStart + shownRange.first
        val shownTextEnd = textStart + shownRange.last + 1
        val outputStart = output.shownLength

        val opening = SourceRange(textStart + match.range.first, shownTextStart)
        val closing = SourceRange(shownTextEnd, textStart + match.range.last + 1)
        if (opening.start < opening.end) formatRanges += InlineFormatRange(opening, closing, format.isFootnote)
        hideMarker(opening)
        if (format.canHoldOtherFormats) read(shownTextStart, shownTextEnd) else output.keep(shownTextStart, shownTextEnd)
        format.styleOf(match)?.let { style -> output.styleFrom(outputStart, style) }
        if (format.isFootnote) output.raiseFrom(outputStart)
        format.addressIn(match)?.let { address -> output.linkFrom(outputStart, address) }
        hideMarker(closing)
    }

    /** Hides one marker, if there is one. */
    private fun hideMarker(marker: SourceRange) {
        if (marker.start == marker.end) return
        output.replace(marker.start, marker.end, "")
        markers += marker
    }
}

/** Lists every format; when two start at the same place, the earlier one in the list wins. */
private fun inlineFormatsWith(colors: MarkdownPreviewColors, linkTargets: LinkTargets): List<InlineFormat> {
    val codeStyle = SpanStyle(fontFamily = FontFamily.Monospace, background = colors.codeBackground)
    val linkStyle = SpanStyle(color = colors.link)
    val mutedStyle = SpanStyle(color = colors.mutedText)
    val boldStyle = SpanStyle(fontWeight = FontWeight.Bold)
    val italicStyle = SpanStyle(fontStyle = FontStyle.Italic)
    val defaultHighlightStyle = SpanStyle(background = noteHighlightColorFor(null, colors.isDarkTheme))

    return listOf(
        InlineFormat("\\", escapePattern, canHoldOtherFormats = false) { null },
        InlineFormat("``", doubleBacktickCodePattern, canHoldOtherFormats = false) { codeStyle },
        InlineFormat("`", codePattern, canHoldOtherFormats = false) { codeStyle },
        InlineFormat(
            hint = "[![",
            pattern = linkedImagePattern,
            canHoldOtherFormats = false,
            addressIn = { match -> openableAddressOf(match.groupValues[2]) }
        ) { linkStyle },
        InlineFormat("![", namedImagePattern, canHoldOtherFormats = false) { mutedStyle },
        InlineFormat("![", unnamedImagePattern, canHoldOtherFormats = false) { mutedStyle },
        InlineFormat(
            hint = "[[",
            pattern = namedWikiLinkPattern,
            canHoldOtherFormats = false,
            addressIn = { match -> wikiLinkAddressOf(match.value) }
        ) { linkStyle },
        InlineFormat(
            hint = "[[",
            pattern = wikiLinkPattern,
            canHoldOtherFormats = false,
            addressIn = { match -> wikiLinkAddressOf(match.value) }
        ) { linkStyle },
        InlineFormat("](", linkPattern, addressIn = { match -> openableAddressOf(match.groupValues[2]) }) { linkStyle },
        InlineFormat(
            hint = "[^",
            pattern = footnotePattern,
            canHoldOtherFormats = false,
            isFootnote = true,
            addressIn = { match -> footnoteAddressOf(match.groupValues[1]) },
            canUseMatch = { match -> linkTargets.hasFootnote(match.groupValues[1]) }
        ) { linkStyle },
        InlineFormat(
            hint = "[",
            pattern = referenceLinkPattern,
            addressIn = { match -> definedAddressOf(match, linkTargets)?.let { address -> openableAddressOf(address) } },
            canUseMatch = { match -> definedAddressOf(match, linkTargets) != null }
        ) { linkStyle },
        InlineFormat(
            hint = "<http",
            pattern = bracketedAddressPattern,
            canHoldOtherFormats = false,
            addressIn = { match -> match.groupValues[1] }
        ) { linkStyle },
        InlineFormat(
            hint = "http",
            pattern = addressPattern,
            shownGroup = WHOLE_MATCH,
            canHoldOtherFormats = false,
            addressIn = { match -> match.value }
        ) { linkStyle },
        InlineFormat("<span", textColorPattern, shownGroup = 2) { match -> textColorStyleFor(match.groupValues[1], colors) },
        InlineFormat("<mark", coloredHighlightPattern, shownGroup = 2) { match ->
            highlightStyleFor(match.groupValues[1], colors)
        },
        InlineFormat("<u>", underlinePattern) { SpanStyle(textDecoration = TextDecoration.Underline) },
        InlineFormat("<", htmlPattern, shownGroup = WHOLE_MATCH, canHoldOtherFormats = false) { mutedStyle },
        InlineFormat("***", boldItalicPattern) { boldStyle.merge(italicStyle) },
        InlineFormat("**", boldPattern) { boldStyle },
        InlineFormat("*", italicPattern) { italicStyle },
        InlineFormat("__", underscoreBoldPattern) { boldStyle },
        InlineFormat("_", underscoreItalicPattern) { italicStyle },
        InlineFormat("~~", strikethroughPattern) { SpanStyle(textDecoration = TextDecoration.LineThrough) },
        InlineFormat("==", highlightPattern) { defaultHighlightStyle }
    )
}

/** Finds the address of a link written as "[words][name]", or as "[name][]" or "[name]" when its words are the name. */
private fun definedAddressOf(match: MatchResult, linkTargets: LinkTargets): String? {
    val words = match.groupValues[1]
    val name = match.groupValues[2]
    return linkTargets.addressFor(name.ifBlank { words })
}

/** Gives the note color that an exported text color stands for, so it fits the current theme. */
private fun textColorStyleFor(hex: String, colors: MarkdownPreviewColors): SpanStyle? =
    noteTextColorFor(textColorNameForMarkdownHex(hex), colors.isDarkTheme)?.let { color -> SpanStyle(color = color) }

/** Gives the note highlight that an exported highlight's name or hex color stands for. */
private fun highlightStyleFor(className: String, colors: MarkdownPreviewColors): SpanStyle {
    val colorName = customColorHexOrNull(className) ?: className.lowercase()
    return SpanStyle(background = noteHighlightColorFor(colorName, colors.isDarkTheme))
}
