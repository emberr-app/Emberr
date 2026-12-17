// Counts how many of each to-do's subtasks are done, for the count shown beside the to-do.
package com.emberr.presentation.shared.editor.blockViews.checkbox

import androidx.compose.runtime.Immutable
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.NoteBlock

/** How many of a to-do's subtasks are done, out of all of them. */
@Immutable
data class SubtaskProgress(val doneCount: Int, val totalCount: Int)

/** How many of each to-do's direct subtasks among these blocks are done, for to-dos that have any. */
fun subtaskProgressByTaskId(blocks: List<NoteBlock>, parentIdsBySubtaskId: Map<String, String>): Map<String, SubtaskProgress> {
    val blockIds = blocks.map { it.id }.toSet()
    val progressByTaskId = mutableMapOf<String, SubtaskProgress>()
    for (subtask in blocks) {
        val parentId = parentIdsBySubtaskId[subtask.id]
        if (parentId == null || parentId !in blockIds) continue
        val progress = progressByTaskId[parentId] ?: SubtaskProgress(doneCount = 0, totalCount = 0)
        val isDone = subtask is CheckboxBlock && subtask.isChecked
        progressByTaskId[parentId] = SubtaskProgress(
            doneCount = progress.doneCount + if (isDone) 1 else 0,
            totalCount = progress.totalCount + 1
        )
    }
    return progressByTaskId
}
