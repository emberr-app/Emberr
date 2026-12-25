// Finds where the line around a place in a file's text starts and ends.
package com.emberr.presentation.markdownfile.editing

/** Finds the start of the line that a position is on. */
internal fun lineStartFrom(text: String, position: Int): Int = text.lastIndexOf('\n', position - 1) + 1

/** Finds the end of the line that a position is on, before its line break. */
internal fun lineEndFrom(text: String, position: Int): Int {
    val lineBreak = text.indexOf('\n', position)
    return if (lineBreak == -1) text.length else lineBreak
}
