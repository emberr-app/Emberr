// Grouping database rows by a column, as Board and List show them: the groups, their labels and their calculation text.
package com.emberr.presentation.shared.editor.blockViews.database

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.emberr.domain.database.DatabaseBoardGroup
import com.emberr.domain.database.DatabaseBoardGroupValue
import com.emberr.domain.database.DatabaseRow
import com.emberr.domain.database.boardGroups
import com.emberr.domain.database.calculate
import com.emberr.domain.database.calculationsFor
import com.emberr.domain.database.columnWithKey
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DatabaseDateGrouping
import com.emberr.domain.model.DatabaseView
import com.emberr.domain.model.PropertyValueType
import com.emberr.domain.model.columnKey
import com.emberr.domain.model.tagPoolKey
import com.emberr.domain.model.valueTypeOf
import com.emberr.domain.util.time.DateTextStyle
import com.emberr.domain.util.time.formatDate
import com.emberr.presentation.shared.components.controls.EmberrCheckbox
import com.emberr.presentation.shared.components.people.PersonAvatar
import com.emberr.presentation.shared.components.people.rememberPeopleToPick
import com.emberr.presentation.shared.editor.blockViews.property.PropertyTagChip
import com.emberr.presentation.shared.editor.blockViews.property.formatPropertyDate
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.database_calculation_with_value
import emberr.shared.generated.resources.database_checked
import emberr.shared.generated.resources.database_no_column_value
import emberr.shared.generated.resources.database_unchecked
import emberr.shared.generated.resources.database_week_of_date
import kotlinx.coroutines.flow.flowOf
import org.jetbrains.compose.resources.stringResource

private val GroupLabelAvatarSize = 20.dp
private val GroupLabelIconGap = 6.dp

/** Sorts rows into the groups of [groupColumn]; a tag column also gets a group for every saved option, even one with no rows. */
@Composable
internal fun rememberRowGroups(
    rows: List<DatabaseRow>,
    groupColumn: DatabaseColumnTarget,
    valueType: PropertyValueType,
    dateGrouping: DatabaseDateGrouping,
    editor: DatabaseBlockEditor
): List<DatabaseBoardGroup> {
    val tagPoolKey = groupColumn.tagPoolKey
    val savedOptions by remember(tagPoolKey, valueType) {
        if (valueType.holdsTags && tagPoolKey != null) editor.savedTagsOf(tagPoolKey) else flowOf(emptyList())
    }.collectAsState(initial = emptyList())
    return remember(rows, groupColumn, valueType, savedOptions, dateGrouping) {
        boardGroups(rows, groupColumn, valueType, savedOptions.map { it.name }, dateGrouping)
    }
}

/** Returns a function that turns a group's rows into its calculation text, such as "Sum 12", or null when the view has none. */
@Composable
internal fun rememberGroupCalculationLabel(block: DatabaseBlock, view: DatabaseView): @Composable (List<DatabaseRow>) -> String? {
    val calculationColumn = block.columnWithKey(view.groupCalculationColumnKey)
    val calculationValueType = if (calculationColumn == null) null else block.valueTypeOf(calculationColumn)
    val savedCalculation = view.groupCalculation
    val calculationFitsColumn = savedCalculation != null && calculationValueType != null && savedCalculation in calculationsFor(calculationValueType)
    val calculation = if (calculationFitsColumn) savedCalculation else null
    val numberFormat = if (calculationColumn == null) null else block.numberFormats[calculationColumn.columnKey]
    val calculateForRows = remember(calculationColumn, calculationValueType, calculation) {
        { groupRows: List<DatabaseRow> ->
            if (calculationColumn == null || calculationValueType == null || calculation == null) {
                null
            } else {
                calculate(groupRows, calculationColumn, calculationValueType, calculation)
            }
        }
    }
    return { groupRows ->
        val result = calculateForRows(groupRows)
        if (calculation == null || result == null) {
            null
        } else {
            stringResource(Res.string.database_calculation_with_value, calculation.shortDisplayName(), result.displayTextIn(numberFormat))
        }
    }
}

/** Shows what a group holds: an option chip, a person, a checkbox state or a date period. */
@Composable
internal fun DatabaseBoardGroupLabel(value: DatabaseBoardGroupValue, columnLabel: String, tagPoolKey: String?) {
    when (value) {
        is DatabaseBoardGroupValue.Option -> PropertyTagChip(
            tagName = value.name,
            tagPoolKey = tagPoolKey,
            textStyle = MaterialTheme.typography.labelSmall
        )
        is DatabaseBoardGroupValue.Person -> Row(verticalAlignment = Alignment.CenterVertically) {
            val person = rememberPeopleToPick()?.firstOrNull { it.id == value.personNoteId }
            PersonAvatar(personNoteId = value.personNoteId, name = value.name, icon = person?.icon, photoPath = person?.photoPath, size = GroupLabelAvatarSize)
            Spacer(modifier = Modifier.width(GroupLabelIconGap))
            Text(
                text = value.name,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        is DatabaseBoardGroupValue.Checkbox -> Row(verticalAlignment = Alignment.CenterVertically) {
            EmberrCheckbox(checked = value.isChecked, onCheckedChange = null)
            Spacer(modifier = Modifier.width(GroupLabelIconGap))
            Text(text = value.labelText(columnLabel), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        }
        else -> Text(
            text = value.labelText(columnLabel),
            style = MaterialTheme.typography.bodyLarge,
            color = if (value is DatabaseBoardGroupValue.NoValue) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Returns the group's name as text, naming [columnLabel] for the group of rows with no value. */
@Composable
internal fun DatabaseBoardGroupValue.labelText(columnLabel: String): String = when (this) {
    is DatabaseBoardGroupValue.Option -> name
    is DatabaseBoardGroupValue.Person -> name
    is DatabaseBoardGroupValue.Checkbox -> stringResource(if (isChecked) Res.string.database_checked else Res.string.database_unchecked)
    is DatabaseBoardGroupValue.DatePeriod -> when (grouping) {
        DatabaseDateGrouping.DAY -> formatPropertyDate(start)
        DatabaseDateGrouping.WEEK -> stringResource(Res.string.database_week_of_date, formatPropertyDate(start))
        DatabaseDateGrouping.MONTH -> formatDate(start, DateTextStyle.MONTH_YEAR)
        DatabaseDateGrouping.YEAR -> start.year.toString()
    }
    DatabaseBoardGroupValue.NoValue -> stringResource(Res.string.database_no_column_value, columnLabel)
}
