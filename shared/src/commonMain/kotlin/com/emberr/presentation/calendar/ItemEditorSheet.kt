// The sheet that shows and edits one event or to-do: title, date, time, category, people, repeat, link, location and notes.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.emberr.presentation.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.location.MapAddresses
import com.emberr.domain.calendar.isTask
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.DEFAULT_ALL_DAY_REMINDER_HOUR
import com.emberr.domain.model.PlaceCoordinates
import com.emberr.domain.model.RecurrenceEditScope
import com.emberr.domain.model.RecurrenceRule
import com.emberr.domain.people.BIRTHDAYS_CATEGORY_ID
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.people.PersonView
import com.emberr.presentation.shared.components.text.shownCategoryName
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuDivider
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.people.PeoplePicker
import com.emberr.presentation.shared.components.people.PersonOption
import com.emberr.presentation.shared.components.people.displayName
import com.emberr.presentation.shared.editor.blockViews.checkbox.PriorityMarks
import com.emberr.presentation.shared.editor.blockViews.checkbox.fullName
import com.emberr.presentation.shared.components.tasks.TaskStatusCheckbox
import com.emberr.presentation.shared.components.tasks.inProgressTodosAreOn
import com.emberr.presentation.shared.components.tasks.showsInProgressMark
import emberr.shared.generated.resources.calendar_add
import emberr.shared.generated.resources.calendar_add_a_description
import emberr.shared.generated.resources.calendar_add_a_link
import emberr.shared.generated.resources.calendar_add_details
import emberr.shared.generated.resources.calendar_all_day
import emberr.shared.generated.resources.calendar_convert_to_event
import emberr.shared.generated.resources.calendar_custom_end_time
import emberr.shared.generated.resources.calendar_day_count
import emberr.shared.generated.resources.calendar_delete_event
import emberr.shared.generated.resources.calendar_delete_task
import emberr.shared.generated.resources.calendar_does_not_repeat
import emberr.shared.generated.resources.calendar_edit
import emberr.shared.generated.resources.calendar_fewer_details
import emberr.shared.generated.resources.calendar_no_category
import emberr.shared.generated.resources.calendar_no_reminder
import emberr.shared.generated.resources.calendar_open_in_openstreetmap
import emberr.shared.generated.resources.calendar_people
import emberr.shared.generated.resources.calendar_people_count
import emberr.shared.generated.resources.calendar_pick_a_time
import emberr.shared.generated.resources.calendar_reminder_at_time
import emberr.shared.generated.resources.calendar_reminder_on_each_day
import emberr.shared.generated.resources.calendar_reminder_on_this_day
import emberr.shared.generated.resources.calendar_whats_happening
import emberr.shared.generated.resources.common_cancel
import emberr.shared.generated.resources.common_close
import emberr.shared.generated.resources.common_delete
import emberr.shared.generated.resources.common_save
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheet
import com.emberr.presentation.shared.components.menus.EmberrMobileMenu
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuOption
import com.emberr.presentation.shared.components.menus.MobileMenuAnchor
import com.emberr.presentation.shared.components.menus.mobileMenuArea
import com.emberr.presentation.shared.components.menus.mobileMenuTrigger
import com.emberr.presentation.shared.components.menus.opensMobileMenuOnHold
import com.emberr.presentation.shared.components.menus.rememberMobileMenuAnchor
import com.emberr.presentation.shared.components.buttons.EmberrButtonPrimary
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.menus.EmberrDesktopSubmenu
import com.emberr.presentation.shared.components.controls.EmberrTextField
import com.emberr.presentation.shared.components.reminders.DesktopDatePickerMenuWidth
import com.emberr.presentation.shared.components.reminders.DesktopTimePickerMenuWidth
import com.emberr.presentation.shared.components.menus.MenuAtTap
import com.emberr.presentation.shared.components.menus.MenuTapAnchor
import com.emberr.presentation.shared.components.reminders.MinimalDatePickerDialog
import com.emberr.presentation.shared.components.reminders.MinimalTimePickerDialog
import com.emberr.presentation.shared.components.buttons.NoRippleIndicationNodeFactory
import com.emberr.presentation.shared.components.buttons.PlainIconButton
import com.emberr.presentation.shared.components.menus.menuTapAnchor
import com.emberr.presentation.shared.components.menus.rememberMenuTapAnchor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.bell
import emberr.shared.generated.resources.bell_off2
import emberr.shared.generated.resources.calendar
import emberr.shared.generated.resources.calendar_day
import emberr.shared.generated.resources.chevron_down
import emberr.shared.generated.resources.clock_circle
import emberr.shared.generated.resources.doc_text
import emberr.shared.generated.resources.file_text
import emberr.shared.generated.resources.link
import emberr.shared.generated.resources.map_pin
import emberr.shared.generated.resources.refresh_cw
import emberr.shared.generated.resources.trash
import emberr.shared.generated.resources.user2
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.painterResource
import com.emberr.domain.util.time.formatTimeOfDay
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import com.emberr.presentation.shared.components.visuals.orHighContrastLine
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import com.emberr.domain.util.time.DateTextStyle
import com.emberr.domain.util.time.formatDate
import androidx.compose.material3.ExperimentalMaterial3Api

