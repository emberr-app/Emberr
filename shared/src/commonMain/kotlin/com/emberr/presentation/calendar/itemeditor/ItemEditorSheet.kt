// The sheet that shows and edits one event or to-do: title, date, time, category, people, repeat, link, location and notes.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.emberr.presentation.calendar.itemeditor

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import com.emberr.domain.calendar.isTask
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.PlaceCoordinates
import com.emberr.domain.model.RecurrenceEditScope
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.calendar.CalendarCategory
import com.emberr.presentation.calendar.reminders.ItemReminderChoiceRow
import com.emberr.presentation.people.PersonView
import com.emberr.presentation.shared.components.buttons.EmberrButtonPrimary
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import com.emberr.presentation.shared.components.buttons.NoRippleIndicationNodeFactory
import com.emberr.presentation.shared.components.controls.EmberrTextField
import com.emberr.presentation.shared.components.people.PersonOption
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheet
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar_add
import emberr.shared.generated.resources.calendar_add_a_description
import emberr.shared.generated.resources.calendar_add_a_link
import emberr.shared.generated.resources.calendar_whats_happening
import emberr.shared.generated.resources.common_cancel
import emberr.shared.generated.resources.common_save
import emberr.shared.generated.resources.doc_text
import emberr.shared.generated.resources.link
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

private val ItemSheetDesktopMaxWidth = 480.dp

/** The calendar sheet: shows an event's or task's details, or the fields for creating and editing one. */
@Composable
fun ItemEditorSheet(
    state: ItemEditorState?,
    categories: List<CalendarCategory>,
    people: List<PersonOption>,
    actions: ItemEditorActions,
    onEditClick: () -> Unit,
    onCancelEdit: () -> Unit,
    onSave: () -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
    sourceNoteTitle: String? = null,
    onOpenSourceNote: (() -> Unit)? = null,
    onDoneChange: ((Boolean) -> Unit)? = null,
    onInProgressChange: ((Boolean) -> Unit)? = null,
    openSubtaskCount: Int = 0,
    onCheckWithSubtasks: (() -> Unit)? = null,
    onConvertToEvent: (() -> Unit)? = null
) {
    var openPersonNoteId by remember { mutableStateOf<String?>(null) }

    EmberrBottomSheet(
        expanded = state != null,
        onDismiss = onDismiss,
        desktopMaxWidth = ItemSheetDesktopMaxWidth,
        desktopSubmenusOpenBesideCard = true
    ) { closeAnd ->
        val closeThenDelete: () -> Unit = { if (onDelete != null) closeAnd(onDelete) }
        val closeThenOpenSourceNote: () -> Unit = { if (onOpenSourceNote != null) closeAnd(onOpenSourceNote) }
        CompositionLocalProvider(
            LocalIndication provides NoRippleIndicationNodeFactory,
            LocalRippleConfiguration provides null
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (state != null) {
                    ItemEditorFields(
                        state = state,
                        categories = categories,
                        people = people,
                        actions = actions,
                        onOpenPerson = { personNoteId -> openPersonNoteId = personNoteId },
                        onEditClick = onEditClick,
                        onCancel = { if (state.isEditing && state.original != null) onCancelEdit() else closeAnd(onDismiss) },
                        onSave = { if (state.keepsSheetOpenAfterSave()) onSave() else closeAnd(onSave) },
                        onDelete = if (onDelete == null) null else closeThenDelete,
                        sourceNoteTitle = sourceNoteTitle,
                        onOpenSourceNote = if (onOpenSourceNote == null) null else closeThenOpenSourceNote,
                        onDoneChange = onDoneChange,
                        onInProgressChange = onInProgressChange,
                        openSubtaskCount = openSubtaskCount,
                        onCheckWithSubtasks = onCheckWithSubtasks,
                        onConvertToEvent = onConvertToEvent
                    )
                }
            }
        }
    }

    openPersonNoteId?.let { personNoteId ->
        PersonView(personNoteId = personNoteId, onDismiss = { openPersonNoteId = null })
    }
}

/** Shows the editing fields while the item is being edited, and the read-only view otherwise. */
@Composable
private fun ItemEditorFields(
    state: ItemEditorState,
    categories: List<CalendarCategory>,
    people: List<PersonOption>,
    actions: ItemEditorActions,
    onOpenPerson: (personNoteId: String) -> Unit,
    onEditClick: () -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
    onDelete: (() -> Unit)?,
    sourceNoteTitle: String?,
    onOpenSourceNote: (() -> Unit)?,
    onDoneChange: ((Boolean) -> Unit)?,
    onInProgressChange: ((Boolean) -> Unit)?,
    openSubtaskCount: Int,
    onCheckWithSubtasks: (() -> Unit)?,
    onConvertToEvent: (() -> Unit)?
) {
    val peopleById = remember(people) { people.associateBy { it.id } }
    val shownPeople = peopleShownOnItem(state.personNoteIds, peopleById)

    if (state.isEditing) {
        ItemEditFields(
            state = state,
            categories = categories,
            people = people,
            shownPeople = shownPeople,
            actions = actions,
            onCancel = onCancel,
            onSave = onSave,
            onDelete = onDelete
        )
    } else {
        ItemViewFields(
            state = state,
            categories = categories,
            shownPeople = shownPeople,
            onOpenPerson = onOpenPerson,
            onEditClick = onEditClick,
            onDelete = onDelete,
            onClose = onCancel,
            sourceNoteTitle = sourceNoteTitle,
            onOpenSourceNote = onOpenSourceNote,
            onDoneChange = onDoneChange,
            onInProgressChange = onInProgressChange,
            openSubtaskCount = openSubtaskCount,
            onCheckWithSubtasks = onCheckWithSubtasks,
            onConvertToEvent = onConvertToEvent
        )
    }
}

