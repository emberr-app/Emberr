// The chips that open a menu or picker to change an item's length, category, people and repeat.
package com.emberr.presentation.calendar.itemeditor

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.RecurrenceRule
import com.emberr.domain.people.BIRTHDAYS_CATEGORY_ID
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.time.MINUTES_PER_DAY
import com.emberr.domain.util.time.MINUTES_PER_HOUR
import com.emberr.presentation.calendar.CalendarCategory
import com.emberr.presentation.calendar.ItemEditorState
import com.emberr.presentation.calendar.RepeatOptionsMenu
import com.emberr.presentation.calendar.allDayLastDate
import com.emberr.presentation.calendar.atTimeInEpochMillis
import com.emberr.presentation.calendar.formatDuration
import com.emberr.presentation.calendar.formatRecurrenceSummary
import com.emberr.presentation.calendar.toCategoryColor
import com.emberr.presentation.calendar.toEndEpochMillis
import com.emberr.presentation.shared.components.menus.mobileMenuArea
import com.emberr.presentation.shared.components.menus.mobileMenuTrigger
import com.emberr.presentation.shared.components.menus.opensMobileMenuOnHold
import com.emberr.presentation.shared.components.menus.rememberMobileMenuAnchor
import com.emberr.presentation.shared.components.people.PeoplePicker
import com.emberr.presentation.shared.components.people.PersonOption
import com.emberr.presentation.shared.components.people.displayName
import com.emberr.presentation.shared.components.reminders.MinimalDatePickerDialog
import com.emberr.presentation.shared.components.text.shownCategoryName
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar
import emberr.shared.generated.resources.calendar_custom_end_time
import emberr.shared.generated.resources.calendar_day_count
import emberr.shared.generated.resources.calendar_does_not_repeat
import emberr.shared.generated.resources.calendar_no_category
import emberr.shared.generated.resources.calendar_people
import emberr.shared.generated.resources.calendar_people_count
import emberr.shared.generated.resources.clock_circle
import emberr.shared.generated.resources.refresh_cw
import emberr.shared.generated.resources.user2
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private const val SHORTEST_DURATION_IN_MINUTES = 5
private val DurationPresetsInMinutes = listOf(15, 30, 45, 60, 90, 120)

/** The chip that shows how long the item lasts and opens a menu to change it. */
@Composable
internal fun DurationChip(state: ItemEditorState, onDurationChange: (minutes: Int) -> Unit) {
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
                    val startTotal = state.hour * MINUTES_PER_HOUR + state.minute
                    var endTotal = hour * MINUTES_PER_HOUR + minute
                    if (endTotal <= startTotal) endTotal += MINUTES_PER_DAY
                    onDurationChange((endTotal - startTotal).coerceAtLeast(SHORTEST_DURATION_IN_MINUTES))
                }
            )
        )
    }
}

/** The chip that shows how many days an all-day item lasts and opens a picker for its last day. */
@Composable
internal fun AllDayLengthChip(state: ItemEditorState, allDay: AllDaySpan, onAllDayChange: (AllDaySpan?) -> Unit) {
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

/** The chip that shows the item's category and opens a menu to pick another one. */
@Composable
internal fun CategoryChoiceChip(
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
internal fun PeopleChoiceChip(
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
internal fun RepeatChip(state: ItemEditorState, isEnabled: Boolean, onRecurrenceChange: (RecurrenceRule?) -> Unit) {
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
            },
            onRuleChange = { rule -> onRecurrenceChange(rule) }
        )
    }
}
