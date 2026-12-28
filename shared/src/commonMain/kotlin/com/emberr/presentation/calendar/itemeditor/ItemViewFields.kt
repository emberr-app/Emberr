// The read-only side of the event and to-do sheet.
package com.emberr.presentation.calendar.itemeditor

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.text.style.TextDecoration
import com.emberr.domain.calendar.CalendarItem
import com.emberr.domain.calendar.isTask
import com.emberr.domain.location.MapAddresses
import com.emberr.domain.model.PlaceCoordinates
import com.emberr.domain.model.TaskPriority
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.system.showNativeToast
import com.emberr.presentation.calendar.CalendarCategory
import com.emberr.presentation.calendar.CheckedTaskTitleAlpha
import com.emberr.presentation.calendar.reminders.ItemReminderListRow
import com.emberr.presentation.calendar.toCategoryColor
import com.emberr.presentation.calendar.untitledItemTitle
import com.emberr.presentation.shared.components.buttons.EmberrButtonPrimary
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.people.PersonOption
import com.emberr.presentation.shared.components.tasks.TaskStatusCheckbox
import com.emberr.presentation.shared.components.tasks.inProgressTodosAreOn
import com.emberr.presentation.shared.components.tasks.showsInProgressMark
import com.emberr.presentation.shared.components.text.shownCategoryName
import com.emberr.presentation.shared.editor.blockViews.checkbox.PriorityMarks
import com.emberr.presentation.shared.editor.blockViews.checkbox.fullName
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar
import emberr.shared.generated.resources.calendar_category
import emberr.shared.generated.resources.calendar_convert_to_event
import emberr.shared.generated.resources.calendar_could_not_open_link
import emberr.shared.generated.resources.calendar_edit
import emberr.shared.generated.resources.calendar_open_in_openstreetmap
import emberr.shared.generated.resources.common_close
import emberr.shared.generated.resources.doc_text
import emberr.shared.generated.resources.editor_priority
import emberr.shared.generated.resources.editor_repeat
import emberr.shared.generated.resources.file_text
import emberr.shared.generated.resources.link
import emberr.shared.generated.resources.map_pin
import emberr.shared.generated.resources.refresh_cw
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

/** How long the title takes to fade when a to-do is ticked or unticked. */
private const val TITLE_COLOR_FADE_MILLIS = 220

/** The read-only side of the sheet: the title with a to-do's checkbox, the times, and a row for everything that is set. */
@Composable
internal fun ItemViewFields(
    state: ItemEditorState,
    categories: List<CalendarCategory>,
    shownPeople: List<PersonOption>,
    onOpenPerson: (personNoteId: String) -> Unit,
    onEditClick: () -> Unit,
    onDelete: (() -> Unit)?,
    onClose: () -> Unit,
    sourceNoteTitle: String?,
    onOpenSourceNote: (() -> Unit)?,
    onDoneChange: ((Boolean) -> Unit)?,
    onInProgressChange: ((Boolean) -> Unit)?,
    openSubtaskCount: Int,
    onCheckWithSubtasks: (() -> Unit)?,
    onConvertToEvent: (() -> Unit)?
) {
    val shownTask = if (state.original?.isTask == true) state.original else null

    ItemSheetLayout(
        isTask = shownTask != null,
        onDelete = onDelete,
        title = {
            if (shownTask != null) {
                ViewedTaskCheckbox(
                    task = shownTask,
                    onDoneChange = onDoneChange,
                    onInProgressChange = onInProgressChange,
                    openSubtaskCount = openSubtaskCount,
                    onCheckWithSubtasks = onCheckWithSubtasks
                )
            }
            ViewedTitle(
                title = state.name.ifBlank { untitledItemTitle(isTask = shownTask != null) },
                isDone = shownTask?.isDone == true,
                modifier = Modifier.weight(1f)
            )
        },
        buttons = {
            EmberrButtonSecondary(text = stringResource(Res.string.common_close), onClick = onClose, modifier = Modifier.weight(1f))
            EmberrButtonPrimary(text = stringResource(Res.string.calendar_edit), onClick = onEditClick, modifier = Modifier.weight(1f))
        }
    ) {
        ItemTimeView(state)
        Column {
            ViewedDayRow(state)
            ItemGroupDivider()
            ViewedSettingRows(
                state = state,
                priority = shownTask?.taskPriority ?: TaskPriority.NONE,
                category = categories.firstOrNull { it.id == state.categoryId },
                shownPeople = shownPeople,
                onOpenPerson = onOpenPerson
            )
            if (hasDetailsToView(state, sourceNoteTitle, onOpenSourceNote, onConvertToEvent)) {
                ItemGroupDivider()
                ViewedDetailRows(
                    state = state,
                    sourceNoteTitle = sourceNoteTitle,
                    onOpenSourceNote = onOpenSourceNote,
                    onConvertToEvent = onConvertToEvent
                )
            }
        }
    }
}

