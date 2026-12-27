// Tells which lines a code block takes up and which language it is in.
package com.emberr.presentation.markdownfile.preview

/** A code block's place in the lines of a text; without a closing fence, closingIndex and endIndex are both the end of the text. */
internal class CodeBlock(
    val openingIndex: Int,
    val closingIndex: Int,
    /** The line after the block. */
    val endIndex: Int,
    val writtenLanguage: String,
    /** How many ">" marks stand before each line, which is 0 outside of quotes. */
    val quoteDepth: Int
) {
    val isClosed: Boolean get() = closingIndex < endIndex

    /** The lines between the two fences. */
    val codeIndexes: IntRange get() = openingIndex + 1 until closingIndex
}