internal val FieldPadding = 14.dp

private val EditorSpacing = 24.dp

private val ItemTitleStyle: TextStyle
    @Composable get() = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal)

private val ItemSheetDesktopMaxWidth = 480.dp

private val ChipShape = RoundedCornerShape(8.dp)

private val ChipSpacing = 8.dp

private val PeopleRowSpacing = 12.dp

private val ChipHorizontalPadding = 10.dp

private val ChipVerticalPadding = 5.dp

private val PillMenuGap = 6.dp

internal val PillMenuMinWidth = 160.dp

internal val PillMenuMaxWidth = 280.dp

private val DurationPresetsInMinutes = listOf(15, 30, 45, 60, 90, 120)

/** Builds the time part shown after the date in the editor: the start and end times, the last day, or "All day". */
@Composable
private fun formatItemTimeSuffix(state: ItemEditorState, usesTwentyFourHourClock: Boolean): String {
    val allDay = state.allDay
    return when {
        allDay == null -> ", ${formatTimeOfDay(state.hour, state.minute, usesTwentyFourHourClock)} – " +
            formatTimeOfDay(state.endHour(), state.endMinute(), usesTwentyFourHourClock)
        allDay.lengthInDays > 1 -> " – ${formatEditorDate(state.allDayLastDate())}"
        else -> ", ${stringResource(Res.string.calendar_all_day)}"
    }
}

/** Formats a date for the editor, adding the year only when it is not this year. */
private fun formatEditorDate(date: LocalDate): String {
    val isThisYear = date.year == Clock.System.todayIn(TimeZone.currentSystemDefault()).year
    val style = if (isThisYear) DateTextStyle.FULL_WEEKDAY_SHORT_MONTH_DAY else DateTextStyle.FULL_WEEKDAY_SHORT_MONTH_DAY_YEAR
    return formatDate(date, style)
}

