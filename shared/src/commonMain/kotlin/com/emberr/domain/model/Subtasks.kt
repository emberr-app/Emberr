// Finds a note's subtasks: to-dos indented directly under another to-do.
package com.emberr.domain.model

/** Each subtask's id mapped to its parent to-do's id; a to-do is a subtask when the nearest live block above it with less indentation is a to-do. */
fun List<NoteBlock>.parentTaskIdsBySubtaskId(): Map<String, String> {
    val parentTaskIds = mutableMapOf<String, String>()
    val blocksStillOpenAbove = ArrayDeque<NoteBlock>()
    for (block in this) {
        if (block.isDeleted) continue
        while (blocksStillOpenAbove.isNotEmpty() && blocksStillOpenAbove.last().indentationLevel >= block.indentationLevel) {
            blocksStillOpenAbove.removeLast()
        }
        val parent = blocksStillOpenAbove.lastOrNull()
        if (block is CheckboxBlock && parent is CheckboxBlock) {
            parentTaskIds[block.id] = parent.id
        }
        blocksStillOpenAbove.addLast(block)
    }
    return parentTaskIds
}

/** The ids of every subtask inside this to-do, at any depth. */
fun Map<String, String>.subtaskIdsInside(taskId: String): Set<String> = idsWithSubtasksInside(setOf(taskId)) - taskId

/** These to-do ids plus the ids of every subtask inside them, at any depth. */
fun Map<String, String>.idsWithSubtasksInside(taskIds: Set<String>): Set<String> {
    val subtaskIdsByParentId = entries.groupBy(keySelector = { it.value }, valueTransform = { it.key })
    val foundIds = taskIds.toMutableSet()
    val idsToVisit = ArrayDeque(taskIds)
    while (idsToVisit.isNotEmpty()) {
        val parentId = idsToVisit.removeFirst()
        for (subtaskId in subtaskIdsByParentId[parentId].orEmpty()) {
            if (foundIds.add(subtaskId)) idsToVisit.addLast(subtaskId)
        }
    }
    return foundIds
}

/** The subtasks inside this to-do that "Tick all" checks: unchecked ones that don't repeat. */
fun List<NoteBlock>.openSubtasksInside(taskId: String, parentTaskIdsBySubtaskId: Map<String, String>): List<CheckboxBlock> {
    val subtaskIds = parentTaskIdsBySubtaskId.subtaskIdsInside(taskId)
    return filterIsInstance<CheckboxBlock>().filter { block ->
        block.id in subtaskIds && !block.isDeleted && !block.isChecked && block.recurrenceRule == null
    }
}

/** This to-do's id plus the ids of the open subtasks "Tick all" checks with it. */
fun List<NoteBlock>.idsTickedWithSubtasks(taskId: String, parentTaskIdsBySubtaskId: Map<String, String>): Set<String> {
    val openSubtaskIds = openSubtasksInside(taskId, parentTaskIdsBySubtaskId).map { it.id }
    return openSubtaskIds.toSet() + taskId
}
