// Counts the words and characters of a text file.
package com.emberr.presentation.markdownfile.export

private val spacesBetweenWords = Regex("""\s+""")

/** How long a text is; line breaks aren't characters, and marks such as "-" aren't words. */
data class TextCounts(val words: Int, val characters: Int)

/** Counts a file's text; Markdown is counted without its marks and link addresses. */
fun textCountsOf(fileText: String, isMarkdown: Boolean): TextCounts {
    val text = if (isMarkdown) plainTextOfMarkdown(fileText, showsHiddenAddresses = false) else fileText
    val words = text.split(spacesBetweenWords).count { word -> word.any { character -> character.isLetterOrDigit() } }
    val lineBreaks = text.count { character -> character == '\n' }
    return TextCounts(words, characters = text.codePointCount(0, text.length) - lineBreaks)
}