/** The calendar sheet: shows an event's or task's details, or the fields for creating and editing one. */
@Composable
fun ItemEditorSheet(
    state: ItemEditorState?,
    categories: List<CalendarCategory>,
    people: List<PersonOption>,
    onNameChange: (String) -> Unit,
    onDateChange: (LocalDate) -> Unit,
    onTimeChange: (hour: Int, minute: Int) -> Unit,
    onDurationChange: (minutes: Int) -> Unit,
    onCategoryChange: (String?) -> Unit,
    onUrlChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onLocationChange: (String) -> Unit,
    onLocationChosen: (text: String, coordinates: PlaceCoordinates?) -> Unit,
    onRecurrenceChange: (RecurrenceRule?) -> Unit,
    onAllDayChange: (AllDaySpan?) -> Unit,
    onPeopleChange: (List<String>) -> Unit,
    onCreatePerson: (name: String) -> Unit,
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
                    onNameChange = onNameChange,
                    onDateChange = onDateChange,
                    onTimeChange = onTimeChange,
                    onDurationChange = onDurationChange,
                    onCategoryChange = onCategoryChange,
                    onUrlChange = onUrlChange,
                    onDescriptionChange = onDescriptionChange,
                    onLocationChange = onLocationChange,
                    onLocationChosen = onLocationChosen,
                    onRecurrenceChange = onRecurrenceChange,
                    onAllDayChange = onAllDayChange,
                    onPeopleChange = onPeopleChange,
                    onCreatePerson = onCreatePerson,
                    onOpenPerson = { personNoteId -> openPersonNoteId = personNoteId },
                    onEditClick = onEditClick,
                    onCancel = { if (state.isEditing && state.original != null) onCancelEdit() else closeAnd(onDismiss) },
                    onSave = { if (state.keepsSheetOpenAfterSave()) onSave() else closeAnd(onSave) },
                    onDelete = onDelete?.let { delete -> { closeAnd(delete) } },
                    sourceNoteTitle = sourceNoteTitle,
                    onOpenSourceNote = onOpenSourceNote?.let { open -> { closeAnd(open) } },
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

/** The fields for creating or editing an event or task: title, date, time, length, category, people, repeat and details. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ItemEditorFields(
    state: ItemEditorState,
    categories: List<CalendarCategory>,
    people: List<PersonOption>,
    onNameChange: (String) -> Unit,
    onDateChange: (LocalDate) -> Unit,
    onTimeChange: (hour: Int, minute: Int) -> Unit,
    onDurationChange: (minutes: Int) -> Unit,
    onCategoryChange: (String?) -> Unit,
    onUrlChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onLocationChange: (String) -> Unit,
    onLocationChosen: (text: String, coordinates: PlaceCoordinates?) -> Unit,
    onRecurrenceChange: (RecurrenceRule?) -> Unit,
    onAllDayChange: (AllDaySpan?) -> Unit,
    onPeopleChange: (List<String>) -> Unit,
    onCreatePerson: (name: String) -> Unit,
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

    if (!state.isEditing) {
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
        return
    }

    var showsDetails by remember {
        mutableStateOf(state.allDay != null || state.recurrenceRule != null || state.url.isNotBlank() || state.description.isNotBlank() || state.location.isNotBlank())
    }
    val canEditDateAndRepeat = state.editScope == RecurrenceEditScope.ALL_OCCURRENCES
    val titleFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        if (isDesktopPlatform) titleFocusRequester.requestFocus()
    }
    val allDay = state.allDay

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 32.dp),
        verticalArrangement = Arrangement.spacedBy(EditorSpacing)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EmberrTextField(
                value = state.name,
                onValueChange = onNameChange,
                placeholder = stringResource(Res.string.calendar_whats_happening),
                textStyle = ItemTitleStyle,
                hasBackground = false,
                modifier = Modifier.weight(1f).focusRequester(titleFocusRequester),
                onSubmit = onSave
            )
            if (onDelete != null) DeleteItemButton(alignedTo = ItemTitleStyle, isTask = state.original?.isTask == true, onDelete = onDelete)
        }

        ItemEditorHeader(
            state = state,
            canEditDate = canEditDateAndRepeat,
            onDateChange = onDateChange,
            onTimeChange = onTimeChange
        )

        Column(verticalArrangement = Arrangement.spacedBy(PeopleRowSpacing)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ChipSpacing),
                verticalAlignment = Alignment.Top
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(ChipSpacing),
                    verticalArrangement = Arrangement.spacedBy(ChipSpacing)
                ) {
                    CategoryChoiceChip(categoryId = state.categoryId, categories = categories, onCategoryChange = onCategoryChange)
                    if (allDay == null) {
                        DurationChip(state = state, onDurationChange = onDurationChange)
                    } else {
                        AllDayLengthChip(state = state, allDay = allDay, onAllDayChange = onAllDayChange)
                        AllDayReminderChip(state = state, allDay = allDay, onAllDayChange = onAllDayChange, onTimeChange = onTimeChange)
                    }
                    PeopleChoiceChip(
                        personNoteIds = state.personNoteIds,
                        shownPeople = shownPeople,
                        people = people,
                        onPeopleChange = onPeopleChange,
                        onCreatePerson = onCreatePerson
                    )
                }
                DetailsTogglePill(showsDetails = showsDetails, onClick = { showsDetails = !showsDetails })
            }

            if (shownPeople.isNotEmpty()) {
                ItemPeopleRow(
                    people = shownPeople,
                    onRemovePerson = { personNoteId -> onPeopleChange(state.personNoteIds - personNoteId) },
                    onOpenPerson = onOpenPerson
                )
            }
        }

        if (showsDetails) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f).orHighContrastLine())

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ChipSpacing),
                verticalArrangement = Arrangement.spacedBy(ChipSpacing)
            ) {
                ItemEditorChip(
                    label = stringResource(Res.string.calendar_all_day),
                    icon = painterResource(Res.drawable.calendar_day),
                    isSelected = allDay != null,
                    opensMenu = false,
                    onClick = {
                        if (allDay == null) {
                            onAllDayChange(AllDaySpan())
                            onTimeChange(DEFAULT_ALL_DAY_REMINDER_HOUR, 0)
                        } else {
                            onAllDayChange(null)
                        }
                    }
                )
                RepeatChip(state = state, isEnabled = canEditDateAndRepeat, onRecurrenceChange = onRecurrenceChange)
            }

            ItemDetailField(
                icon = painterResource(Res.drawable.link),
                value = state.url,
                onValueChange = onUrlChange,
                placeholder = stringResource(Res.string.calendar_add_a_link),
                onSubmit = onSave
            )

            ItemLocationField(
                value = state.location,
                onValueChange = onLocationChange,
                onChoicePicked = onLocationChosen,
                onSubmit = onSave
            )

            ItemDetailField(
                icon = painterResource(Res.drawable.doc_text),
                value = state.description,
                onValueChange = onDescriptionChange,
                placeholder = stringResource(Res.string.calendar_add_a_description),
                singleLine = false
            )
        }

        val saveLabel = if (state.original == null) stringResource(Res.string.calendar_add) else stringResource(Res.string.common_save)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            EmberrButtonSecondary(text = stringResource(Res.string.common_cancel), onClick = onCancel, modifier = Modifier.weight(1f))
            EmberrButtonPrimary(text = saveLabel, onClick = onSave, modifier = Modifier.weight(1f))
        }
    }
}

/** The date and start time line at the top of the editor, with the pickers they open. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ItemEditorHeader(
    state: ItemEditorState,
    canEditDate: Boolean,
    onDateChange: (LocalDate) -> Unit,
    onTimeChange: (hour: Int, minute: Int) -> Unit
) {
    var showDatePicker by remember { mutableStateOf(false) }
    var showStartTimePicker by remember { mutableStateOf(false) }
    val dateTapAnchor = rememberMenuTapAnchor()
    val timeTapAnchor = rememberMenuTapAnchor()
    val usesTwentyFourHourClock = LocalUsesTwentyFourHourClock.current
    val allDay = state.allDay

    FlowRow(modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.menuTapAnchor(dateTapAnchor)) {
            Text(
                text = formatEditorDate(state.date),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = if (canEditDate) Modifier.clickable { showDatePicker = true } else Modifier.alpha(0.5f)
            )
            if (showDatePicker) {
                PickerAtTap(dateTapAnchor, DesktopDatePickerMenuWidth) {
                    MinimalDatePickerDialog(
                        initialTimestamp = state.toEpochMillis(),
                        onDismiss = { showDatePicker = false },
                        onConfirm = { millis ->
                            val instant = Instant.fromEpochMilliseconds(millis)
                            onDateChange(instant.toLocalDateTime(TimeZone.currentSystemDefault()).date)
                        }
                    )
                }
            }
        }
        val timeSuffix = formatItemTimeSuffix(state, usesTwentyFourHourClock)
        when {
            allDay == null -> Box(modifier = Modifier.menuTapAnchor(timeTapAnchor)) {
                Text(
                    text = timeSuffix,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.clickable { showStartTimePicker = true }
                )
                if (showStartTimePicker) {
                    PickerAtTap(timeTapAnchor, DesktopTimePickerMenuWidth) {
                        MinimalTimePickerDialog(
                            initialTimestamp = state.toEpochMillis(),
                            onDismiss = { showStartTimePicker = false },
                            onConfirm = { hour, minute -> onTimeChange(hour, minute) }
                        )
                    }
                }
            }
            else -> Text(
                text = timeSuffix,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/** The red trash button for deleting an event or task, lined up with the title's first line. */
@Composable
private fun DeleteItemButton(alignedTo: TextStyle, isTask: Boolean, onDelete: () -> Unit) {
    val lineHeight = with(LocalDensity.current) { alignedTo.lineHeight.toDp() }
    Box(modifier = Modifier.height(lineHeight).wrapContentHeight(unbounded = true)) {
        PlainIconButton(
            icon = painterResource(Res.drawable.trash),
            contentDescription = stringResource(Res.string.common_delete),
            tint = MaterialTheme.colorScheme.error,
            tooltip = stringResource(if (isTask) Res.string.calendar_delete_task else Res.string.calendar_delete_event),
            onClick = onDelete
        )
    }
}

/** The chip that shows how long the item lasts and opens a menu to change it. */
@Composable
private fun DurationChip(state: ItemEditorState, onDurationChange: (minutes: Int) -> Unit) {
    var showMenu by remember { mutableStateOf(false) }
    val menuAnchor = rememberMobileMenuAnchor()
    Box(modifier = Modifier.mobileMenuArea(menuAnchor)) {
        ItemEditorChip(
            label = formatDuration(state.durationMinutes),
            icon = painterResource(Res.drawable.clock_circle),
            modifier = Modifier
                .mobileMenuTrigger(menuAnchor)
                .then(if (isDesktopPlatform) Modifier else Modifier.opensMobileMenuOnHold(menuAnchor) { showMenu = true }),
            onClick = { showMenu = true }
        )
        EditorChoiceMenu(
            anchor = menuAnchor,
            expanded = showMenu,
            onDismiss = { showMenu = false },
            choices = DurationPresetsInMinutes.map { minutes ->
                EditorChoice(
                    label = formatDuration(minutes),
                    isSelected = minutes == state.durationMinutes,
                    onClick = { onDurationChange(minutes) }
                )
            },
            customTime = EditorCustomTimeChoice(
                label = stringResource(Res.string.calendar_custom_end_time),
                initialTimestamp = state.toEndEpochMillis(),
                onTimeChosen = { hour, minute ->
                    val startTotal = state.hour * 60 + state.minute
                    var endTotal = hour * 60 + minute
                    if (endTotal <= startTotal) endTotal += 24 * 60
                    onDurationChange((endTotal - startTotal).coerceAtLeast(5))
                }
            )
        )
    }
}

/** The chip that shows how many days an all-day item lasts and opens a picker for its last day. */
@Composable
private fun AllDayLengthChip(state: ItemEditorState, allDay: AllDaySpan, onAllDayChange: (AllDaySpan?) -> Unit) {
    var showEndDatePicker by remember { mutableStateOf(false) }
    Box {
        ItemEditorChip(
            label = pluralStringResource(Res.plurals.calendar_day_count, allDay.lengthInDays, allDay.lengthInDays),
            icon = painterResource(Res.drawable.calendar),
            onClick = { showEndDatePicker = true }
        )
        if (showEndDatePicker) BelowPill {
            MinimalDatePickerDialog(
                initialTimestamp = state.allDayLastDate().atTimeInEpochMillis(state.hour, state.minute),
                onDismiss = { showEndDatePicker = false },
                onConfirm = { millis ->
                    val endDate = Instant.fromEpochMilliseconds(millis).toLocalDateTime(TimeZone.currentSystemDefault()).date
                    onAllDayChange(allDay.copy(lengthInDays = (state.date.daysUntil(endDate) + 1).coerceAtLeast(1)))
                }
            )
        }
    }
}

/** The chip that shows when an all-day item reminds you and opens a menu to change it. */
@Composable
private fun AllDayReminderChip(
    state: ItemEditorState,
    allDay: AllDaySpan,
    onAllDayChange: (AllDaySpan?) -> Unit,
    onTimeChange: (hour: Int, minute: Int) -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    val reminderTime = formatTimeOfDay(state.hour, state.minute, LocalUsesTwentyFourHourClock.current)

    val menuAnchor = rememberMobileMenuAnchor()
    Box(modifier = Modifier.mobileMenuArea(menuAnchor)) {
        ItemEditorChip(
            label = if (allDay.isReminderOn) reminderTime else stringResource(Res.string.calendar_no_reminder),
            icon = painterResource(if (allDay.isReminderOn) Res.drawable.bell else Res.drawable.bell_off2),
            modifier = Modifier
                .mobileMenuTrigger(menuAnchor)
                .then(if (isDesktopPlatform) Modifier else Modifier.opensMobileMenuOnHold(menuAnchor) { showMenu = true }),
            onClick = { showMenu = true }
        )
        EditorChoiceMenu(
            anchor = menuAnchor,
            expanded = showMenu,
            onDismiss = { showMenu = false },
            choices = listOf(
                EditorChoice(
                    label = stringResource(Res.string.calendar_no_reminder),
                    isSelected = !allDay.isReminderOn,
                    onClick = { onAllDayChange(allDay.copy(isReminderOn = false)) }
                ),
                EditorChoice(
                    label = stringResource(Res.string.calendar_reminder_at_time, reminderTime),
                    subtitle = if (allDay.lengthInDays > 1) stringResource(Res.string.calendar_reminder_on_each_day) else stringResource(Res.string.calendar_reminder_on_this_day),
                    isSelected = allDay.isReminderOn,
                    onClick = { onAllDayChange(allDay.copy(isReminderOn = true)) }
                )
            ),
            customTime = EditorCustomTimeChoice(
                label = stringResource(Res.string.calendar_pick_a_time),
                initialTimestamp = state.toEpochMillis(),
                onTimeChosen = { hour, minute ->
                    onTimeChange(hour, minute)
                    onAllDayChange(allDay.copy(isReminderOn = true))
                }
            )
        )
    }
}

/** The chip that shows the item's category and opens a menu to pick another one. */
@Composable
private fun CategoryChoiceChip(
    categoryId: String?,
    categories: List<CalendarCategory>,
    onCategoryChange: (String?) -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    val category = categories.firstOrNull { it.id == categoryId }
    val noCategoryColor = MaterialTheme.colorScheme.outline

    val menuAnchor = rememberMobileMenuAnchor()
    Box(modifier = Modifier.mobileMenuArea(menuAnchor)) {
        ItemEditorChip(
            label = category?.let { shownCategoryName(it.name) } ?: stringResource(Res.string.calendar_no_category),
            dotColor = category?.colorHex?.toCategoryColor() ?: noCategoryColor,
            modifier = Modifier
                .mobileMenuTrigger(menuAnchor)
                .then(if (isDesktopPlatform) Modifier else Modifier.opensMobileMenuOnHold(menuAnchor) { showMenu = true }),
            onClick = { showMenu = true }
        )
        EditorChoiceMenu(
            anchor = menuAnchor,
            expanded = showMenu,
            onDismiss = { showMenu = false },
            choices = listOf(
                EditorChoice(
                    label = stringResource(Res.string.calendar_no_category),
                    isSelected = category == null,
                    dotColor = noCategoryColor,
                    onClick = { onCategoryChange(null) }
                )
            ) + categories.filterNot { choice -> choice.id == BIRTHDAYS_CATEGORY_ID }.map { choice ->
                EditorChoice(
                    label = choice.name,
                    isSelected = choice.id == category?.id,
                    dotColor = choice.colorHex.toCategoryColor(),
                    onClick = { onCategoryChange(choice.id) }
                )
            }
        )
    }
}

/** The chip that shows the people linked to the item and opens a picker to change them. */
@Composable
private fun PeopleChoiceChip(
    personNoteIds: List<String>,
    shownPeople: List<PersonOption>,
    people: List<PersonOption>,
    onPeopleChange: (List<String>) -> Unit,
    onCreatePerson: (name: String) -> Unit
) {
    var showPicker by remember { mutableStateOf(false) }
    Box {
        ItemEditorChip(
            label = when (shownPeople.size) {
                0 -> stringResource(Res.string.calendar_people)
                1 -> shownPeople.single().displayName()
                else -> pluralStringResource(Res.plurals.calendar_people_count, shownPeople.size, shownPeople.size)
            },
            icon = painterResource(Res.drawable.user2),
            onClick = { showPicker = true }
        )
        if (showPicker) BelowPill {
            PeoplePicker(
                personNoteIds = personNoteIds,
                people = people,
                onPeopleChange = onPeopleChange,
                onCreatePerson = onCreatePerson,
                onDismiss = { showPicker = false }
            )
        }
    }
}

/** The chip that shows how the item repeats and opens the repeat options. */
@Composable
private fun RepeatChip(state: ItemEditorState, isEnabled: Boolean, onRecurrenceChange: (RecurrenceRule?) -> Unit) {
    var showRepeatMenu by remember { mutableStateOf(false) }
    val menuAnchor = rememberMobileMenuAnchor()
    Box(modifier = Modifier.mobileMenuArea(menuAnchor)) {
        ItemEditorChip(
            label = state.recurrenceRule?.let { rule -> formatRecurrenceSummary(rule, state.date) } ?: stringResource(Res.string.calendar_does_not_repeat),
            icon = painterResource(Res.drawable.refresh_cw),
            isEnabled = isEnabled,
            modifier = Modifier
                .mobileMenuTrigger(menuAnchor)
                .then(if (isDesktopPlatform || !isEnabled) Modifier else Modifier.opensMobileMenuOnHold(menuAnchor) { showRepeatMenu = true }),
            onClick = { showRepeatMenu = true }
        )
        RepeatOptionsMenu(
            anchor = menuAnchor,
            expanded = showRepeatMenu,
            initialRule = state.recurrenceRule,
            anchorDate = state.date,
            onDismiss = { showRepeatMenu = false },
            onConfirm = { rule ->
                onRecurrenceChange(rule)
                showRepeatMenu = false
            }
        )
    }
}

/** A small rounded button used for each setting in the item editor, with an optional icon, color dot or leading content. */
@Composable
internal fun ItemEditorChip(
    label: String,
    onClick: (() -> Unit)?,
    icon: Painter? = null,
    dotColor: Color? = null,
    isSelected: Boolean = false,
    isEnabled: Boolean = true,
    opensMenu: Boolean = true,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null
) {
    val contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val containerColor = if (isSelected) MaterialTheme.colorScheme.primary else chipContainerColor()

    Row(
        modifier = modifier
            .alpha(if (isEnabled) 1f else 0.5f)
            .clip(ChipShape)
            .background(containerColor)
            .then(if (onClick != null) Modifier.clickable(enabled = isEnabled, onClick = onClick) else Modifier)
            .padding(horizontal = ChipHorizontalPadding, vertical = ChipVerticalPadding),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                painter = icon,
                contentDescription = null,
                tint = contentColor.copy(alpha = if (isSelected) 1f else 0.7f),
                modifier = Modifier.size(14.dp)
            )
        }
        if (dotColor != null) {
            ChoiceDot(dotColor)
        }
        if (leading != null) {
            leading()
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (opensMenu) {
            Icon(
                painter = painterResource(Res.drawable.chevron_down),
                contentDescription = null,
                tint = contentColor.copy(alpha = 0.7f),
                modifier = Modifier.padding(start = 2.dp).size(14.dp)
            )
        }
    }
}

