// Checks which to-dos count as subtasks, since their parents are saved into calendar_tasks.
package com.emberr.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals

class SubtasksTest {

    /** A to-do is a subtask only when the nearest live block above it with less indentation is a to-do. */
    @Test
    fun onlyToDosDirectlyInsideAToDoAreSubtasks() {
        val blocks = listOf(
            CheckboxBlock(id = "parent"),
            CheckboxBlock(id = "child", indentationLevel = 1),
            TextBlock(id = "deleted-note", indentationLevel = 1, isDeleted = true),
            CheckboxBlock(id = "grandchild", indentationLevel = 2),
            CheckboxBlock(id = "second-child", indentationLevel = 1),
            BulletedListBlock(id = "bullet", indentationLevel = 1),
            CheckboxBlock(id = "under-bullet", indentationLevel = 2),
            CheckboxBlock(id = "next-top-task")
        )

        assertEquals(
            mapOf("child" to "parent", "grandchild" to "child", "second-child" to "parent"),
            blocks.parentTaskIdsBySubtaskId()
        )
    }

    /** "Tick all" takes unchecked subtasks at every depth and leaves done and repeating ones alone. */
    @Test
    fun openSubtasksSkipDoneAndRepeatingOnes() {
        val blocks = listOf(
            CheckboxBlock(id = "parent"),
            CheckboxBlock(id = "open-child", indentationLevel = 1),
            CheckboxBlock(id = "open-grandchild", indentationLevel = 2),
            CheckboxBlock(id = "done-child", indentationLevel = 1, isChecked = true),
            CheckboxBlock(id = "repeating-child", indentationLevel = 1, recurrenceRule = RecurrenceRule(frequency = RecurrenceFrequency.DAILY))
        )

        val openSubtaskIds = blocks.openSubtasksInside("parent", blocks.parentTaskIdsBySubtaskId()).map { it.id }

        assertEquals(listOf("open-child", "open-grandchild"), openSubtaskIds)
    }

    /** Deleting a to-do from the Tasks tab takes its subtasks at every depth, but not the to-dos beside it. */
    @Test
    fun aToDoBringsEverySubtaskInsideItButNotItsNeighbours() {
        val parentTaskIdsBySubtaskId = mapOf("child" to "parent", "grandchild" to "child", "other-child" to "other-parent")

        assertEquals(setOf("parent", "child", "grandchild"), parentTaskIdsBySubtaskId.idsWithSubtasksInside(setOf("parent")))
    }
}
