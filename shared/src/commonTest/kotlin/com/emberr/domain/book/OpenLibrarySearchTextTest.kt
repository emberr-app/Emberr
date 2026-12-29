// Checks the search text sent to Open Library, where a wrong character silently finds nothing.
package com.emberr.domain.book

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Covers unfinished words, punctuation and ISBNs. */
class OpenLibrarySearchTextTest {

    /** The last word may be unfinished, unless it is so short that Open Library would time out. */
    @Test
    fun theLastWordMayBeUnfinishedOnceItHasThreeLetters() {
        assertEquals("(harry pot) OR (harry pot*)", openLibrarySearchTextOrNull(" Harry  Pot"))
        assertEquals("(the lord of the ri)", openLibrarySearchTextOrNull("The Lord of the Ri"))
    }

    /** Punctuation and search commands lose their meaning, and an ISBN is sent without its dashes. */
    @Test
    fun punctuationIsRemovedAndAnIsbnIsJoined() {
        assertEquals("(what if)", openLibrarySearchTextOrNull("What If?"))
        assertEquals("(ender's half blood) OR (ender's half blood*)", openLibrarySearchTextOrNull("Ender’s: half-blood"))
        assertEquals("9780261103573", openLibrarySearchTextOrNull("978-0-261-10357-3"))
        assertNull(openLibrarySearchTextOrNull(" ?! "))
    }
}
