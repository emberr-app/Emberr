// Finds which part of a file's text is different after a change.
package com.emberr.presentation.markdownfile.sections

/** The text from start up to oldEnd was replaced and now ends at newEnd. */
internal data class TextChange(val start: Int, val oldEnd: Int, val newEnd: Int) {

    /** How much longer the text got. */
    val lengthChange: Int get() = newEnd - oldEnd

    /** Gives the place of a position after the change, or null when the text around it was replaced. */
    fun newPositionOf(oldPosition: Int): Int? = when {
        oldPosition <= start -> oldPosition
        oldPosition >= oldEnd -> oldPosition + lengthChange
        else -> null
    }
}

/** Compares two texts; the old cursor tells which of several equal characters, such as line breaks, was added. */
internal fun textChangeBetween(oldText: String, newText: String, oldCursor: Int): TextChange {
    val latestStart = sameStartLength(oldText, newText)
    val change = textChangeFrom(latestStart, oldText, newText)
    if (oldCursor >= latestStart) return change
    val changeFromCursor = textChangeFrom(oldCursor, oldText, newText)
    val isAsSmall = changeFromCursor.oldEnd - changeFromCursor.start <= change.oldEnd - change.start
    return if (isAsSmall) changeFromCursor else change
}

/** Finds where the change ends when it starts at the given position. */
private fun textChangeFrom(start: Int, oldText: String, newText: String): TextChange {
    val longestSameEnd = minOf(oldText.length, newText.length) - start
    var sameEndLength = 0
    while (
        sameEndLength < longestSameEnd &&
        oldText[oldText.length - 1 - sameEndLength] == newText[newText.length - 1 - sameEndLength]
    ) {
        sameEndLength++
    }
    return TextChange(start, oldText.length - sameEndLength, newText.length - sameEndLength)
}

/** Counts how many characters are the same at the start of both texts. */
private fun sameStartLength(oldText: String, newText: String): Int {
    val shortestLength = minOf(oldText.length, newText.length)
    var length = 0
    while (length < shortestLength && oldText[length] == newText[length]) length++
    return length
}
