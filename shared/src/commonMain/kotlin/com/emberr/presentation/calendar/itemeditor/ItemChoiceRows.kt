// The rows that open a menu or picker to change an item's category, people and repeat.
package com.emberr.presentation.calendar.itemeditor

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import com.emberr.domain.model.RecurrenceRule
import com.emberr.domain.people.BIRTHDAYS_CATEGORY_ID
import com.emberr.presentation.calendar.CalendarCategory
import com.emberr.presentation.calendar.RepeatOptionsMenu
import com.emberr.presentation.calendar.toCategoryColor
import com.emberr.presentation.shared.components.people.PeoplePicker
import com.emberr.presentation.shared.components.people.PersonOption
import com.emberr.presentation.shared.components.people.displayName
import com.emberr.presentation.shared.components.text.shownCategoryName
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar_category
import emberr.shared.generated.resources.calendar_does_not_repeat
import emberr.shared.generated.resources.calendar_no_category
import emberr.shared.generated.resources.calendar_people
import emberr.shared.generated.resources.editor_repeat
import emberr.shared.generated.resources.refresh_cw
import emberr.shared.generated.resources.user2
import org.jetbrains.compose.resources.stringResource

/** The row that shows the item's category and opens a menu to pick another one. */
@Composable
internal fun CategoryChoiceRow(
    categoryId: String?,
    categories: List<CalendarCategory>,
    onCategoryChange: (String?) -> Unit
) {
    val category = categories.firstOrNull { it.id == categoryId }
    val noCategoryColor = MaterialTheme.colorScheme.outline
    val noCategoryLabel = stringResource(Res.string.calendar_no_category)

    ItemMenuRow(
        iconDescription = stringResource(Res.string.calendar_category),
        value = if (category == null) noCategoryLabel else shownCategoryName(category.name),
        isSet = category != null,
        leading = { ChoiceDot(category?.colorHex?.toCategoryColor() ?: noCategoryColor) }
    ) { anchor, isOpen, closeMenu ->
        val noCategoryChoice = EditorChoice(
            label = noCategoryLabel,
            isSelected = category == null,
            dotColor = noCategoryColor,
            onClick = { onCategoryChange(null) }
        )
        val categoryChoices = categories.filterNot { choice -> choice.id == BIRTHDAYS_CATEGORY_ID }.map { choice ->
            EditorChoice(
                label = choice.name,
                isSelected = choice.id == category?.id,
                dotColor = choice.colorHex.toCategoryColor(),
                onClick = { onCategoryChange(choice.id) }
            )
        }
        EditorChoiceMenu(
            anchor = anchor,
            expanded = isOpen,
            onDismiss = closeMenu,
            choices = listOf(noCategoryChoice) + categoryChoices
        )
    }
}

/** The row that names the people linked to the item and opens a picker to change them. */
@Composable
internal fun PeopleChoiceRow(
    personNoteIds: List<String>,
    shownPeople: List<PersonOption>,
    people: List<PersonOption>,
    onPeopleChange: (List<String>) -> Unit,
    onCreatePerson: (name: String) -> Unit
) {
    val names = shownPeople.map { person -> person.displayName() }
    val peopleLabel = stringResource(Res.string.calendar_people)

    ItemMenuRow(
        iconDescription = peopleLabel,
        value = if (names.isEmpty()) peopleLabel else names.joinToString(", "),
        isSet = names.isNotEmpty(),
        leading = { ItemRowIcon(Res.drawable.user2) }
    ) { _, isOpen, closeMenu ->
        if (isOpen) BelowRowValue {
            PeoplePicker(
                personNoteIds = personNoteIds,
                people = people,
                onPeopleChange = onPeopleChange,
                onCreatePerson = onCreatePerson,
                onDismiss = closeMenu
            )
        }
    }
}

/** The row that shows how the item repeats and opens the repeat options. */
@Composable
internal fun RepeatChoiceRow(state: ItemEditorState, isEnabled: Boolean, onRecurrenceChange: (RecurrenceRule?) -> Unit) {
    val rule = state.recurrenceRule

    ItemMenuRow(
        iconDescription = stringResource(Res.string.editor_repeat),
        value = if (rule == null) stringResource(Res.string.calendar_does_not_repeat) else formatRecurrenceSummary(rule, state.date),
        isSet = rule != null,
        leading = { ItemRowIcon(Res.drawable.refresh_cw) },
        isEnabled = isEnabled
    ) { anchor, isOpen, closeMenu ->
        RepeatOptionsMenu(
            anchor = anchor,
            expanded = isOpen,
            initialRule = rule,
            anchorDate = state.date,
            onDismiss = closeMenu,
            onConfirm = { newRule ->
                onRecurrenceChange(newRule)
                closeMenu()
            },
            onRuleChange = { newRule -> onRecurrenceChange(newRule) }
        )
    }
}