/** The to-do's checkbox; its menu can also mark the to-do in progress, unless the to-do repeats. */
@Composable
private fun ViewedTaskCheckbox(
    task: CalendarItem,
    onDoneChange: ((Boolean) -> Unit)?,
    onInProgressChange: ((Boolean) -> Unit)?,
    openSubtaskCount: Int,
    onCheckWithSubtasks: (() -> Unit)?
) {
    val canChangeStatus = inProgressTodosAreOn() && onDoneChange != null && onInProgressChange != null &&
        task.recurrenceRule == null
    TaskStatusCheckbox(
        isChecked = task.isDone,
        isInProgress = showsInProgressMark(task.taskIsInProgress),
        priority = task.taskPriority,
        canChangeStatus = canChangeStatus,
        onCheckedChange = onDoneChange,
        onInProgressChange = onInProgressChange,
        countOpenSubtasks = { openSubtaskCount },
        onCheckWithSubtasks = onCheckWithSubtasks
    )
}

/** The title, which fades to grey and is crossed out while the to-do is done. */
@Composable
private fun ViewedTitle(title: String, isDone: Boolean, modifier: Modifier = Modifier) {
    val titleColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDone) CheckedTaskTitleAlpha else 1f),
        animationSpec = tween(TITLE_COLOR_FADE_MILLIS)
    )
    Text(
        text = title,
        style = ItemTitleStyle,
        color = titleColor,
        textDecoration = if (isDone) TextDecoration.LineThrough else null,
        modifier = modifier
    )
}

/** The date, or only "All day" when the tiles already show the first and last day. */
@Composable
private fun ViewedDayRow(state: ItemEditorState) {
    val allDay = state.allDay
    val tilesShowTheDays = allDay != null && allDay.lengthInDays > 1
    if (tilesShowTheDays) AllDayRow() else DateViewRow(state)
}

/** The item's priority, repeat, reminders, category and people, leaving out the ones that are not set. */
@Composable
private fun ViewedSettingRows(
    state: ItemEditorState,
    priority: TaskPriority,
    category: CalendarCategory?,
    shownPeople: List<PersonOption>,
    onOpenPerson: (personNoteId: String) -> Unit
) {
    val rule = state.recurrenceRule
    if (priority != TaskPriority.NONE) {
        ItemValueRow(
            iconDescription = stringResource(Res.string.editor_priority),
            value = priority.fullName().orEmpty(),
            leading = { PriorityMarks(priority) }
        )
    }
    if (rule != null) {
        ItemValueRow(
            iconDescription = stringResource(Res.string.editor_repeat),
            value = formatRecurrenceSummary(rule, state.date),
            leading = { ItemRowIcon(Res.drawable.refresh_cw) }
        )
    }
    ItemReminderListRow(state)
    if (category != null) {
        ItemValueRow(
            iconDescription = stringResource(Res.string.calendar_category),
            value = shownCategoryName(category.name),
            leading = { ChoiceDot(category.colorHex.toCategoryColor()) }
        )
    }
    if (shownPeople.isNotEmpty()) ItemPeopleRow(people = shownPeople, onOpenPerson = onOpenPerson)
}

