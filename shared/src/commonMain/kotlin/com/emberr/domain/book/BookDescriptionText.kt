// Cleans the Markdown out of Open Library descriptions.
package com.emberr.domain.book

private val separatorLine = Regex("(?m)^[ \\t]*[-_*]{3,}[ \\t]*$")
private val linkAddressLine = Regex("(?m)^[ \\t]*\\[[^\\]]+\\]:[ \\t]*\\S+.*$")
private val sourceLink = Regex("\\(?\\[source\\](?:\\[[^\\]]*\\]|\\([^)]*\\))\\)?", RegexOption.IGNORE_CASE)
private val markdownLink = Regex("\\[([^\\[\\]]+)\\](?:\\[[^\\]]*\\]|\\([^)]*\\))")
private val emphasisMark = Regex("(?<!\\\\)\\*+(?=\\S)|(?<=[^\\s\\\\])\\*+")
private val escapedMark = Regex("\\\\([\\[\\]*_])")
private val extraEmptyLines = Regex("\\n{3,}")

/** Keeps the first part of the description as plain text; the lists of editions and links after a line of dashes are left out. */
internal fun plainBookDescription(markdown: String): String {
    val firstPart = markdown.replace("\r\n", "\n")
        .split(separatorLine)
        .firstOrNull { part -> part.isNotBlank() }
        .orEmpty()
    return firstPart
        .replace(linkAddressLine, "")
        .replace(sourceLink, "")
        .replace(markdownLink, "$1")
        .replace(emphasisMark, "")
        .replace(escapedMark, "$1")
        .replace(extraEmptyLines, "\n\n")
        .trim()
}
