// Recognizes the lines of a Markdown file that hold only a picture.
package com.emberr.presentation.markdownfile.pictures

import com.emberr.presentation.markdownfile.preview.SourceRange

private const val PICTURE_HINT = "!["
private val pictureLinePattern = Regex("""\s*!\[([^\[\]]*)]\(([^()]+)\)\s*""")
private val linkedPictureLinePattern = Regex("""\s*\[!\[([^\[\]]*)]\(([^()]+)\)]\([^()\s]+\)\s*""")
private val wikiPictureLinePattern = Regex("""\s*!\[\[([^\[\]|]+)(?:\|[^\[\]]*)?]]\s*""")
private val titleAfterAddress = Regex("""\s+(?:"[^"]*"|'[^']*')$""")

/** A picture's address as written in the file, and the part of the line for its caption; an Obsidian picture has no place for one. */
data class PictureLine(val address: String, val caption: SourceRange?)

/** Reads a line that holds one picture and nothing else, or returns null for any other line. */
fun pictureLineIn(lineText: String): PictureLine? {
    if (PICTURE_HINT !in lineText) return null
    val wikiMatch = wikiPictureLinePattern.matchEntire(lineText)
    if (wikiMatch != null) return PictureLine(wikiMatch.groupValues[1].trim(), caption = null)

    val match = pictureLinePattern.matchEntire(lineText) ?: linkedPictureLinePattern.matchEntire(lineText) ?: return null
    val caption = match.groups[1]?.range?.let { range -> SourceRange(range.first, range.last + 1) }
    return PictureLine(addressWithoutTitle(match.groupValues[2]), caption)
}

/** Drops the title some addresses have after them, and the "<" and ">" around addresses with spaces. */
private fun addressWithoutTitle(destination: String): String =
    destination.trim().replace(titleAfterAddress, "").removeSurrounding("<", ">")
