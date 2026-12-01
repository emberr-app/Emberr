package com.emberr.presentation.share

import com.emberr.domain.model.PendingShare

private val highlightLinkAtEnd = Regex("""\s+https?://\S*#:~:text=\S*\s*$""", RegexOption.IGNORE_CASE)

private val matchingQuotePairs = mapOf(
    '"' to '"',
    '“' to '”',
    '„' to '“',
    '«' to '»',
    '「' to '」',
)

fun removeBrowserHighlightLink(sharedText: String): String {
    val highlightLink = highlightLinkAtEnd.find(sharedText) ?: return sharedText
    val highlightedText = sharedText.substring(0, highlightLink.range.first).trim()
    val closingQuote = matchingQuotePairs[highlightedText.firstOrNull()]
    val isWrappedInQuotes = highlightedText.length >= 2 && highlightedText.last() == closingQuote
    val textWithoutQuotes = if (isWrappedInQuotes) {
        highlightedText.substring(1, highlightedText.length - 1).trim()
    } else {
        highlightedText
    }
    return textWithoutQuotes.ifEmpty { sharedText }
}

fun pendingShareForSharedText(sharedText: String): PendingShare {
    val isOnlyOneWebAddress = sharedText.none { it.isWhitespace() } &&
        (sharedText.startsWith("https://", ignoreCase = true) || sharedText.startsWith("http://", ignoreCase = true))
    return if (isOnlyOneWebAddress) PendingShare.Link(sharedText) else PendingShare.Text(sharedText)
}
