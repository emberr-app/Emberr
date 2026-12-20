// Checks how a duplicated note's "(n)" title is picked.
package com.emberr.domain.duplicate

import kotlin.test.Test
import kotlin.test.assertEquals

class DuplicateNoteTitleTest {

    /** A copy, and a copy of a copy, both take the first number the folder doesn't use yet. */
    @Test
    fun aCopyTakesTheFirstFreeNumberEvenWhenCopyingACopy() {
        val folderTitles = setOf("Plan", "Plan (1)", "Plan (3)")

        assertEquals("Plan (2)", duplicateNoteTitle("Plan", folderTitles))
        assertEquals("Plan (2)", duplicateNoteTitle("Plan (1)", folderTitles))
    }

    /** A number that is part of the title stays, and an empty title stays empty. */
    @Test
    fun aNumberThatIsPartOfTheTitleStaysAndAnEmptyTitleStaysEmpty() {
        assertEquals("Trip (2024) (1)", duplicateNoteTitle("Trip (2024)", setOf("Trip (2024)")))
        assertEquals("", duplicateNoteTitle("", setOf("")))
    }
}
