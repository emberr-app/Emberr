// Groups the Tasks list's to-dos into families: each top to-do followed by the subtasks inside it.
package com.emberr.presentation.home.overview.tasks

import com.emberr.data.local.room.entity.CalendarTaskEntity
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.withIndentationLevel

/** How the Tasks list's to-dos nest: each subtask's parent to-do, and each to-do's place in its note. */
data class TaskNesting(
    val parentIdsBySubtaskId: Map<String, String> = emptyMap(),
    val noteOrderByBlockId: Map<String, Int> = emptyMap()
) {
    companion object {
        /** The nesting read from the to-dos' calendar rows, which come in the order their notes hold them. */
        fun of(tasks: List<CalendarTaskEntity>): TaskNesting {
            val parentIdsBySubtaskId = mutableMapOf<String, String>()
            val noteOrderByBlockId = mutableMapOf<String, Int>()
            tasks.forEachIndexed { index, task ->
                val parentId = task.parentBlockId
                if (parentId != null) parentIdsBySubtaskId[task.blockId] = parentId
                noteOrderByBlockId[task.blockId] = index
            }
            return TaskNesting(parentIdsBySubtaskId, noteOrderByBlockId)
        }
    }
}

/** The to-dos one Tasks view shows: each family whose top to-do is in shownList, taking each subtask from shownList when it is there and from otherList when not. */
fun tasksShownWithTheirFamilies(
    shownList: List<NoteBlock>,
    otherList: List<NoteBlock>,
    parentIdsBySubtaskId: Map<String, String>
): List<NoteBlock> {
    if (parentIdsBySubtaskId.isEmpty()) return shownList
    val shownIds = shownList.map { it.id }.toSet()
    val blocksOnlyInOtherList = otherList.filter { it.id !in shownIds }
    val allIds = shownIds + blocksOnlyInOtherList.map { it.id }
    return (shownList + blocksOnlyInOtherList).filter { block ->
        topTaskIdOf(block.id, parentIdsBySubtaskId, allIds) in shownIds
    }
}

/** Each shown to-do's id mapped to its family's top to-do among the shown ones. */
fun topTaskByTaskId(blocks: List<NoteBlock>, parentIdsBySubtaskId: Map<String, String>): Map<String, NoteBlock> {
    val blocksById = blocks.associateBy { it.id }
    val topTaskById = mutableMapOf<String, NoteBlock>()
    for (block in blocks) {
        val topTaskId = topTaskIdOf(block.id, parentIdsBySubtaskId, blocksById.keys)
        topTaskById[block.id] = blocksById.getValue(topTaskId)
    }
    return topTaskById
}

/** The id of the top to-do of this to-do's family: its outermost parent among presentIds, or itself when it has none there. */
fun topTaskIdOf(taskId: String, parentIdsBySubtaskId: Map<String, String>, presentIds: Set<String>): String {
    var currentId = taskId
    while (true) {
        val parentId = parentIdsBySubtaskId[currentId]
        if (parentId == null || parentId !in presentIds) return currentId
        currentId = parentId
    }
}

/** The top to-dos in the given order, each followed by the subtasks inside it from allTasks in note order, indented one step per level. */
fun arrangedInFamilies(topTasksInOrder: List<NoteBlock>, allTasks: List<NoteBlock>, nesting: TaskNesting): List<NoteBlock> {
    val shownIds = allTasks.map { it.id }.toSet()
    val tasksInNoteOrder = allTasks.sortedBy { block -> nesting.noteOrderByBlockId[block.id] ?: Int.MAX_VALUE }
    val subtasksByParentId = mutableMapOf<String, MutableList<NoteBlock>>()
    for (block in tasksInNoteOrder) {
        val parentId = nesting.parentIdsBySubtaskId[block.id]
        if (parentId != null && parentId in shownIds) {
            subtasksByParentId.getOrPut(parentId) { mutableListOf() }.add(block)
        }
    }
    val arranged = mutableListOf<NoteBlock>()

    /** Adds this to-do at the given depth, then everything inside it one step deeper. */
    fun addWithSubtasks(block: NoteBlock, depth: Int) {
        arranged += block.withIndentationLevel(depth)
        for (subtask in subtasksByParentId[block.id].orEmpty()) {
            addWithSubtasks(subtask, depth + 1)
        }
    }

    for (topTask in topTasksInOrder) {
        addWithSubtasks(topTask, depth = 0)
    }
    return arranged
}
