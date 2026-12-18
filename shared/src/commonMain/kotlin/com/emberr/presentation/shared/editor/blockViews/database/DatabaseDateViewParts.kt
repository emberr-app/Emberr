// Parts the Calendar and Timeline views share: the header with arrows and Today, its date buttons, and the row chip their bars use.
package com.emberr.presentation.shared.editor.blockViews.database

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.emberr.domain.database.CalendarBar
import com.emberr.domain.database.DatabaseRow
import com.emberr.domain.database.calendarDateValueTypes
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DatabaseView
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.text.shownNoteTitle
import com.emberr.presentation.shared.components.text.shrinkToFitOneLine
import com.emberr.presentation.shared.components.visuals.highContrastBorder
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar_day
import emberr.shared.generated.resources.chevron_left
import emberr.shared.generated.resources.chevron_right
import emberr.shared.generated.resources.database_calendar_by_date_property
import emberr.shared.generated.resources.database_calendar_date_property
import emberr.shared.generated.resources.database_calendar_rows_without_date
import emberr.shared.generated.resources.database_calendar_today
import emberr.shared.generated.resources.database_calendar_without_date_title
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

internal const val WEEKEND_DAY_ALPHA = 0.06f
private val DateViewButtonShape = RoundedCornerShape(8.dp)
private val DateViewArrowButtonSize = if (isDesktopPlatform) 32.dp else 40.dp
private val DateViewArrowIconSize = 18.dp
private val DateViewRowChipCornerRadius = 6.dp
internal val DateViewRowChipShape = RoundedCornerShape(DateViewRowChipCornerRadius)
private val DatePropertyButtonIconSize = 16.dp
private val DateViewHeaderButtonGap = 6.dp
private val DateViewRowChipHorizontalPadding = 6.dp
private val DateViewRowChipIconGap = 4.dp
private val DateViewMessagePadding = 12.dp
private val DateViewTitleToArrowsGap = 4.dp
private val DatePropertyButtonIconGap = 6.dp
internal val DateViewTextButtonHorizontalPadding = 12.dp
internal val DateViewTextButtonVerticalPadding = 6.dp

/** Returns whether [day] is a Saturday or Sunday, the days date views tint. */
internal fun isWeekend(day: LocalDate): Boolean = day.dayOfWeek == DayOfWeek.SATURDAY || day.dayOfWeek == DayOfWeek.SUNDAY

/** Shows a grey line of text in place of a date view that has no date column to place rows by. */
@Composable
internal fun DatabaseDateViewMessage(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.outline,
        modifier = modifier.padding(vertical = DateViewMessagePadding)
    )
}

/** Shows the period's name and arrows, the Today button (at the right end on phones), and [endButtons] at the right end. */
@Composable
internal fun DatabaseDateViewHeader(
    title: String,
    previousDescription: String,
    nextDescription: String,
    inSelectionMode: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    modifier: Modifier = Modifier,
    endButtons: @Composable () -> Unit
) {
    val todayButton: @Composable () -> Unit = {
        DatabaseDateViewTextButton(text = stringResource(Res.string.database_calendar_today), enabled = !inSelectionMode, onClick = onToday)
    }

    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(modifier = Modifier.width(DateViewTitleToArrowsGap))
            DatabaseDateViewArrowButton(
                icon = Res.drawable.chevron_left,
                description = previousDescription,
                enabled = !inSelectionMode,
                onClick = onPrevious
            )
            DatabaseDateViewArrowButton(
                icon = Res.drawable.chevron_right,
                description = nextDescription,
                enabled = !inSelectionMode,
                onClick = onNext
            )
            if (isDesktopPlatform) {
                todayButton()
            }
        }
        endButtons()
        if (!isDesktopPlatform) {
            todayButton()
        }
    }
}

/** Shows the desktop header's right-hand buttons: rows without a date, [besideDatePropertyButton] and the date property picker. */
@Composable
internal fun DatabaseDateViewDesktopButtons(
    block: DatabaseBlock,
    view: DatabaseView,
    editor: DatabaseBlockEditor,
    dateColumn: DatabaseColumnTarget,
    rowsWithoutDate: List<DatabaseRow>,
    inSelectionMode: Boolean,
    onOpenRow: (String) -> Unit,
    runAfterKeyboardCloses: (() -> Unit) -> Unit,
    besideDatePropertyButton: (@Composable () -> Unit)? = null
) {
    if (rowsWithoutDate.isNotEmpty()) {
        DatabaseRowsWithoutDateButton(
            rowsWithoutDate = rowsWithoutDate,
            view = view,
            inSelectionMode = inSelectionMode,
            onOpenRow = onOpenRow,
            runAfterKeyboardCloses = runAfterKeyboardCloses
        )
    }
    if (besideDatePropertyButton != null) {
        Spacer(modifier = Modifier.width(DateViewHeaderButtonGap))
        besideDatePropertyButton()
    }
    if (!block.isLocked) {
        Spacer(modifier = Modifier.width(DateViewHeaderButtonGap))
        DatabaseDatePropertyButton(
            block = block,
            view = view,
            editor = editor,
            dateColumn = dateColumn,
            enabled = !inSelectionMode,
            runAfterKeyboardCloses = runAfterKeyboardCloses
        )
    }
}

