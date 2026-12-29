// Checks how genres are picked from Open Library's long and messy subject lists.
package com.emberr.domain.book

import kotlin.test.Test
import kotlin.test.assertEquals

/** Uses subjects in the shapes Open Library really sends. */
class BookGenresTest {

    /** The most mentioned genre comes first, and a single stray subject does not count as a genre. */
    @Test
    fun theMostMentionedGenresAreKeptAndStrayOnesAreDropped() {
        val subjects = listOf(
            "Science Fiction",
            "Fantasy",
            "Fiction, fantasy, general",
            "genre:fantasy",
            "Juvenile fiction",
            "Children's stories, English",
            "Hogwarts (Imaginary place)"
        )

        assertEquals(listOf("Fantasy", "Children's"), bookGenresFrom(subjects))
    }
}
