// Priority names, exclamation marks and the priority menu for to-dos.
package com.emberr.presentation.shared.editor.blockViews.checkbox

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.TaskPriority
import com.emberr.presentation.shared.components.menus.EmberrChoiceMenu
import com.emberr.presentation.shared.components.menus.MobileMenuAnchor
import com.emberr.ui.theme.markerColor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.editor_high_priority
import emberr.shared.generated.resources.editor_low_priority
import emberr.shared.generated.resources.editor_medium_priority
import emberr.shared.generated.resources.editor_priority_high
import emberr.shared.generated.resources.editor_priority_low
import emberr.shared.generated.resources.editor_priority_medium
import emberr.shared.generated.resources.editor_priority_none
import emberr.shared.generated.resources.flag
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val PriorityMenuWidth = 200.dp
private val PriorityMenuIconSize = 18.dp

private val PriorityChoicesInMenuOrder = listOf(TaskPriority.HIGH, TaskPriority.MEDIUM, TaskPriority.LOW, TaskPriority.NONE)

private const val HighPriorityMarks = "!!!"
private const val MediumPriorityMarks = "!!"
private const val LowPriorityMarks = "!"

/** The priority as exclamation marks, one for low up to three for high, or null for no priority. */
private fun TaskPriority.exclamationMarks(): String? = when (this) {
    TaskPriority.NONE -> null
    TaskPriority.LOW -> LowPriorityMarks
    TaskPriority.MEDIUM -> MediumPriorityMarks
    TaskPriority.HIGH -> HighPriorityMarks
}

/** The priority as exclamation marks in its color, so it can be told apart without color; screen readers skip it because the priority is spoken elsewhere. */
@Composable
fun PriorityMarks(priority: TaskPriority, modifier: Modifier = Modifier) {
    val marks = priority.exclamationMarks() ?: return
    val color = priority.markerColor() ?: return
    Text(
        text = marks,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = color,
        maxLines = 1,
        modifier = modifier.clearAndSetSemantics {}
    )
}

/** The priority as screen readers say it, such as "High priority", or null for no priority. */
@Composable
fun TaskPriority.fullName(): String? = when (this) {
    TaskPriority.NONE -> null
    TaskPriority.LOW -> stringResource(Res.string.editor_low_priority)
    TaskPriority.MEDIUM -> stringResource(Res.string.editor_medium_priority)
    TaskPriority.HIGH -> stringResource(Res.string.editor_high_priority)
}

/** The priority's short name in the priority menu. */
@Composable
private fun TaskPriority.menuLabel(): String = when (this) {
    TaskPriority.NONE -> stringResource(Res.string.editor_priority_none)
    TaskPriority.LOW -> stringResource(Res.string.editor_priority_low)
    TaskPriority.MEDIUM -> stringResource(Res.string.editor_priority_medium)
    TaskPriority.HIGH -> stringResource(Res.string.editor_priority_high)
}

/** Lets the person pick a to-do's priority, each choice with a flag in its color and its exclamation marks. */
@Composable
internal fun TaskPriorityMenu(
    anchor: MobileMenuAnchor,
    expanded: Boolean,
    chosenPriority: TaskPriority,
    onDismiss: () -> Unit,
    onChoose: (TaskPriority) -> Unit
) {
    EmberrChoiceMenu(
        anchor = anchor,
        expanded = expanded,
        choices = PriorityChoicesInMenuOrder,
        chosen = chosenPriority,
        desktopWidth = PriorityMenuWidth,
        label = { priority -> priority.menuLabel() },
        onDismiss = onDismiss,
        onChoose = onChoose,
        icon = { priority -> PriorityFlagIcon(priority) },
        trailing = { priority -> PriorityMarks(priority) }
    )
}

/** A flag in the priority's color, or in the usual icon color for no priority. */
@Composable
private fun PriorityFlagIcon(priority: TaskPriority) {
    Icon(
        painter = painterResource(Res.drawable.flag),
        contentDescription = null,
        tint = priority.markerColor() ?: MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(PriorityMenuIconSize)
    )
}
