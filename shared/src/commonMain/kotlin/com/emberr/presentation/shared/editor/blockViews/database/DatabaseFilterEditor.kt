// One database filter's editor, used by the Filter menu, color rules and the table header: its condition and value pickers.
package com.emberr.presentation.shared.editor.blockViews.database

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.emberr.domain.database.filterConditionsFor
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseDateRange
import com.emberr.domain.model.DatabaseFilter
import com.emberr.domain.model.DatabaseFilterCondition
import com.emberr.domain.model.DatabaseRelativeDate
import com.emberr.domain.model.PropertyValueType
import com.emberr.domain.model.tagPoolKey
import com.emberr.domain.model.valueTypeOf
import com.emberr.presentation.shared.components.buttons.MenuChoiceButton
import com.emberr.presentation.shared.components.controls.EmberrTextField
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.people.PersonAvatar
import com.emberr.presentation.shared.components.people.displayName
import com.emberr.presentation.shared.components.people.rememberPeopleToPick
import com.emberr.presentation.shared.components.reminders.MinimalDatePickerDialog
import com.emberr.presentation.shared.editor.blockViews.property.PropertyTagChip
import com.emberr.presentation.shared.editor.blockViews.property.formatPropertyDate
import com.emberr.presentation.shared.editor.blockViews.property.rememberPropertyTagColor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.database_exact_date
import emberr.shared.generated.resources.database_exact_date_value
import emberr.shared.generated.resources.database_no_options_saved_yet
import emberr.shared.generated.resources.database_no_people_added_yet
import emberr.shared.generated.resources.database_pick_a_date
import emberr.shared.generated.resources.database_pick_a_person
import emberr.shared.generated.resources.database_pick_a_range
import emberr.shared.generated.resources.database_pick_an_option
import emberr.shared.generated.resources.database_remove_filter
import emberr.shared.generated.resources.database_type_a_number
import emberr.shared.generated.resources.database_type_a_value
import emberr.shared.generated.resources.x
import kotlin.time.Instant
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val FilterEditorVerticalPadding = 8.dp
private val FilterValueTopGap = 8.dp
private const val RemoveIconAlpha = 0.6f
private val RemoveIconPadding = 4.dp
private val RemoveIconSize = 14.dp
private val PersonValueAvatarSize = 20.dp
private val PersonValueAvatarGap = 8.dp
private val PersonChoiceAvatarSize = 16.dp
private val ValueBoxCornerRadius = 12.dp
private const val ValueBoxTintAlpha = 0.06f
private val ValueBoxHorizontalPadding = 12.dp
private val ValueBoxVerticalPadding = 10.dp
private val OptionColorDotSize = 12.dp

/** Shows one filter: its condition picker, a remove button, and the value field that fits the column's type. */
@Composable
internal fun DatabaseFilterEditor(
    block: DatabaseBlock,
    filter: DatabaseFilter,
    editor: DatabaseBlockEditor,
    onChange: ((DatabaseFilter) -> DatabaseFilter) -> Unit,
    onRemove: () -> Unit,
    removeLabel: String = stringResource(Res.string.database_remove_filter)
) {
    val valueType = block.valueTypeOf(filter.target) ?: PropertyValueType.TEXT
    val columnLabel = block.displayLabelOf(filter.target)

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = DatabaseMenuRowInset, vertical = FilterEditorVerticalPadding)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DatabaseMenuLayer(
                title = columnLabel,
                anchor = { openLayer ->
                    MenuChoiceButton(text = filter.condition.displayName(), onClick = openLayer)
                },
                anchorIsMenuRow = false
            ) { closeLayerAnd ->
                DatabaseConditionChoices(
                    valueType = valueType,
                    selectedCondition = filter.condition,
                    onPick = { condition -> closeLayerAnd { onChange { it.copy(condition = condition) } } }
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            IconTooltip(text = removeLabel) {
                Icon(
                    painter = painterResource(Res.drawable.x),
                    contentDescription = removeLabel,
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = RemoveIconAlpha),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onRemove)
                        .padding(RemoveIconPadding)
                        .size(RemoveIconSize)
                )
            }
        }

        if (filter.condition.needsValue) {
            Spacer(modifier = Modifier.height(FilterValueTopGap))
            when {
                valueType.holdsDate && filter.condition == DatabaseFilterCondition.IS_WITHIN -> DatabaseFilterDateRangeValue(
                    title = columnLabel,
                    dateRange = filter.dateRange,
                    onDateRangeChosen = { dateRange -> onChange { it.copy(dateRange = dateRange) } }
                )
                valueType.holdsDate -> DatabaseFilterDateValue(
                    title = columnLabel,
                    date = filter.date,
                    relativeDate = filter.relativeDate,
                    onRelativeDateChosen = { relativeDate -> onChange { it.copy(relativeDate = relativeDate, date = null) } },
                    onDateChosen = { date -> onChange { it.copy(date = date, relativeDate = null) } }
                )
                valueType.holdsTags -> DatabaseMenuLayer(
                    title = columnLabel,
                    anchor = { openLayer -> DatabaseFilterOptionValue(tagName = filter.tagName, tagPoolKey = filter.target.tagPoolKey, onClick = openLayer) },
                    anchorIsMenuRow = false
                ) { closeLayerAnd ->
                    DatabaseOptionChoices(
                        filter = filter,
                        editor = editor,
                        onPick = { tagName -> closeLayerAnd { onChange { it.copy(tagName = tagName) } } }
                    )
                }
                valueType.holdsPeople -> DatabaseMenuLayer(
                    title = columnLabel,
                    anchor = { openLayer -> DatabaseFilterPersonValue(personNoteId = filter.personNoteId, onClick = openLayer) },
                    anchorIsMenuRow = false
                ) { closeLayerAnd ->
                    DatabaseFilterPersonChoices(
                        selectedPersonNoteId = filter.personNoteId,
                        onPick = { personNoteId -> closeLayerAnd { onChange { it.copy(personNoteId = personNoteId) } } }
                    )
                }
                else -> EmberrTextField(
                    value = filter.text,
                    onValueChange = { text -> onChange { it.copy(text = text) } },
                    placeholder = stringResource(if (valueType.holdsNumber) Res.string.database_type_a_number else Res.string.database_type_a_value),
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = if (valueType.holdsNumber) KeyboardOptions(keyboardType = KeyboardType.Decimal) else KeyboardOptions.Default
                )
            }
        }
    }
}