/** Shows which date property places rows on a filled button, and opens a menu to pick another one or add one. */
@Composable
private fun DatabaseDatePropertyButton(
    block: DatabaseBlock,
    view: DatabaseView,
    editor: DatabaseBlockEditor,
    dateColumn: DatabaseColumnTarget,
    enabled: Boolean,
    runAfterKeyboardCloses: (() -> Unit) -> Unit
) {
    var showsMenu by remember { mutableStateOf(false) }
    val style = MaterialTheme.typography.bodyLarge
    Box {
        Row(
            modifier = Modifier
                .clip(DateViewButtonShape)
                .background(MaterialTheme.colorScheme.surface)
                .highContrastBorder(DateViewButtonShape)
                .clickable(enabled = enabled, onClick = { runAfterKeyboardCloses { showsMenu = true } })
                .padding(horizontal = DateViewTextButtonHorizontalPadding, vertical = DateViewTextButtonVerticalPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(Res.drawable.calendar_day),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(DatePropertyButtonIconSize)
            )
            Spacer(modifier = Modifier.width(DatePropertyButtonIconGap))
            Text(
                text = stringResource(Res.string.database_calendar_by_date_property, block.displayLabelOf(dateColumn)),
                style = style,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                autoSize = shrinkToFitOneLine(style)
            )
        }
        DatabaseMenu(
            expanded = showsMenu,
            title = stringResource(Res.string.database_calendar_date_property),
            onDismiss = { showsMenu = false }
        ) { closeAnd ->
            DatabaseGroupColumnChoices(
                block = block,
                view = view,
                editor = editor,
                chosenColumn = dateColumn,
                allowedValueTypes = calendarDateValueTypes,
                offersNoGrouping = false,
                closeAnd = closeAnd
            )
        }
    }
}

/** Shows how many rows have no date, and opens a menu that lists them so they can be opened. */
@Composable
private fun DatabaseRowsWithoutDateButton(
    rowsWithoutDate: List<DatabaseRow>,
    view: DatabaseView,
    inSelectionMode: Boolean,
    onOpenRow: (String) -> Unit,
    runAfterKeyboardCloses: (() -> Unit) -> Unit
) {
    var showsMenu by remember { mutableStateOf(false) }
    Box {
        DatabaseDateViewTextButton(
            text = pluralStringResource(Res.plurals.database_calendar_rows_without_date, rowsWithoutDate.size, rowsWithoutDate.size),
            enabled = !inSelectionMode,
            onClick = { runAfterKeyboardCloses { showsMenu = true } }
        )
        DatabaseMenu(
            expanded = showsMenu,
            title = stringResource(Res.string.database_calendar_without_date_title),
            onDismiss = { showsMenu = false }
        ) { closeAnd ->
            rowsWithoutDate.forEach { row ->
                key(row.noteId) {
                    DatabaseMenuOption(
                        label = shownNoteTitle(row.title),
                        icon = if (view.showsIcon) {
                            { DatabaseRowIcon(icon = row.icon, emojiStyle = MaterialTheme.typography.bodyLarge) }
                        } else {
                            null
                        },
                        onClick = { closeAnd { onOpenRow(row.noteId) } }
                    )
                }
            }
        }
    }
}

/** Shows a small arrow button that moves the view one period back or forward. */
@Composable
private fun DatabaseDateViewArrowButton(icon: DrawableResource, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(DateViewArrowButtonSize)
            .clip(DateViewButtonShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = description,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(DateViewArrowIconSize)
        )
    }
}

/** Shows a one-line text button in the date view header's quiet grey. */
@Composable
private fun DatabaseDateViewTextButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    val style = if (isDesktopPlatform) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.labelSmall
    Text(
        text = text,
        style = style,
        color = MaterialTheme.colorScheme.outline,
        maxLines = 1,
        autoSize = shrinkToFitOneLine(style),
        modifier = Modifier
            .clip(DateViewButtonShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = DateViewTextButtonHorizontalPadding, vertical = DateViewTextButtonVerticalPadding)
    )
}

/** Returns a bar's rounded shape, square on the sides where it carries on past the shown days. */
internal fun CalendarBar.shape(): Shape {
    val startRadius = if (startsBeforeShownDays) 0.dp else DateViewRowChipCornerRadius
    val endRadius = if (endsAfterShownDays) 0.dp else DateViewRowChipCornerRadius
    return RoundedCornerShape(topStart = startRadius, bottomStart = startRadius, topEnd = endRadius, bottomEnd = endRadius)
}

/** Shows a row as a small rounded chip with its title, and its own icon when [showsIcon] is on and it has one, as date view bars and the dragged row look. */
@Composable
internal fun DatabaseRowChip(row: DatabaseRow, showsIcon: Boolean, shape: Shape, modifier: Modifier = Modifier) {
    val chosenIcon = row.icon
    Row(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surface, shape)
            .padding(horizontal = DateViewRowChipHorizontalPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showsIcon && chosenIcon != null) {
            DatabaseRowIcon(icon = chosenIcon, emojiStyle = MaterialTheme.typography.labelSmall)
            Spacer(modifier = Modifier.width(DateViewRowChipIconGap))
        }
        Text(
            text = shownNoteTitle(row.title),
            style = MaterialTheme.typography.labelSmall,
            color = if (row.title.isBlank()) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
