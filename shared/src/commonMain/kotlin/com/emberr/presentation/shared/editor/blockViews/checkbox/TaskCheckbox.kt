// The checkbox in front of a to-do block, wired to the editor's actions.
package com.emberr.presentation.shared.editor.blockViews.checkbox

import androidx.compose.runtime.Composable
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.util.system.triggerHapticFeedback
import com.emberr.presentation.shared.components.tasks.TaskStatusCheckbox
import com.emberr.presentation.shared.components.tasks.inProgressTodosAreOn
import com.emberr.presentation.shared.components.tasks.showsInProgressMark
import com.emberr.presentation.shared.editor.EditorActions

/** A to-do block's checkbox: half filled while in progress, and while the plugin is on a hold or right-click opens the status menu. */
@Composable
internal fun TaskCheckbox(block: CheckboxBlock, actions: EditorActions) {
    val canChangeStatus = inProgressTodosAreOn() && actions.canChangeTaskStatus &&
        block.recurrenceRule == null && !block.isShownFromAnotherNote
    TaskStatusCheckbox(
        isChecked = block.isChecked,
        isInProgress = showsInProgressMark(block.countsAsInProgress),
        priority = block.priority,
        canChangeStatus = canChangeStatus,
        onCheckedChange = { isChecked ->
            triggerHapticFeedback()
            actions.onToggleCheckbox(block.id, isChecked)
        },
        onInProgressChange = { isInProgress -> actions.onUpdateInProgress(block.id, isInProgress) }
    )
}
