// The Group by menu on the Tasks screen.
package com.emberr.presentation.home.overview.tasks

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.menus.EmberrChoiceMenu
import com.emberr.presentation.shared.components.menus.MobileMenuAnchor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.overview_tasks_group_due_date
import emberr.shared.generated.resources.overview_tasks_group_note
import emberr.shared.generated.resources.overview_tasks_group_priority
import org.jetbrains.compose.resources.stringResource

private val GroupingMenuWidth = 200.dp

/** The grouping's name as shown in the menu. */
@Composable
private fun TasksGrouping.label(): String = when (this) {
    TasksGrouping.NOTE -> stringResource(Res.string.overview_tasks_group_note)
    TasksGrouping.PRIORITY -> stringResource(Res.string.overview_tasks_group_priority)
    TasksGrouping.DUE_DATE -> stringResource(Res.string.overview_tasks_group_due_date)
}

/** Lets the person pick how the Tasks screen groups to-dos. */
@Composable
internal fun TasksGroupingMenu(
    anchor: MobileMenuAnchor,
    expanded: Boolean,
    chosenGrouping: TasksGrouping,
    onDismiss: () -> Unit,
    onChoose: (TasksGrouping) -> Unit
) {
    EmberrChoiceMenu(
        anchor = anchor,
        expanded = expanded,
        choices = TasksGrouping.entries,
        chosen = chosenGrouping,
        desktopWidth = GroupingMenuWidth,
        label = { grouping -> grouping.label() },
        onDismiss = onDismiss,
        onChoose = onChoose
    )
}
