// The date row and the all-day row of the event and to-do sheet, and how their dates are written.
package com.emberr.presentation.calendar.itemeditor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import com.emberr.domain.util.time.DateTextStyle
import com.emberr.domain.util.time.formatDate
import com.emberr.presentation.shared.components.controls.EmberrSwitch
import com.emberr.presentation.shared.components.reminders.DesktopDatePickerMenuWidth
import com.emberr.presentation.shared.components.text.shrinkToFitOneLine
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar
import emberr.shared.generated.resources.calendar_all_day
import emberr.shared.generated.resources.clock_circle
import kotlin.time.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.stringResource

/** The read-only date row, with the item's length or "All day" at its end. */
@Composable
internal fun DateViewRow(state: ItemEditorState) {
    val detail = if (state.allDay == null) formatDuration(state.durationMinutes) else stringResource(Res.string.calendar_all_day)
    DateRow(date = state.date) { DateRowDetail(detail) }
}

/** A calendar icon, the full date, and something at the end of the line. */
@Composable
private fun DateRow(date: LocalDate, modifier: Modifier = Modifier, trailing: @Composable () -> Unit) {
    ItemIconRow(leading = { ItemRowIcon(Res.drawable.calendar) }, modifier = modifier) {
        Text(
            text = longDateText(date),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            autoSize = shrinkToFitOneLine(MaterialTheme.typography.bodyLarge),
            modifier = Modifier.weight(1f)
        )
        trailing()
    }
}

/** The softer text at the end of the read-only date line. */
@Composable
private fun DateRowDetail(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1
    )
}

/** The row that shows the item's date and opens the date picker. */
@Composable
internal fun DateChoiceRow(state: ItemEditorState, isEnabled: Boolean, onDateChange: (LocalDate) -> Unit) {
    PickerOpener(
        desktopMenuWidth = DesktopDatePickerMenuWidth,
        picker = { closePicker -> DayPicker(day = state.date, state = state, onDayChosen = onDateChange, onDismiss = closePicker) }
    ) { _, openPicker ->
        DateRow(
            date = state.date,
            modifier = Modifier
                .alpha(if (isEnabled) 1f else DISABLED_ROW_ALPHA)
                .clickable(enabled = isEnabled, role = Role.Button, onClick = openPicker)
        ) {
            ItemRowChevron()
        }
    }
}

/** The row that turns all day on or off with a tap anywhere on it. */
@Composable
internal fun AllDaySwitchRow(isAllDay: Boolean, onToggle: (Boolean) -> Unit) {
    AllDayRow(modifier = Modifier.toggleable(value = isAllDay, role = Role.Switch, onValueChange = onToggle)) {
        EmberrSwitch(isOn = isAllDay)
    }
}

/** A clock icon, the words "All day", and optionally a control level with them at the end. */
@Composable
internal fun AllDayRow(modifier: Modifier = Modifier, control: @Composable () -> Unit = {}) {
    Box(modifier = modifier, contentAlignment = Alignment.CenterEnd) {
        ItemIconRow(leading = { ItemRowIcon(Res.drawable.clock_circle) }) {
            Text(
                text = stringResource(Res.string.calendar_all_day),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
        }
        control()
    }
}

/** Formats a date with its full weekday, adding the year only when it is not this year. */
private fun longDateText(date: LocalDate): String {
    val style = if (isThisYear(date)) DateTextStyle.FULL_WEEKDAY_SHORT_MONTH_DAY else DateTextStyle.FULL_WEEKDAY_SHORT_MONTH_DAY_YEAR
    return formatDate(date, style)
}

/** Formats a date with its short weekday, adding the year only when it is not this year. */
internal fun shortDateText(date: LocalDate): String {
    val style = if (isThisYear(date)) DateTextStyle.SHORT_WEEKDAY_SHORT_MONTH_DAY else DateTextStyle.SHORT_WEEKDAY_SHORT_MONTH_DAY_YEAR
    return formatDate(date, style)
}

/** Whether the date falls in the current year. */
private fun isThisYear(date: LocalDate): Boolean = date.year == Clock.System.todayIn(TimeZone.currentSystemDefault()).year
