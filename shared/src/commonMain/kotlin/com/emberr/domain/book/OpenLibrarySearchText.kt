// Turns what the user typed into a search Open Library understands.
package com.emberr.domain.book

private const val FEWEST_LETTERS_TO_COMPLETE = 3
private val charactersOutsideWords = Regex("[^\\p{L}\\p{M}\\p{N}']+")
private val isbnSeparators = Regex("[\\s-]")
private val isbn = Regex("\\d{9}[\\dxX]|\\d{13}")

/** Asks for the words as typed or with the last word unfinished, so "harry pot" finds Harry Potter; null when no word is left. */
internal fun openLibrarySearchTextOrNull(query: String): String? {
    val possibleIsbn = query.replace(isbnSeparators, "")
    if (isbn.matches(possibleIsbn)) return possibleIsbn

    val words = wordsIn(query)
    if (words.isEmpty()) return null
    val typedWords = words.joinToString(" ")
    if (words.last().length < FEWEST_LETTERS_TO_COMPLETE) return "($typedWords)"
    return "($typedWords) OR ($typedWords*)"
}

/** Splits the query into lowercase words, dropping punctuation that Open Library reads as search commands. */
private fun wordsIn(query: String): List<String> =
    query.lowercase()
        .replace('’', '\'')
        .replace(charactersOutsideWords, " ")
        .split(" ")
        .map { word -> word.trim('\'') }
        .filter { word -> word.isNotEmpty() }
