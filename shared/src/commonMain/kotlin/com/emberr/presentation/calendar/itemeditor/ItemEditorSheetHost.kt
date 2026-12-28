// Opens the event and to-do sheet and saves what the person changes in it through the calendar view model.
package com.emberr.presentation.calendar.itemeditor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.emberr.data.local.room.entity.TaskSource
import com.emberr.domain.calendar.CalendarItem
import com.emberr.domain.calendar.CalendarItemKind
import com.emberr.domain.calendar.isTask
import com.emberr.domain.calendar.withDone
import com.emberr.domain.calendar.withInProgress
import com.emberr.domain.model.RecurrenceEditScope
import com.emberr.presentation.calendar.CalendarViewModel
import com.emberr.presentation.calendar.ConfirmConvertingToEventsDialog
import com.emberr.presentation.calendar.RecurrenceScopeChooser
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar_convert_task_leaves_note
import emberr.shared.generated.resources.calendar_convert_to_event_question
import kotlin.time.Clock
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Opens the sheet for one saved item, or for a new event with a person, over any screen. */
@Composable
fun ItemEditorSheetHost(
    targetItemId: String?,
    targetOccurrenceDate: String? = null,
    onDismissTarget: () -> Unit,
    newEventPersonNoteId: String? = null,
    calendarViewModel: CalendarViewModel = koinViewModel()
) {
    var itemEditorState by remember { mutableStateOf<ItemEditorState?>(null) }
    var pendingScopeAction by remember { mutableStateOf<((RecurrenceEditScope) -> Unit)?>(null) }

    val resolvedItem: CalendarItem? by remember(targetItemId, targetOccurrenceDate) {
        if (targetItemId == null) flowOf(null) else calendarViewModel.itemWithId(targetItemId, targetOccurrenceDate)
    }.collectAsState(initial = null)

    // Shows the wanted item once it is loaded, and closes the sheet when no item is wanted.
    LaunchedEffect(targetItemId, resolvedItem?.id) {
        if (targetItemId == null) {
            itemEditorState = null
            return@LaunchedEffect
        }
        if (itemEditorState?.original?.id == targetItemId) return@LaunchedEffect
        val item = resolvedItem ?: return@LaunchedEffect
        itemEditorState = item.toEditorState()
    }

    // Opens a new event with this person when one is asked for.
    LaunchedEffect(newEventPersonNoteId) {
        val personNoteId = newEventPersonNoteId ?: return@LaunchedEffect
        val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
        itemEditorState = newItemEditorState(
            date = now.date,
            hour = now.hour,
            minute = 0,
            newItemDefaults = calendarViewModel.loadNewItemDefaults(),
            personNoteIds = listOf(personNoteId)
        )
    }

    val dismiss: () -> Unit = {
        itemEditorState = null
        onDismissTarget()
    }

    SavingItemEditorSheet(
        state = itemEditorState,
        onStateChange = { newState -> itemEditorState = newState },
        onChooseScope = { runWithScope -> pendingScopeAction = runWithScope },
        onDismiss = dismiss,
        calendarViewModel = calendarViewModel
    )

    pendingScopeAction?.let { runWithScope ->
        RecurrenceScopeChooser(
            isTask = itemEditorState?.original?.isTask == true,
            onDismiss = { pendingScopeAction = null },
            onScopeSelected = { scope ->
                pendingScopeAction = null
                runWithScope(scope)
            }
        )
    }
}

/** Holds the newest editor state, so two changes in a row build on each other. */
private class LatestEditorState(var value: ItemEditorState?)

