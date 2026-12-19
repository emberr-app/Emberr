// Parts the Calendar and Timeline views share: the header with arrows and Today, its date buttons, and the row chip their bars use.
package com.emberr.presentation.shared.editor.blockViews.database

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.constrainWidth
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
private const val MENU_OPEN_HIGHLIGHT_ALPHA = 0.08f
private val DateViewButtonShape = RoundedCornerShape(8.dp)
private val DateViewArrowButtonSize = if (isDesktopPlatform) 32.dp else 40.dp
private val DateViewArrowIconSize = 18.dp
private val DateViewRowChipCornerRadius = 6.dp
internal val DateViewRowChipShape = RoundedCornerShape(DateViewRowChipCornerRadius)
private val DateViewButtonIconSize = 16.dp
private val DateViewHeaderButtonGap = 6.dp
private val DateViewRowChipHorizontalPadding = 6.dp
private val DateViewRowChipIconGap = 4.dp
private val DateViewMessagePadding = 12.dp
private val DateViewTitleToArrowsGap = 4.dp
private val DateViewButtonIconGap = 10.dp
private val DateViewButtonTrailingIconDrop = 2.dp
private val DateViewButtonTrailingIconEndPadding = 6.dp
private val DateViewTextButtonHorizontalPadding = 12.dp
private val DateViewTextButtonVerticalPadding = 6.dp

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

/** Shows which date property places rows on a button, and opens a menu to pick another one or add one. */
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
    Box {
        DatabaseDateViewMenuButton(
            text = stringResource(Res.string.database_calendar_by_date_property, block.displayLabelOf(dateColumn)),
            enabled = enabled,
            onClick = { runAfterKeyboardCloses { showsMenu = true } },
            isMenuOpen = showsMenu,
            leadingIcon = Res.drawable.calendar_day
        )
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

/** Shows a one-line button that opens a menu, highlighted only on hover, press or while [isMenuOpen], with an optional grey icon before and after its text. */
@Composable
internal fun DatabaseDateViewMenuButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    isMenuOpen: Boolean,
    modifier: Modifier = Modifier,
    leadingIcon: DrawableResource? = null,
    trailingIcon: DrawableResource? = null
) {
    val style = if (isDesktopPlatform) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.labelSmall
    val endPadding = if (trailingIcon != null) DateViewButtonTrailingIconEndPadding else DateViewTextButtonHorizontalPadding
    val backgroundColor = if (isMenuOpen) MaterialTheme.colorScheme.onSurface.copy(alpha = MENU_OPEN_HIGHLIGHT_ALPHA) else Color.Transparent
    Row(
        modifier = modifier
            .clip(DateViewButtonShape)
            .background(backgroundColor)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(
                start = DateViewTextButtonHorizontalPadding,
                end = endPadding,
                top = DateViewTextButtonVerticalPadding,
                bottom = DateViewTextButtonVerticalPadding
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            DateViewButtonIcon(leadingIcon)
            Spacer(modifier = Modifier.width(DateViewButtonIconGap))
        }
        Text(
            text = text,
            style = style,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            autoSize = shrinkToFitOneLine(style)
        )
        if (trailingIcon != null) {
            Spacer(modifier = Modifier.width(DateViewButtonIconGap))
            DateViewButtonIcon(icon = trailingIcon, modifier = Modifier.offset(y = DateViewButtonTrailingIconDrop))
        }
    }
}

/** Shows a small grey icon inside a date view menu button. */
@Composable
private fun DateViewButtonIcon(icon: DrawableResource, modifier: Modifier = Modifier) {
    Icon(
        painter = painterResource(icon),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.outline,
        modifier = modifier.size(DateViewButtonIconSize)
    )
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

/** Shows a row as a small rounded chip with its title, its icon when [showsIcon] is on, and the title moved [contentShiftPixels] right inside the chip. */
@Composable
internal fun DatabaseRowChip(
    row: DatabaseRow,
    showsIcon: Boolean,
    shape: Shape,
    modifier: Modifier = Modifier,
    contentShiftPixels: Density.() -> Int = { 0 }
) {
    val chosenIcon = row.icon
    Row(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surface, shape)
            .padding(horizontal = DateViewRowChipHorizontalPadding)
            .contentShiftedRight(contentShiftPixels),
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

/** Moves the content [shiftPixels] right and narrows it as much, so a long title ends in "…" at the right edge instead of running past it. */
private fun Modifier.contentShiftedRight(shiftPixels: Density.() -> Int): Modifier = layout { measurable, constraints ->
    val shift = if (constraints.hasBoundedWidth) shiftPixels().coerceIn(0, constraints.maxWidth) else 0
    val narrowedConstraints = constraints.copy(
        minWidth = (constraints.minWidth - shift).coerceAtLeast(0),
        maxWidth = constraints.maxWidth - shift
    )
    val placeable = measurable.measure(narrowedConstraints)
    layout(constraints.constrainWidth(placeable.width + shift), placeable.height) {
        placeable.place(shift, 0)
    }
}
