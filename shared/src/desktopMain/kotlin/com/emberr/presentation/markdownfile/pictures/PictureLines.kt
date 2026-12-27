// Recognizes the lines of a Markdown file that hold only a picture.
package com.emberr.presentation.markdownfile.pictures

import com.emberr.presentation.markdownfile.links.LinkTargets
import com.emberr.presentation.markdownfile.preview.DESTINATION_AROUND_PICTURE
import com.emberr.presentation.markdownfile.preview.PICTURE_DESTINATION
import com.emberr.presentation.markdownfile.preview.SourceRange
import com.emberr.presentation.markdownfile.preview.quotePrefix

private const val PICTURE_HINT = "!["
private const val NAME_OF_LINK_AROUND_PICTURE = 4
private const val PICTURE = """!\[([^\[\]]*)](?:\((${PICTURE_DESTINATION})\)|\[([^\[\]]*)])?"""
private const val LINK_AROUND_PICTURE = """\(${DESTINATION_AROUND_PICTURE}\)|\[([^\[\]]+)]"""
private val pictureLinePattern = Regex("""\s*${PICTURE}\s*""")
private val linkedPictureLinePattern = Regex("""\s*\[${PICTURE}](?:${LINK_AROUND_PICTURE})\s*""")
private val wikiPictureLinePattern = Regex("""\s*!\[\[([^\[\]|]+)(?:\|[^\[\]]*)?]]\s*""")
private val titleAfterAddress = Regex("""\s+(?:"[^"]*"|'[^']*')$""")

/** A picture's address as written in the file, and the part of the line for its caption, or null when it has no place for one. */
data class PictureLine(val address: String, val caption: SourceRange?)

/** Finds the addresses of all pictures that have a line to themselves, also inside quotes and callouts. */
fun pictureAddressesIn(text: String, linkTargets: LinkTargets): List<String> {
    if (PICTURE_HINT !in text) return emptyList()
    return text.lineSequence()
        .mapNotNull { line -> pictureLineIn(line.replace(quotePrefix, ""), linkTargets)?.address }
        .distinct()
        .toList()
}

/** Whether a line is written like a picture, also when nothing gives it an address. */
fun looksLikePictureLine(lineText: String): Boolean =
    PICTURE_HINT in lineText &&
        listOf(wikiPictureLinePattern, pictureLinePattern, linkedPictureLinePattern).any { pattern -> pattern.matches(lineText) }

/** Reads a line that holds one picture and nothing else, or returns null for any other line, or when an address isn't known. */
fun pictureLineIn(lineText: String, linkTargets: LinkTargets): PictureLine? {
    if (PICTURE_HINT !in lineText) return null
    val wikiMatch = wikiPictureLinePattern.matchEntire(lineText)
    if (wikiMatch != null) return PictureLine(wikiMatch.groupValues[1].trim(), caption = null)
    val pictureMatch = pictureLinePattern.matchEntire(lineText)
    if (pictureMatch != null) return pictureLineOf(pictureMatch, linkTargets)

    val linkedMatch = linkedPictureLinePattern.matchEntire(lineText) ?: return null
    val linkName = linkedMatch.groupValues[NAME_OF_LINK_AROUND_PICTURE]
    val isLinkKnown = linkName.isEmpty() || linkTargets.addressFor(linkName) != null
    return if (isLinkKnown) pictureLineOf(linkedMatch, linkTargets) else null
}

/** Finds the caption and address of a picture; one that is known by its words has no caption, because changing them would lose it. */
private fun pictureLineOf(match: MatchResult, linkTargets: LinkTargets): PictureLine? {
    val (words, writtenAddress, name) = match.destructured
    val captionStart = match.value.indexOf(PICTURE_HINT) + PICTURE_HINT.length
    val caption = SourceRange(captionStart, captionStart + words.length)
    if (writtenAddress.isNotEmpty()) return PictureLine(addressWithoutTitle(writtenAddress), caption)
    val isKnownByWords = name.isBlank()
    val address = linkTargets.addressFor(if (isKnownByWords) words else name) ?: return null
    return PictureLine(address, if (isKnownByWords) null else caption)
}

/** Drops the title some addresses have after them, and the "<" and ">" around addresses with spaces. */
private fun addressWithoutTitle(destination: String): String =
    destination.trim().replace(titleAfterAddress, "").removeSurrounding("<", ">")
