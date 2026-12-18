// A row's property values in the short form that gallery cards, board cards and list rows show them.
package com.emberr.presentation.shared.editor.blockViews.database

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.emberr.domain.database.DatabaseRow
import com.emberr.domain.database.FormulaValue
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DatabaseNumberFormat
import com.emberr.domain.model.PropertyBlock
import com.emberr.domain.model.columnKey
import com.emberr.domain.model.numberOrNull
import com.emberr.presentation.shared.components.people.PersonPill
import com.emberr.presentation.shared.components.people.rememberPeopleToPick
import com.emberr.presentation.shared.editor.blockViews.property.PropertyTagChip
import com.emberr.presentation.shared.editor.blockViews.property.displayLabel
import com.emberr.presentation.shared.editor.blockViews.property.formatPropertyDateRange
import com.emberr.presentation.shared.editor.blockViews.property.peopleLinkedBy
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.check
import org.jetbrains.compose.resources.painterResource

private const val CARD_VALUE_ALPHA = 0.75f
private val CardValueGap = 4.dp
private val CheckIconSize = 14.dp

/** Shows one column's value of a row the short way cards and list rows show it, or nothing when it has none. */
@Composable
internal fun DatabaseRowValue(
    block: DatabaseBlock,
    row: DatabaseRow,
    column: DatabaseColumnTarget,
    inSelectionMode: Boolean,
    onOpen: () -> Unit,
    numberModifier: Modifier = Modifier.fillMaxWidth()
) {
    if (!row.showsValueAt(column)) return
    val formulaResult = row.formulaResult(column)
    val cell = row.cell(column)
    val numberFormat = block.numberFormats[column.columnKey]
    if (formulaResult != null) {
        DatabaseCardFormulaValue(result = formulaResult, numberFormat = numberFormat, numberModifier = numberModifier)
    } else if (cell != null) {
        DatabaseCardValue(cell = cell, numberFormat = numberFormat, numberModifier = numberModifier, onOpenRow = { if (!inSelectionMode) onOpen() })
    }
}

/** Tells whether a row has something in [column] that a card or list row would show. */
internal fun DatabaseRow.showsValueAt(column: DatabaseColumnTarget): Boolean {
    val formulaResult = formulaResult(column)
    if (formulaResult != null) return formulaResult !is FormulaValue.Error && formulaResult.displayText.isNotBlank()
    val cell = cell(column) ?: return false
    return cell.hasValueToShowOnCard(personNamesById)
}

/** Tells whether a cell holds a value worth showing: tags, a linked person still in the app, a tick, a date or text. */
private fun PropertyBlock.hasValueToShowOnCard(personNamesById: Map<String, String>): Boolean = when {
    valueType.holdsTags -> tags.isNotEmpty()
    valueType.holdsPeople -> personNoteIds.any { it in personNamesById }
    valueType.holdsCheck -> isChecked
    valueType.holdsDate -> date != null
    else -> text.isNotBlank()
}

/** Shows a formula's result: a formatted number when the column has a number format, otherwise its text. */
@Composable
private fun DatabaseCardFormulaValue(result: FormulaValue, numberFormat: DatabaseNumberFormat?, numberModifier: Modifier) {
    if (result is FormulaValue.NumberValue && numberFormat != null) {
        DatabaseCardNumberValue(number = result.number, numberFormat = numberFormat, modifier = numberModifier)
        return
    }
    Text(
        text = result.textToShow(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = CARD_VALUE_ALPHA),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

/** Shows a cell's value in its short form: a number, tag chips, people, a tick, a date or one line of text. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DatabaseCardValue(cell: PropertyBlock, numberFormat: DatabaseNumberFormat?, numberModifier: Modifier, onOpenRow: () -> Unit) {
    val valueColor = MaterialTheme.colorScheme.onSurface.copy(alpha = CARD_VALUE_ALPHA)
    val number = cell.numberOrNull()
    when {
        number != null && numberFormat != null -> DatabaseCardNumberValue(number = number, numberFormat = numberFormat, modifier = numberModifier)
        cell.valueType.holdsTags -> {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(CardValueGap),
                verticalArrangement = Arrangement.spacedBy(CardValueGap)
            ) {
                cell.tags.forEach { tagName ->
                    PropertyTagChip(tagName = tagName, tagPoolKey = cell.tagPoolKey, textStyle = MaterialTheme.typography.labelSmall)
                }
            }
        }
        cell.valueType.holdsPeople -> {
            val people = rememberPeopleToPick().orEmpty()
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(CardValueGap),
                verticalArrangement = Arrangement.spacedBy(CardValueGap)
            ) {
                peopleLinkedBy(cell, people).forEach { person ->
                    PersonPill(person = person, onOpen = onOpenRow, onRemove = null)
                }
            }
        }
        cell.valueType.holdsCheck -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(Res.drawable.check),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(CheckIconSize)
                )
                Spacer(modifier = Modifier.width(CardValueGap))
                Text(text = cell.displayLabel(), style = MaterialTheme.typography.labelSmall, color = valueColor, maxLines = 1)
            }
        }
        cell.valueType.holdsDate -> if (cell.date != null) {
            Text(text = formatPropertyDateRange(cell.dateRange, LocalUsesTwentyFourHourClock.current), style = MaterialTheme.typography.labelSmall, color = valueColor, maxLines = 1)
        }
        else -> {
            Text(
                text = cell.text.trim(),
                style = MaterialTheme.typography.labelSmall,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Shows a number in the column's number format, in the small grey style of card values. */
@Composable
private fun DatabaseCardNumberValue(number: Double, numberFormat: DatabaseNumberFormat, modifier: Modifier) {
    DatabaseNumberValue(
        number = number,
        format = numberFormat,
        textColor = MaterialTheme.colorScheme.onSurface.copy(alpha = CARD_VALUE_ALPHA),
        alignment = null,
        modifier = modifier,
        textStyle = MaterialTheme.typography.labelSmall
    )
}