/** Whether ViewedDetailRows has at least one row to show. */
private fun hasDetailsToView(
    state: ItemEditorState,
    sourceNoteTitle: String?,
    onOpenSourceNote: (() -> Unit)?,
    onConvertToEvent: (() -> Unit)?
): Boolean {
    val hasText = state.url.isNotBlank() || state.location.isNotBlank() || state.description.isNotBlank()
    val hasSourceNote = sourceNoteTitle != null && onOpenSourceNote != null
    return hasText || hasSourceNote || onConvertToEvent != null
}

/** The item's link, location, notes, source note and converting, leaving out the ones that are not set. */
@Composable
private fun ViewedDetailRows(
    state: ItemEditorState,
    sourceNoteTitle: String?,
    onOpenSourceNote: (() -> Unit)?,
    onConvertToEvent: (() -> Unit)?
) {
    if (state.url.isNotBlank()) ItemUrlRow(state.url)
    if (state.location.isNotBlank()) ItemLocationRow(state.location, state.locationCoordinates)
    if (state.description.isNotBlank()) ItemDescriptionRow(state.description)
    if (sourceNoteTitle != null && onOpenSourceNote != null) {
        ItemActionRow(icon = Res.drawable.file_text, label = sourceNoteTitle, onClick = onOpenSourceNote)
    }
    if (onConvertToEvent != null) {
        ItemActionRow(
            icon = Res.drawable.calendar,
            label = stringResource(Res.string.calendar_convert_to_event),
            onClick = onConvertToEvent
        )
    }
}

/** The item's notes in full. */
@Composable
private fun ItemDescriptionRow(description: String) {
    ItemIconRow(leading = { ItemRowIcon(Res.drawable.doc_text) }) {
        Text(
            text = description,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

/** Tries each map address in order and opens the first one the device can open. */
private fun openFirstMapAddress(uriHandler: UriHandler, addresses: List<String>) {
    for (address in addresses) {
        try {
            uriHandler.openUri(address)
            return
        } catch (_: Exception) {
        }
    }
}

/** Opens the web link, or shows the message when the device can't open it. */
private fun openLink(uriHandler: UriHandler, url: String, failureMessage: String) {
    try {
        uriHandler.openUri(url)
    } catch (_: Exception) {
        showNativeToast(failureMessage)
    }
}

/** The item's web link, opened in the browser when tapped. */
@Composable
private fun ItemUrlRow(url: String) {
    val uriHandler = LocalUriHandler.current
    val couldNotOpenMessage = stringResource(Res.string.calendar_could_not_open_link)
    ItemIconRow(leading = { ItemRowIcon(Res.drawable.link) }) {
        Text(
            text = url,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
            textDecoration = TextDecoration.Underline,
            modifier = Modifier
                .weight(1f)
                .clickable { openLink(uriHandler, url, failureMessage = couldNotOpenMessage) }
        )
    }
}

/** The item's location, opened on a map when tapped and underlined while hovered or pressed. */
@Composable
private fun ItemLocationRow(location: String, coordinates: PlaceCoordinates?) {
    val uriHandler = LocalUriHandler.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isPressed by interactionSource.collectIsPressedAsState()
    val tooltipText = if (isDesktopPlatform) stringResource(Res.string.calendar_open_in_openstreetmap) else null

    ItemIconRow(leading = { ItemRowIcon(Res.drawable.map_pin) }) {
        Box(modifier = Modifier.weight(1f)) {
            IconTooltip(text = tooltipText) {
                Text(
                    text = location,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                    textDecoration = if (isHovered || isPressed) TextDecoration.Underline else null,
                    modifier = Modifier
                        .hoverable(interactionSource)
                        .clickable(interactionSource = interactionSource, indication = null) {
                            openFirstMapAddress(
                                uriHandler = uriHandler,
                                addresses = MapAddresses.addressesToTry(location, coordinates, isDesktopPlatform)
                            )
                        }
                )
            }
        }
    }
}

/** A row with an icon and a chevron that does something when tapped anywhere. */
@Composable
private fun ItemActionRow(icon: DrawableResource, label: String, onClick: () -> Unit) {
    ItemIconRow(leading = { ItemRowIcon(icon) }, modifier = Modifier.clickable(onClick = onClick)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        ItemRowChevron()
    }
}
