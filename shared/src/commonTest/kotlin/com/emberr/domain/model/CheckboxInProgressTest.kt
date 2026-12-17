// Checks that a to-do's in-progress mark survives saving and loading, and how checking and marking in progress change each other.
package com.emberr.domain.model

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Saving and loading a to-do's in-progress mark, and the rules that keep done and in progress apart. */
class CheckboxInProgressTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /** A saved in-progress mark loads back as in progress. */
    @Test
    fun aSavedInProgressMarkIsReadBack() {
        val saved = json.encodeToString(NoteBlockSerializer, CheckboxBlock(id = "task-1", text = "Write report", isInProgress = true))

        val loaded = json.decodeFromString(NoteBlockSerializer, saved) as CheckboxBlock

        assertTrue(loaded.isInProgress)
    }

    /** A to-do saved by an older version, with no mark at all, loads as not in progress. */
    @Test
    fun aToDoSavedWithoutTheMarkLoadsAsNotInProgress() {
        val fromAnOlderVersion = """{"type":"checkbox","id":"task-1","text":"Write report","updatedAt":100}"""

        val loaded = json.decodeFromString(NoteBlockSerializer, fromAnOlderVersion) as CheckboxBlock

        assertFalse(loaded.isInProgress)
    }

    /** Checking an in-progress to-do saves it as done and no longer in progress, so done and in progress never both hold. */
    @Test
    fun checkingAnInProgressToDoClearsTheMark() {
        val inProgress = CheckboxBlock(id = "task-1", text = "Write report", isInProgress = true)

        val checked = inProgress.withChecked(true)

        assertTrue(checked.isChecked)
        assertFalse(checked.isInProgress)
    }

    /** Marking a done to-do in progress unchecks it and clears its completion time. */
    @Test
    fun markingADoneToDoInProgressUnchecksItAndClearsItsCompletionTime() {
        val done = CheckboxBlock(id = "task-1", text = "Write report", isChecked = true, completedAt = 500L)

        val inProgress = done.withInProgress(true)

        assertTrue(inProgress.isInProgress)
        assertFalse(inProgress.isChecked)
        assertNull(inProgress.completedAt)
    }
}