/** Returns the background color for editor chips, which differs between desktop and phone. */
@Composable
private fun chipContainerColor(): Color = when {
    isDesktopPlatform -> MaterialTheme.colorScheme.surfaceContainerHigh
    else -> MaterialTheme.colorScheme.surfaceVariant
}

/** The small plus or minus pill that shows or hides the extra item settings below it. */
@Composable
private fun DetailsTogglePill(showsDetails: Boolean, onClick: () -> Unit) {
    val labelLineHeight = with(LocalDensity.current) { MaterialTheme.typography.labelSmall.lineHeight.toDp() }
    Box(
        modifier = Modifier
            .height(labelLineHeight + ChipVerticalPadding * 2)
            .clip(ChipShape)
            .background(chipContainerColor())
            .clickable(onClick = onClick)
            .padding(horizontal = ChipHorizontalPadding),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (showsDetails) Icons.Default.Remove else Icons.Default.Add,
            contentDescription = if (showsDetails) stringResource(Res.string.calendar_fewer_details) else stringResource(Res.string.calendar_add_details),
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            modifier = Modifier.size(14.dp)
        )
    }
}

/** Places a menu just below the pill or chip it belongs to. */
@Composable
internal fun BoxScope.BelowPill(menu: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .align(Alignment.BottomStart)
            .offset(y = PillMenuGap)
            .size(0.dp)
    ) {
        menu()
    }
}

