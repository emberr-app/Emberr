// The checkbox in front of a to-do block, wired to the editor's actions.
package com.emberr.presentation.shared.editor.blockViews.checkbox

import androidx.compose.runtime.Composable
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.util.system.triggerHapticFeedback
import com.emberr.presentation.shared.components.tasks.TaskStatusCheckbox
import com.emberr.presentation.shared.components.tasks.inProgressTodosAreOn
import com.emberr.presentation.shared.components.tasks.showsInProgressMark
import com.emberr.presentation.shared.editor.EditorActions

/** A to-do block's checkbox: half filled while in progress, a hold or right-click opens the status menu while the plugin is on, and ticking it asks about open subtasks. */
@Composable
internal fun TaskCheckbox(block: CheckboxBlock, actions: EditorActions) {
    val isOwnNonRepeatingTask = block.recurrenceRule == null && !block.isShownFromAnotherNote
    val canChangeStatus = inProgressTodosAreOn() && actions.canChangeTaskStatus && isOwnNonRepeatingTask
    TaskStatusCheckbox(
        isChecked = block.isChecked,
        isInProgress = showsInProgressMark(block.countsAsInProgress),
        priority = block.priority,
        canChangeStatus = canChangeStatus,
        onCheckedChange = { isChecked ->
            triggerHapticFeedback()
            actions.onToggleCheckbox(block.id, isChecked)
        },
        onInProgressChange = { isInProgress -> actions.onUpdateInProgress(block.id, isInProgress) },
        countOpenSubtasks = { actions.countOpenSubtasks(block.id) },
        onCheckWithSubtasks = if (isOwnNonRepeatingTask) {
            {
                triggerHapticFeedback()
                actions.onCheckTaskWithSubtasks(block.id)
            }
        } else null
    )
}
