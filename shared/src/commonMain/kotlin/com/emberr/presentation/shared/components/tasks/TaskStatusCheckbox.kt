// The to-do checkbox with its in-progress look, the menu that moves a to-do between to-do, in progress and done, and the menu that asks whether to tick its subtasks too.
package com.emberr.presentation.shared.components.tasks

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import emberr.shared.generated.resources.editor_tick_only_this_task
import emberr.shared.generated.resources.editor_tick_with_subtasks
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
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

/** A to-do's checkbox in its state and priority color; a hold or right-click opens the status menu while canChangeStatus is on, and ticking one with open subtasks asks whether to tick them too. */
@Composable
internal fun TaskStatusCheckbox(
    isChecked: Boolean,
    isInProgress: Boolean,
    priority: TaskPriority,
    canChangeStatus: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    onInProgressChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    checkboxSize: Dp = EmberrCheckboxDefaultSize,
    countOpenSubtasks: () -> Int = { 0 },
    onCheckWithSubtasks: (() -> Unit)? = null
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    var openSubtaskCountInMenu by remember { mutableIntStateOf(0) }
    val menuAnchor = rememberMobileMenuAnchor()
    val currentStatus = taskStatusOf(isChecked, isInProgress)

    /** Ticks or unticks the to-do, first asking about its subtasks when ticking one that still has open ones. */
    fun changeChecked(isNowChecked: Boolean) {
        val openSubtaskCount = if (isNowChecked && onCheckWithSubtasks != null) countOpenSubtasks() else 0
        if (openSubtaskCount > 0) {
            openSubtaskCountInMenu = openSubtaskCount
        } else {
            onCheckedChange?.invoke(isNowChecked)
        }
    }

    Box(modifier = modifier.mobileMenuArea(menuAnchor)) {
        EmberrCheckbox(
            checked = isChecked,
            onCheckedChange = if (onCheckedChange == null) null else ({ isNowChecked -> changeChecked(isNowChecked) }),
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
                        setChecked = { checked -> changeChecked(checked) },
                        setInProgress = { inProgress -> onInProgressChange?.invoke(inProgress) }
                    )
                }
            )
        }
        if (onCheckWithSubtasks != null) {
            TickSubtasksMenu(
                anchor = menuAnchor,
                openSubtaskCount = openSubtaskCountInMenu,
                onDismiss = { openSubtaskCountInMenu = 0 },
                onTickWithSubtasks = onCheckWithSubtasks,
                onTickOnlyThisTask = { onCheckedChange?.invoke(true) }
            )
        }
    }
}

/** Places phone menus at the box and opens the status menu with a right-click on desktop or a hold on phones, only while the to-do's status can change. */
private fun Modifier.opensStatusMenu(canChangeStatus: Boolean, anchor: MobileMenuAnchor, onOpen: () -> Unit): Modifier {
    if (isDesktopPlatform) return opensMenuOnRightClick(isEnabled = canChangeStatus, onRightClick = onOpen)
    if (!canChangeStatus) return mobileMenuTrigger(anchor)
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

/** The menu shown while openSubtaskCount is above 0: tick the to-do with its open subtasks, or only the to-do. */
@Composable
private fun TickSubtasksMenu(
    anchor: MobileMenuAnchor,
    openSubtaskCount: Int,
    onDismiss: () -> Unit,
    onTickWithSubtasks: () -> Unit,
    onTickOnlyThisTask: () -> Unit
) {
    val isExpanded = openSubtaskCount > 0
    val tickWithSubtasksLabel = pluralStringResource(Res.plurals.editor_tick_with_subtasks, openSubtaskCount, openSubtaskCount)
    val tickOnlyThisTaskLabel = stringResource(Res.string.editor_tick_only_this_task)
    val closeMenuThen = { chosenAction: () -> Unit ->
        onDismiss()
        chosenAction()
    }
    if (isDesktopPlatform) {
        EmberrDesktopMenu(expanded = isExpanded, onDismissRequest = onDismiss, modifier = Modifier.widthIn(min = TaskStatusMenuMinWidth)) {
            EmberrDesktopMenuOption(label = tickWithSubtasksLabel, onClick = { closeMenuThen(onTickWithSubtasks) })
            EmberrDesktopMenuOption(label = tickOnlyThisTaskLabel, onClick = { closeMenuThen(onTickOnlyThisTask) })
        }
    } else {
        EmberrMobileMenu(anchor = anchor, expanded = isExpanded, onDismissRequest = onDismiss) {
            EmberrMobileMenuOption(label = tickWithSubtasksLabel, onClick = { closeMenuThen(onTickWithSubtasks) })
            EmberrMobileMenuOption(label = tickOnlyThisTaskLabel, onClick = { closeMenuThen(onTickOnlyThisTask) })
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