/** Draws a small colored circle, used for category colors in menus. */
@Composable
private fun ChoiceDot(color: Color) {
    Box(modifier = Modifier.size(8.dp).background(color, CircleShape))
}

/** A text field with an icon in front, used for the item's link and notes. */
@Composable
private fun ItemDetailField(
    icon: Painter,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    singleLine: Boolean = true,
    onSubmit: (() -> Unit)? = null
) {
    ItemDetailRow(icon = icon) {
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

/** A row with an icon on the left that lines up with the first line of the content next to it. */
@Composable
internal fun ItemDetailRow(icon: Painter, content: @Composable RowScope.() -> Unit) {
    val firstLineHeight = with(LocalDensity.current) { MaterialTheme.typography.bodyLarge.lineHeight.toDp() }
    val iconSize = 16.dp

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            painter = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
            modifier = Modifier
                .padding(top = (firstLineHeight - iconSize) / 2)
                .size(iconSize)
        )
        Spacer(modifier = Modifier.width(12.dp))
        content()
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

private class EditorChoice(
    val label: String,
    val onClick: () -> Unit,
    val subtitle: String? = null,
    val isSelected: Boolean = false,
    val dotColor: Color? = null
)

private class EditorCustomTimeChoice(
    val label: String,
    val initialTimestamp: Long,
    val onTimeChosen: (hour: Int, minute: Int) -> Unit
)

/** A list of choices under a chip, shown as a desktop menu or a phone menu. */
@Composable
private fun BoxScope.EditorChoiceMenu(
    anchor: MobileMenuAnchor,
    expanded: Boolean,
    choices: List<EditorChoice>,
    onDismiss: () -> Unit,
    customTime: EditorCustomTimeChoice? = null
) {
    if (isDesktopPlatform) {
        if (expanded) BelowPill {
            EmberrDesktopMenu(
                expanded = true,
                onDismissRequest = onDismiss,
                modifier = Modifier.widthIn(min = PillMenuMinWidth, max = PillMenuMaxWidth)
            ) {
                choices.forEach { choice ->
                    EmberrDesktopMenuOption(
                        label = choice.label,
                        subtitle = choice.subtitle,
                        isSelected = choice.isSelected,
                        icon = if (choice.dotColor != null) { { ChoiceDot(choice.dotColor) } } else null,
                        onClick = {
                            choice.onClick()
                            onDismiss()
                        }
                    )
                }
                if (customTime != null) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp, horizontal = 12.dp))
                    EmberrDesktopSubmenu(
                        menuWidthEstimate = DesktopTimePickerMenuWidth,
                        anchor = { openPicker, _ ->
                            EmberrDesktopMenuOption(label = customTime.label, onClick = openPicker)
                        }
                    ) { isPickerOpen, closePicker ->
                        MinimalTimePickerDialog(
                            expanded = isPickerOpen,
                            initialTimestamp = customTime.initialTimestamp,
                            onDismiss = closePicker,
                            onConfirm = { hour, minute ->
                                customTime.onTimeChosen(hour, minute)
                                onDismiss()
                            }
                        )
                    }
                }
            }
        }
        return
    }

    var showsCustomTimePicker by remember { mutableStateOf(false) }

    EmberrMobileMenu(anchor = anchor, expanded = expanded && !showsCustomTimePicker, onDismissRequest = onDismiss) {
        choices.forEach { choice ->
            EmberrMobileMenuOption(
                label = choice.label,
                subtitle = choice.subtitle,
                isSelected = choice.isSelected,
                icon = if (choice.dotColor != null) { { ChoiceDot(choice.dotColor) } } else null,
                onClick = {
                    choice.onClick()
                    onDismiss()
                }
            )
        }
        if (customTime != null) {
            EmberrMobileMenuDivider()
            EmberrMobileMenuOption(label = customTime.label, onClick = { showsCustomTimePicker = true })
        }
    }

    if (customTime != null && expanded && showsCustomTimePicker) {
        MinimalTimePickerDialog(
            initialTimestamp = customTime.initialTimestamp,
            onDismiss = {
                showsCustomTimePicker = false
                onDismiss()
            },
            onConfirm = { hour, minute -> customTime.onTimeChosen(hour, minute) }
        )
    }
}

