// Reads Notion-style <aside> blocks in Markdown as Callout 2 boxes.
package com.emberr.domain.importer.markdown

import com.emberr.domain.util.export.ASIDE_CLOSING_TAG
import com.emberr.domain.util.export.ASIDE_OPENING_TAG
import com.emberr.domain.util.export.CodeFenceTracker

internal const val CALLOUT_BOX_FENCE_LANGUAGE = "emberr-callout-box"
private const val MAX_EMOJI_ICON_LENGTH = 16
private const val LAST_ASCII_CODE = 0x7F

/** The icon written on an aside's first line and the Markdown of the blocks inside it. */
internal class CalloutBoxAside(val icon: String?, val insideMarkdown: String)

/** Wraps each <aside> … </aside> in a code fence marked as a Callout 2, so the parser keeps its inside for a separate pass. */
internal fun withCalloutBoxAsidesFenced(markdown: String): String =
    withRegionsFenced(markdown, CALLOUT_BOX_FENCE_LANGUAGE, keepsOpeningIndent = true, ::closingAsideIndexOf)

/** Splits an aside's inside into the emoji icon on its first line, if there is one, and the Markdown after it. */
internal fun calloutBoxAsideOf(insideText: String): CalloutBoxAside {
    val firstLine = insideText.substringBefore('\n').trim()
    val linesAfterFirst = insideText.substringAfter('\n', missingDelimiterValue = "")
    val firstWord = firstLine.substringBefore(' ')
    if (!looksLikeEmoji(firstWord)) return CalloutBoxAside(icon = null, insideMarkdown = insideText)
    val textAfterIcon = firstLine.substringAfter(' ', missingDelimiterValue = "").trim()
    val insideMarkdown = if (textAfterIcon.isEmpty()) linesAfterFirst else "$textAfterIcon\n$linesAfterFirst"
    return CalloutBoxAside(icon = firstWord, insideMarkdown = insideMarkdown)
}

/** Gives the line that closes the aside opened at openingIndex, skipping asides nested inside it and code blocks, or null when the line opens none or it never closes. */
private fun closingAsideIndexOf(lines: List<String>, openingIndex: Int): Int? {
    if (!isAsideOpening(lines[openingIndex])) return null
    val codeFences = CodeFenceTracker()
    var openAsides = 1
    for (index in openingIndex + 1 until lines.size) {
        val line = lines[index]
        if (!codeFences.isInsideCodeBlock) {
            if (isAsideOpening(line)) openAsides++
            if (isAsideClosing(line)) openAsides--
            if (openAsides == 0) return index
        }
        codeFences.readLine(line)
    }
    return null
}

/** Whether the line is only an opening <aside> tag. */
private fun isAsideOpening(line: String): Boolean = line.trim().equals(ASIDE_OPENING_TAG, ignoreCase = true)

/** Whether the line is only a closing </aside> tag. */
private fun isAsideClosing(line: String): Boolean = line.trim().equals(ASIDE_CLOSING_TAG, ignoreCase = true)

/** Whether a word is short and made only of symbols outside plain ASCII, as an emoji is. */
private fun looksLikeEmoji(word: String): Boolean {
    if (word.isEmpty() || word.length > MAX_EMOJI_ICON_LENGTH) return false
    return word.none { character -> character.isLetterOrDigit() || character.code <= LAST_ASCII_CODE }
}
