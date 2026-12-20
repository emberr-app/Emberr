// Turns saved @ mention markup inside plain text, such as a note's snippet, into readable "@Title" text.
package com.emberr.presentation.shared.editor.text

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle

private val LinkCutOffAtTheEndRegex = """\[([^\]]+)\]\(([^)]*)$""".toRegex()

/** Shows each mention as "@Title" in mentionStyle, with the note's current title when known; a mention cut off at the end keeps its saved title. */
fun mentionsShownAsTitles(
    text: String,
    mentionStyle: SpanStyle,
    currentTitleOf: (noteId: String) -> String?
): AnnotatedString = buildAnnotatedString {
    var nextUnreadIndex = 0
    for (mention in NoteLinkRegex.findAll(text)) {
        append(text.substring(nextUnreadIndex, mention.range.first))
        val savedTitle = mention.groupValues[1]
        val noteId = mention.groupValues[2]
        withStyle(mentionStyle) { append("@${currentTitleOf(noteId) ?: savedTitle}") }
        nextUnreadIndex = mention.range.last + 1
    }

    val rest = text.substring(nextUnreadIndex)
    val cutOffLink = LinkCutOffAtTheEndRegex.find(rest)
    if (cutOffLink != null && isStartOfNoteLinkAddress(cutOffLink.groupValues[2])) {
        append(rest.substring(0, cutOffLink.range.first))
        withStyle(mentionStyle) { append("@${cutOffLink.groupValues[1]}") }
    } else {
        append(rest)
    }
}

/** Shows each mention as plain "@Title" text with the title saved in the mention, for places that can't style text. */
fun mentionsShownAsSavedTitles(text: String): String = mentionsShownAsTitles(text, SpanStyle()) { null }.text

/** True when a link address cut off by the snippet's length limit is the start of a note link. */
private fun isStartOfNoteLinkAddress(cutOffAddress: String): Boolean =
    NOTE_LINK_ADDRESS.startsWith(cutOffAddress) || cutOffAddress.startsWith(NOTE_LINK_ADDRESS)