/** The read-only view of an event or task: title, date, time, category, people, repeat, link, location and notes, with a checkbox whose menu sets to-do, in progress or done, and a convert-to-event row for tasks. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ItemViewFields(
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
    val shownTask = state.original?.takeIf { it.isTask }
    val category = categories.firstOrNull { it.id == state.categoryId }
    val usesTwentyFourHourClock = LocalUsesTwentyFourHourClock.current
    val allDay = state.allDay

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 32.dp),
        verticalArrangement = Arrangement.spacedBy(EditorSpacing)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (shownTask != null) {
                val canChangeStatus = inProgressTodosAreOn() && onDoneChange != null && onInProgressChange != null &&
                    shownTask.recurrenceRule == null
                TaskStatusCheckbox(
                    isChecked = shownTask.isDone,
                    isInProgress = showsInProgressMark(shownTask.taskIsInProgress),
                    priority = shownTask.taskPriority,
                    canChangeStatus = canChangeStatus,
                    onCheckedChange = onDoneChange,
                    onInProgressChange = onInProgressChange,
                    countOpenSubtasks = { openSubtaskCount },
                    onCheckWithSubtasks = onCheckWithSubtasks
                )
            }
            Text(
                text = state.name.ifBlank { untitledItemTitle(isTask = shownTask != null) },
                style = ItemTitleStyle,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (onDelete != null) DeleteItemButton(alignedTo = ItemTitleStyle, isTask = shownTask != null, onDelete = onDelete)
        }

        val timeSuffix = formatItemTimeSuffix(state, usesTwentyFourHourClock)
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(formatEditorDate(state.date)) }
                append(timeSuffix)
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface
        )

        Column(verticalArrangement = Arrangement.spacedBy(PeopleRowSpacing)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ChipSpacing),
                verticalArrangement = Arrangement.spacedBy(ChipSpacing)
            ) {
                if (shownTask != null) {
                    val priorityName = shownTask.taskPriority.fullName()
                    if (priorityName != null) {
                        ItemEditorChip(
                            label = priorityName,
                            leading = { PriorityMarks(shownTask.taskPriority) },
                            opensMenu = false,
                            onClick = null
                        )
                    }
                }
                if (category != null) {
                    ItemEditorChip(
                        label = shownCategoryName(category.name),
                        dotColor = category.colorHex.toCategoryColor(),
                        opensMenu = false,
                        onClick = null
                    )
                }
                if (allDay == null) {
                    ItemEditorChip(
                        label = formatDuration(state.durationMinutes),
                        icon = painterResource(Res.drawable.clock_circle),
                        opensMenu = false,
                        onClick = null
                    )
                } else {
                    ItemEditorChip(
                        label = pluralStringResource(Res.plurals.calendar_day_count, allDay.lengthInDays, allDay.lengthInDays),
                        icon = painterResource(Res.drawable.calendar),
                        opensMenu = false,
                        onClick = null
                    )
                    ItemEditorChip(
                        label = if (allDay.isReminderOn) formatTimeOfDay(state.hour, state.minute, usesTwentyFourHourClock) else stringResource(Res.string.calendar_no_reminder),
                        icon = painterResource(if (allDay.isReminderOn) Res.drawable.bell else Res.drawable.bell_off2),
                        opensMenu = false,
                        onClick = null
                    )
                }
                state.recurrenceRule?.let { rule ->
                    ItemEditorChip(
                        label = formatRecurrenceSummary(rule, state.date),
                        icon = painterResource(Res.drawable.refresh_cw),
                        opensMenu = false,
                        onClick = null
                    )
                }
            }

            if (shownPeople.isNotEmpty()) {
                ItemPeopleRow(people = shownPeople, onRemovePerson = null, onOpenPerson = onOpenPerson)
            }
        }

        if (state.url.isNotBlank()) {
            val uriHandler = LocalUriHandler.current
            ItemDetailRow(icon = painterResource(Res.drawable.link)) {
                Text(
                    text = state.url,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { try { uriHandler.openUri(state.url) } catch (_: Exception) {} }
                )
            }
        }
        if (state.location.isNotBlank()) {
            val uriHandler = LocalUriHandler.current
            val locationInteractionSource = remember { MutableInteractionSource() }
            val isLocationHovered by locationInteractionSource.collectIsHoveredAsState()
            val isLocationPressed by locationInteractionSource.collectIsPressedAsState()
            ItemDetailRow(icon = painterResource(Res.drawable.map_pin)) {
                Box(modifier = Modifier.weight(1f)) {
                    IconTooltip(text = stringResource(Res.string.calendar_open_in_openstreetmap).takeIf { isDesktopPlatform }) {
                        Text(
                            text = state.location,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.primary,
                            textDecoration = if (isLocationHovered || isLocationPressed) TextDecoration.Underline else null,
                            modifier = Modifier
                                .hoverable(locationInteractionSource)
                                .clickable(interactionSource = locationInteractionSource, indication = null) {
                                    openFirstMapAddress(
                                        uriHandler = uriHandler,
                                        addresses = MapAddresses.addressesToTry(state.location, state.locationCoordinates, isDesktopPlatform)
                                    )
                                }
                        )
                    }
                }
            }
        }
        if (state.description.isNotBlank()) {
            ItemDetailRow(icon = painterResource(Res.drawable.doc_text)) {
                Text(
                    text = state.description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        if (sourceNoteTitle != null && onOpenSourceNote != null) {
            ItemDetailRow(icon = painterResource(Res.drawable.file_text)) {
                Text(
                    text = sourceNoteTitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenSourceNote)
                )
            }
        }
        if (onConvertToEvent != null) {
            ItemDetailRow(icon = painterResource(Res.drawable.calendar)) {
                Text(
                    text = stringResource(Res.string.calendar_convert_to_event),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onConvertToEvent)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            EmberrButtonSecondary(text = stringResource(Res.string.common_close), onClick = onClose, modifier = Modifier.weight(1f))
            EmberrButtonPrimary(text = stringResource(Res.string.calendar_edit), onClick = onEditClick, modifier = Modifier.weight(1f))
        }
    }
}

/** Shows a picker at the tap point on desktop, or as-is on phone, where the picker opens its own sheet. */
@Composable
private fun PickerAtTap(tapAnchor: MenuTapAnchor, desktopMenuWidth: Dp, picker: @Composable () -> Unit) {
    if (isDesktopPlatform) MenuAtTap(tapAnchor, menuWidth = desktopMenuWidth, menu = picker) else picker()
}