/** Shows the date a filter compares with, picked from relative dates or an exact date in a date picker. */
@Composable
private fun DatabaseFilterDateValue(
    title: String,
    date: LocalDate?,
    relativeDate: DatabaseRelativeDate?,
    onRelativeDateChosen: (DatabaseRelativeDate) -> Unit,
    onDateChosen: (LocalDate) -> Unit
) {
    var showDatePicker by remember { mutableStateOf(false) }
    val timeZone = TimeZone.currentSystemDefault()
    val shownValue = when {
        relativeDate != null -> relativeDate.displayName()
        date != null -> formatPropertyDate(date)
        else -> null
    }

    DatabaseMenuLayer(
        title = title,
        anchor = { openLayer ->
            DatabaseFilterValueBox(onClick = openLayer) {
                DatabaseFilterValueText(text = shownValue ?: stringResource(Res.string.database_pick_a_date), isPlaceholder = shownValue == null)
            }
        },
        anchorIsMenuRow = false
    ) { closeLayerAnd ->
        DatabaseRelativeDate.entries.forEach { option ->
            DatabaseMenuOption(
                label = option.displayName(),
                isSelected = option == relativeDate,
                onClick = { closeLayerAnd { onRelativeDateChosen(option) } }
            )
        }
        DatabaseMenuSectionDivider()
        val exactDateLabel = if (date == null) {
            stringResource(Res.string.database_exact_date)
        } else {
            stringResource(Res.string.database_exact_date_value, formatPropertyDate(date))
        }
        DatabaseMenuOption(
            label = exactDateLabel,
            isSelected = relativeDate == null && date != null,
            onClick = { closeLayerAnd { showDatePicker = true } }
        )
    }

    if (showDatePicker) {
        MinimalDatePickerDialog(
            initialTimestamp = date?.atStartOfDayIn(timeZone)?.toEpochMilliseconds(),
            onDismiss = { showDatePicker = false },
            onConfirm = { selectedMillis ->
                onDateChosen(Instant.fromEpochMilliseconds(selectedMillis).toLocalDateTime(timeZone).date)
                showDatePicker = false
            }
        )
    }
}

/** Shows the date range a filter uses, picked from a list of ranges such as this week. */
@Composable
private fun DatabaseFilterDateRangeValue(
    title: String,
    dateRange: DatabaseDateRange?,
    onDateRangeChosen: (DatabaseDateRange) -> Unit
) {
    DatabaseMenuLayer(
        title = title,
        anchor = { openLayer ->
            DatabaseFilterValueBox(onClick = openLayer) {
                DatabaseFilterValueText(text = dateRange?.displayName() ?: stringResource(Res.string.database_pick_a_range), isPlaceholder = dateRange == null)
            }
        },
        anchorIsMenuRow = false
    ) { closeLayerAnd ->
        DatabaseDateRange.entries.forEach { option ->
            DatabaseMenuOption(
                label = option.displayName(),
                isSelected = option == dateRange,
                onClick = { closeLayerAnd { onDateRangeChosen(option) } }
            )
        }
    }
}