/** The calendar sheet wired to the view model, so saving, deleting, checking and marking in progress are stored. */
@Composable
fun SavingItemEditorSheet(
    state: ItemEditorState?,
    onStateChange: (ItemEditorState?) -> Unit,
    onChooseScope: (runWithScope: (RecurrenceEditScope) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    calendarViewModel: CalendarViewModel,
    sourceNoteTitle: String? = null,
    onOpenSourceNote: (() -> Unit)? = null,
    offersConvertToEvent: Boolean = false
) {
    val categories by calendarViewModel.categories.collectAsState()
    val people by calendarViewModel.people.collectAsState()
    val latestState = remember { LatestEditorState(state) }
    latestState.value = state
    val latestOnStateChange by rememberUpdatedState(onStateChange)
    val changeState: (ItemEditorState.() -> ItemEditorState) -> Unit = { update ->
        val newState = latestState.value?.update()
        latestState.value = newState
        latestOnStateChange(newState)
    }
    var taskToConfirmConverting by remember { mutableStateOf<CalendarItem?>(null) }
    val shownTask = if (state?.original?.isTask == true) state.original else null
    // Counts the shown to-do's open subtasks whenever another to-do opens or it is ticked or unticked, so ticking it can ask about them.
    val openSubtaskCount by produceState(initialValue = 0, shownTask?.id, shownTask?.isDone) {
        value = if (shownTask == null) 0 else calendarViewModel.countOpenSubtasks(shownTask)
    }
    val checkShownTaskWithSubtasks: (() -> Unit)? = if (shownTask == null || shownTask.recurrenceRule != null) null else {
        {
            calendarViewModel.checkTaskWithSubtasks(shownTask)
            changeState { copy(original = shownTask.withDone(true)) }
        }
    }
    val convertToEvent: (CalendarItem) -> Unit = { task ->
        calendarViewModel.convertTaskToEvent(task) {
            changeState { if (original?.id == task.id) copy(original = task.asConvertedEvent()) else this }
        }
    }

    val editorActions = remember(calendarViewModel) {
        ItemEditorActions(
            onNameChange = { name -> changeState { copy(name = name) } },
            onDateChange = { date -> changeState { copy(date = date) } },
            onTimeChange = { hour, minute -> changeState { copy(hour = hour, minute = minute) } },
            onDurationChange = { minutes -> changeState { copy(durationMinutes = minutes) } },
            onCategoryChange = { categoryId -> changeState { copy(categoryId = categoryId) } },
            onUrlChange = { url -> changeState { copy(url = url) } },
            onDescriptionChange = { description -> changeState { copy(description = description) } },
            onLocationChange = { location -> changeState { copy(location = location, locationCoordinates = null) } },
            onLocationChosen = { location, coordinates -> changeState { copy(location = location, locationCoordinates = coordinates) } },
            onRecurrenceChange = { rule -> changeState { copy(recurrenceRule = rule) } },
            onAllDayChange = { allDay -> changeState { withAllDay(allDay, calendarViewModel.newItemDefaults.value) } },
            onRemindersChange = { minutesBefore -> changeState { withReminders(minutesBefore) } },
            onPeopleChange = { personNoteIds -> changeState { copy(personNoteIds = personNoteIds) } },
            onCreatePerson = { name ->
                calendarViewModel.createPerson(name) { personNoteId ->
                    changeState { copy(personNoteIds = personNoteIds + personNoteId) }
                }
            }
        )
    }

    ItemEditorSheet(
        state = state,
        categories = categories,
        people = people,
        actions = editorActions,
        onEditClick = {
            if (state?.original?.recurrenceRule != null) {
                onChooseScope { scope -> changeState { copy(isEditing = true, editScope = scope) } }
            } else {
                changeState { copy(isEditing = true) }
            }
        },
        onCancelEdit = { onStateChange(state?.original?.toEditorState()) },
        onSave = {
            state?.let { savedState -> calendarViewModel.saveFromEditor(savedState) }
            val viewState = state?.viewAfterSaving()
            if (viewState != null) onStateChange(viewState) else onDismiss()
        },
        onDelete = state?.original?.let { original ->
            {
                if (original.recurrenceRule != null) {
                    onChooseScope { scope ->
                        calendarViewModel.deleteItem(original, scope)
                        onDismiss()
                    }
                } else {
                    calendarViewModel.deleteItem(original)
                    onDismiss()
                }
            }
        },
        onDismiss = onDismiss,
        sourceNoteTitle = sourceNoteTitle,
        onOpenSourceNote = onOpenSourceNote,
        onDoneChange = state?.original?.takeIf { it.isTask }?.let { task ->
            { isDone: Boolean ->
                calendarViewModel.setTaskDone(task, isDone)
                changeState { copy(original = task.withDone(isDone)) }
            }
        },
        onInProgressChange = state?.original?.takeIf { it.isTask }?.let { task ->
            { isInProgress: Boolean ->
                calendarViewModel.setTaskInProgress(task, isInProgress)
                changeState { copy(original = task.withInProgress(isInProgress)) }
            }
        },
        openSubtaskCount = openSubtaskCount,
        onCheckWithSubtasks = checkShownTaskWithSubtasks,
        onConvertToEvent = state?.original?.takeIf { offersConvertToEvent && it.isTask }?.let { task ->
            {
                if (task.taskSource == TaskSource.NOTE) taskToConfirmConverting = task else convertToEvent(task)
            }
        }
    )

    taskToConfirmConverting?.let { task ->
        ConfirmConvertingToEventsDialog(
            title = stringResource(Res.string.calendar_convert_to_event_question),
            message = stringResource(Res.string.calendar_convert_task_leaves_note),
            onDismiss = { taskToConfirmConverting = null },
            onConvert = {
                taskToConfirmConverting = null
                convertToEvent(task)
            }
        )
    }
}

/** The to-do as the event it was converted to, without its links to a note. */
private fun CalendarItem.asConvertedEvent(): CalendarItem =
    copy(kind = CalendarItemKind.Event, isDone = false, taskNoteId = null, taskSource = null, taskSpaceId = null)