/** The fields for creating or editing an event or task: title, times, date, repeat, reminders, category, people and details. */
@Composable
private fun ItemEditFields(
    state: ItemEditorState,
    categories: List<CalendarCategory>,
    people: List<PersonOption>,
    shownPeople: List<PersonOption>,
    actions: ItemEditorActions,
    onCancel: () -> Unit,
    onSave: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val canEditDateAndRepeat = state.editScope == RecurrenceEditScope.ALL_OCCURRENCES
    val saveLabel = if (state.original == null) stringResource(Res.string.calendar_add) else stringResource(Res.string.common_save)
    val titleFocusRequester = remember { FocusRequester() }
    // Puts the cursor in the title when the editor opens on desktop.
    LaunchedEffect(Unit) {
        if (isDesktopPlatform) titleFocusRequester.requestFocus()
    }

    ItemSheetLayout(
        isTask = state.original?.isTask == true,
        onDelete = onDelete,
        title = {
            EmberrTextField(
                value = state.name,
                onValueChange = actions.onNameChange,
                placeholder = stringResource(Res.string.calendar_whats_happening),
                textStyle = ItemTitleStyle,
                hasBackground = false,
                modifier = Modifier.weight(1f).focusRequester(titleFocusRequester),
                onSubmit = onSave
            )
        },
        buttons = {
            EmberrButtonSecondary(text = stringResource(Res.string.common_cancel), onClick = onCancel, modifier = Modifier.weight(1f))
            EmberrButtonPrimary(text = saveLabel, onClick = onSave, modifier = Modifier.weight(1f))
        }
    ) {
        ItemTimeEditor(
            state = state,
            canEditDate = canEditDateAndRepeat,
            onDateChange = actions.onDateChange,
            onTimeChange = actions.onTimeChange,
            onDurationChange = actions.onDurationChange,
            onAllDayChange = actions.onAllDayChange
        )
        Column {
            DateAndAllDayRows(
                state = state,
                canEditDate = canEditDateAndRepeat,
                onDateChange = actions.onDateChange,
                onAllDayChange = actions.onAllDayChange
            )
            ItemGroupDivider()
            RepeatChoiceRow(state = state, isEnabled = canEditDateAndRepeat, onRecurrenceChange = actions.onRecurrenceChange)
            ItemReminderChoiceRow(state = state, onRemindersChange = actions.onRemindersChange, onTimeChange = actions.onTimeChange)
            CategoryChoiceRow(categoryId = state.categoryId, categories = categories, onCategoryChange = actions.onCategoryChange)
            PeopleChoiceRow(
                personNoteIds = state.personNoteIds,
                shownPeople = shownPeople,
                people = people,
                onPeopleChange = actions.onPeopleChange,
                onCreatePerson = actions.onCreatePerson
            )
            ItemGroupDivider()
            DetailFields(
                state = state,
                onUrlChange = actions.onUrlChange,
                onLocationChange = actions.onLocationChange,
                onLocationChosen = actions.onLocationChosen,
                onDescriptionChange = actions.onDescriptionChange,
                onSubmit = onSave
            )
        }
    }
}

/** The date of a timed item and the all-day switch; an all-day item's dates are in the tiles above. */
@Composable
internal fun DateAndAllDayRows(
    state: ItemEditorState,
    canEditDate: Boolean,
    onDateChange: (LocalDate) -> Unit,
    onAllDayChange: (AllDaySpan?) -> Unit
) {
    if (state.allDay == null) {
        DateChoiceRow(state = state, isEnabled = canEditDate, onDateChange = onDateChange)
    }
    AllDaySwitchRow(
        isAllDay = state.allDay != null,
        onToggle = { isAllDay -> onAllDayChange(if (isAllDay) AllDaySpan() else null) }
    )
}

/** The text fields for the item's link, location and notes. */
@Composable
internal fun DetailFields(
    state: ItemEditorState,
    onUrlChange: (String) -> Unit,
    onLocationChange: (String) -> Unit,
    onLocationChosen: (text: String, coordinates: PlaceCoordinates?) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onSubmit: () -> Unit
) {
    ItemDetailField(
        icon = Res.drawable.link,
        value = state.url,
        onValueChange = onUrlChange,
        placeholder = stringResource(Res.string.calendar_add_a_link),
        onSubmit = onSubmit
    )
    ItemLocationField(
        value = state.location,
        onValueChange = onLocationChange,
        onChoicePicked = onLocationChosen,
        onSubmit = onSubmit
    )
    ItemDetailField(
        icon = Res.drawable.doc_text,
        value = state.description,
        onValueChange = onDescriptionChange,
        placeholder = stringResource(Res.string.calendar_add_a_description),
        singleLine = false
    )
}

/** A text field with an icon in front, used for the item's link and notes. */
@Composable
private fun ItemDetailField(
    icon: DrawableResource,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    singleLine: Boolean = true,
    onSubmit: (() -> Unit)? = null
) {
    ItemIconRow(leading = { ItemRowIcon(icon) }) {
        EmberrTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
            singleLine = singleLine,
            hasBackground = false,
            modifier = Modifier.weight(1f),
            onSubmit = onSubmit
        )
    }
}