/** Shows a filter value's text, in grey when it is only a placeholder. */
@Composable
private fun DatabaseFilterValueText(text: String, isPlaceholder: Boolean) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = if (isPlaceholder) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface
    )
}

/** Shows the option a filter looks for as a chip, or a prompt to pick one. */
@Composable
private fun DatabaseFilterOptionValue(tagName: String?, tagPoolKey: String?, onClick: () -> Unit) {
    DatabaseFilterValueBox(onClick = onClick) {
        if (tagName == null) {
            Text(text = stringResource(Res.string.database_pick_an_option), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.outline)
        } else {
            PropertyTagChip(tagName = tagName, tagPoolKey = tagPoolKey, textStyle = MaterialTheme.typography.labelSmall)
        }
    }
}

/** Shows the person a filter looks for with their avatar, or a prompt to pick one. */
@Composable
private fun DatabaseFilterPersonValue(personNoteId: String?, onClick: () -> Unit) {
    val person = rememberPeopleToPick()?.firstOrNull { it.id == personNoteId }
    DatabaseFilterValueBox(onClick = onClick) {
        if (person == null) {
            DatabaseFilterValueText(text = stringResource(Res.string.database_pick_a_person), isPlaceholder = true)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PersonAvatar(personNoteId = person.id, name = person.name, icon = person.icon, photoPath = person.photoPath, size = PersonValueAvatarSize)
                Spacer(modifier = Modifier.width(PersonValueAvatarGap))
                DatabaseFilterValueText(text = person.displayName(), isPlaceholder = false)
            }
        }
    }
}

/** Lists the people that can be picked for a filter, ticking the chosen one. */
@Composable
private fun DatabaseFilterPersonChoices(selectedPersonNoteId: String?, onPick: (String) -> Unit) {
    val people = rememberPeopleToPick().orEmpty()
    if (people.isEmpty()) {
        DatabaseMenuMessage(text = stringResource(Res.string.database_no_people_added_yet), color = MaterialTheme.colorScheme.outline)
    }
    people.forEach { person ->
        DatabaseMenuOption(
            label = person.displayName(),
            isSelected = person.id == selectedPersonNoteId,
            icon = { PersonAvatar(personNoteId = person.id, name = person.name, icon = person.icon, photoPath = person.photoPath, size = PersonChoiceAvatarSize) },
            onClick = { onPick(person.id) }
        )
    }
}

/** Shows a filter value in a rounded, lightly filled box that opens its picker when clicked. */
@Composable
private fun DatabaseFilterValueBox(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ValueBoxCornerRadius))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = ValueBoxTintAlpha))
            .clickable(onClick = onClick)
            .padding(horizontal = ValueBoxHorizontalPadding, vertical = ValueBoxVerticalPadding)
    ) {
        content()
    }
}

/** Lists the filter conditions that fit [valueType], ticking the chosen one. */
@Composable
private fun DatabaseConditionChoices(
    valueType: PropertyValueType,
    selectedCondition: DatabaseFilterCondition,
    onPick: (DatabaseFilterCondition) -> Unit
) {
    filterConditionsFor(valueType).forEach { condition ->
        DatabaseMenuOption(
            label = condition.displayName(),
            isSelected = condition == selectedCondition,
            onClick = { onPick(condition) }
        )
    }
}

/** Lists the saved options of the filter's column with their colors, ticking the chosen one. */
@Composable
private fun DatabaseOptionChoices(
    filter: DatabaseFilter,
    editor: DatabaseBlockEditor,
    onPick: (String) -> Unit
) {
    val tagPoolKey = filter.target.tagPoolKey
    val savedTags by remember(tagPoolKey) {
        if (tagPoolKey == null) flowOf(emptyList()) else editor.savedTagsOf(tagPoolKey)
    }.collectAsState(initial = emptyList())
    val tagNames = (savedTags.map { it.name } + listOfNotNull(filter.tagName)).distinctBy { it.lowercase() }

    if (tagNames.isEmpty()) {
        DatabaseMenuMessage(text = stringResource(Res.string.database_no_options_saved_yet), color = MaterialTheme.colorScheme.outline)
    }
    tagNames.forEach { tagName ->
        DatabaseMenuOption(
            label = tagName,
            isSelected = tagName.equals(filter.tagName, ignoreCase = true),
            icon = {
                Box(
                    modifier = Modifier
                        .size(OptionColorDotSize)
                        .clip(CircleShape)
                        .background(rememberPropertyTagColor(tagPoolKey, tagName))
                )
            },
            onClick = { onPick(tagName) }
        )
    }
}
