// The to-do checkbox with its in-progress look, and the menu that moves a to-do between to-do, in progress and done.
package com.emberr.presentation.shared.components.tasks

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.TaskPriority
import com.emberr.domain.plugins.Plugin
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.controls.EmberrCheckbox
import com.emberr.presentation.shared.components.controls.EmberrCheckboxDefaultSize
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.menus.EmberrMenuIconSize
import com.emberr.presentation.shared.components.menus.EmberrMobileMenu
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuOption
import com.emberr.presentation.shared.components.menus.MobileMenuAnchor
import com.emberr.presentation.shared.components.menus.mobileMenuArea
import com.emberr.presentation.shared.components.menus.mobileMenuTrigger
import com.emberr.presentation.shared.components.menus.opensMobileMenuOnHold
import com.emberr.presentation.shared.components.menus.rememberMobileMenuAnchor
import com.emberr.presentation.shared.editor.blockViews.checkbox.fullName
import com.emberr.presentation.shared.editor.blockViews.opensMenuOnRightClick
import com.emberr.ui.theme.LocalEnabledPlugins
import com.emberr.ui.theme.checkboxBorderColor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.editor_in_progress
import emberr.shared.generated.resources.editor_in_progress_with_priority
import emberr.shared.generated.resources.editor_task_status_done
import emberr.shared.generated.resources.editor_task_status_to_do
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private val TaskStatusMenuMinWidth = 200.dp

/** The three states the to-do menu offers. */
private enum class TaskStatus { TO_DO, IN_PROGRESS, DONE }

/** Whether the In-progress to-dos plugin is on, so in-progress marks and the menu show. */
@Composable
fun inProgressTodosAreOn(): Boolean = Plugin.IN_PROGRESS_TODOS in LocalEnabledPlugins.current

/** Whether a to-do marked in progress shows the mark, which it only does while the plugin is on. */
@Composable
fun showsInProgressMark(isMarkedInProgress: Boolean): Boolean = isMarkedInProgress && inProgressTodosAreOn()

/** What screen readers say about a to-do's box besides checked or not: in progress and its priority, or null when it has neither. */
@Composable
private fun taskCheckboxDescription(priority: TaskPriority, isInProgress: Boolean): String? {
    val priorityName = priority.fullName()
    if (!isInProgress) return priorityName
    if (priorityName == null) return stringResource(Res.string.editor_in_progress)
    return stringResource(Res.string.editor_in_progress_with_priority, priorityName)
}

/** A to-do's checkbox drawn done, in progress or to do, bordered in its priority color; while canChangeStatus is on, a hold or right-click opens the status menu. */
@Composable
internal fun TaskStatusCheckbox(
    isChecked: Boolean,
    isInProgress: Boolean,
    priority: TaskPriority,
    canChangeStatus: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    onInProgressChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    checkboxSize: Dp = EmberrCheckboxDefaultSize
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    val menuAnchor = rememberMobileMenuAnchor()
    val currentStatus = taskStatusOf(isChecked, isInProgress)

    Box(modifier = modifier.mobileMenuArea(menuAnchor)) {
        EmberrCheckbox(
            checked = isChecked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.opensStatusMenu(canChangeStatus, menuAnchor) { isMenuOpen = true },
            checkboxSize = checkboxSize,
            uncheckedBorderColor = priority.checkboxBorderColor(),
            isInProgress = isInProgress,
            contentDescription = taskCheckboxDescription(priority, isInProgress)
        )
        if (canChangeStatus) {
            TaskStatusMenu(
                anchor = menuAnchor,
                expanded = isMenuOpen,
                currentStatus = currentStatus,
                onDismiss = { isMenuOpen = false },
                onChoose = { chosenStatus ->
                    moveTaskToStatus(
                        currentStatus = currentStatus,
                        chosenStatus = chosenStatus,
                        setChecked = { checked -> onCheckedChange?.invoke(checked) },
                        setInProgress = { inProgress -> onInProgressChange?.invoke(inProgress) }
                    )
                }
            )
        }
    }
}

/** Opens the status menu with a right-click on desktop or a hold on phones, only while the to-do's status can change. */
private fun Modifier.opensStatusMenu(canChangeStatus: Boolean, anchor: MobileMenuAnchor, onOpen: () -> Unit): Modifier {
    if (isDesktopPlatform) return opensMenuOnRightClick(isEnabled = canChangeStatus, onRightClick = onOpen)
    if (!canChangeStatus) return this
    return mobileMenuTrigger(anchor).opensMobileMenuOnHold(anchor, onOpen = onOpen)
}

/** Which state a to-do is in, for the menu's selected row. */
private fun taskStatusOf(isChecked: Boolean, isInProgress: Boolean): TaskStatus = when {
    isChecked -> TaskStatus.DONE
    isInProgress -> TaskStatus.IN_PROGRESS
    else -> TaskStatus.TO_DO
}

/** Moves a to-do from its current state to the chosen one with the given saves; choosing the current state changes nothing. */
private fun moveTaskToStatus(
    currentStatus: TaskStatus,
    chosenStatus: TaskStatus,
    setChecked: (Boolean) -> Unit,
    setInProgress: (Boolean) -> Unit
) {
    if (chosenStatus == currentStatus) return
    when (chosenStatus) {
        TaskStatus.TO_DO -> if (currentStatus == TaskStatus.DONE) setChecked(false) else setInProgress(false)
        TaskStatus.IN_PROGRESS -> setInProgress(true)
        TaskStatus.DONE -> setChecked(true)
    }
}

/** A menu with a row for each state, its box drawn in that state and the current one selected. */
@Composable
private fun TaskStatusMenu(
    anchor: MobileMenuAnchor,
    expanded: Boolean,
    currentStatus: TaskStatus,
    onDismiss: () -> Unit,
    onChoose: (TaskStatus) -> Unit
) {
    if (isDesktopPlatform) {
        EmberrDesktopMenu(expanded = expanded, onDismissRequest = onDismiss, modifier = Modifier.widthIn(min = TaskStatusMenuMinWidth)) {
            for (status in TaskStatus.entries) {
                EmberrDesktopMenuOption(
                    label = stringResource(status.labelResource),
                    isSelected = status == currentStatus,
                    icon = { TaskStatusIcon(status) },
                    onClick = {
                        onDismiss()
                        onChoose(status)
                    }
                )
            }
        }
    } else {
        EmberrMobileMenu(anchor = anchor, expanded = expanded, onDismissRequest = onDismiss) {
            for (status in TaskStatus.entries) {
                EmberrMobileMenuOption(
                    label = stringResource(status.labelResource),
                    isSelected = status == currentStatus,
                    icon = { TaskStatusIcon(status) },
                    onClick = {
                        onDismiss()
                        onChoose(status)
                    }
                )
            }
        }
    }
}

/** A small checkbox drawn empty, half filled or checked to match the state. */
@Composable
private fun TaskStatusIcon(status: TaskStatus) {
    EmberrCheckbox(
        checked = status == TaskStatus.DONE,
        onCheckedChange = null,
        checkboxSize = EmberrMenuIconSize,
        isInProgress = status == TaskStatus.IN_PROGRESS
    )
}

/** The name of the state on its menu row. */
private val TaskStatus.labelResource: StringResource
    get() = when (this) {
        TaskStatus.TO_DO -> Res.string.editor_task_status_to_do
        TaskStatus.IN_PROGRESS -> Res.string.editor_in_progress
        TaskStatus.DONE -> Res.string.editor_task_status_done
    }
