// The tiles of the event and to-do sheet that show when an item starts and ends.
package com.emberr.presentation.calendar.itemeditor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.util.time.formatTimeOfDay
import com.emberr.presentation.shared.components.reminders.DesktopDatePickerMenuWidth
import com.emberr.presentation.shared.components.reminders.DesktopTimePickerMenuWidth
import com.emberr.presentation.shared.components.reminders.MinimalTimePickerDialog
import com.emberr.presentation.shared.components.text.shrinkToFitOneLine
import com.emberr.presentation.shared.components.visuals.highContrastBorder
import com.emberr.presentation.shared.editor.DefaultBlockShape
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar_ends
import emberr.shared.generated.resources.calendar_first_day
import emberr.shared.generated.resources.calendar_last_day
import emberr.shared.generated.resources.calendar_starts
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

/** The gap between the two tiles, and between the tiles and the rows under them. */
internal val TimeSectionGap = 8.dp
private val TileSidePadding = 14.dp
private val TileVerticalPadding = 12.dp
private const val TILE_TITLE_ALPHA = 0.7f

/** The editable start and end tiles; an all-day item shows its first and last day in them. */
@Composable
internal fun ItemTimeEditor(
    state: ItemEditorState,
    canEditDate: Boolean,
    onDateChange: (LocalDate) -> Unit,
    onTimeChange: (hour: Int, minute: Int) -> Unit,
    onDurationChange: (minutes: Int) -> Unit,
    onAllDayChange: (AllDaySpan?) -> Unit
) {
    val allDay = state.allDay
    if (allDay == null) {
        TimePickerTiles(state = state, onTimeChange = onTimeChange, onDurationChange = onDurationChange)
    } else {
        DayPickerTiles(
            state = state,
            canEditFirstDay = canEditDate,
            onFirstDayChange = onDateChange,
            onLastDayChange = { lastDay -> onAllDayChange(allDay.copy(lengthInDays = state.lengthInDaysUntil(lastDay))) }
        )
    }
}

/** The read-only start and end tiles; an item that lasts one whole day has none, because its date row says it all. */
@Composable
internal fun ItemTimeView(state: ItemEditorState) {
    val allDay = state.allDay
    when {
        allDay == null -> StartEndTiles(
            start = { modifier -> ViewTile(modifier) { color -> StartTimeText(state, color) } },
            end = { modifier -> ViewTile(modifier) { color -> EndTimeText(state, color) } }
        )
        allDay.lengthInDays > 1 -> StartEndTiles(
            start = { modifier -> ViewTile(modifier) { color -> FirstDayText(state, color) } },
            end = { modifier -> ViewTile(modifier) { color -> LastDayText(state, color) } }
        )
    }
}

/** The tiles that change when a timed item starts and ends. */
@Composable
private fun TimePickerTiles(
    state: ItemEditorState,
    onTimeChange: (hour: Int, minute: Int) -> Unit,
    onDurationChange: (minutes: Int) -> Unit
) {
    StartEndTiles(
        start = { modifier ->
            PickerTile(
                modifier = modifier,
                desktopMenuWidth = DesktopTimePickerMenuWidth,
                picker = { closePicker ->
                    MinimalTimePickerDialog(initialTimestamp = state.toEpochMillis(), onDismiss = closePicker, onConfirm = onTimeChange)
                }
            ) { contentColor -> StartTimeText(state, contentColor) }
        },
        end = { modifier ->
            PickerTile(
                modifier = modifier,
                desktopMenuWidth = DesktopTimePickerMenuWidth,
                picker = { closePicker ->
                    MinimalTimePickerDialog(
                        initialTimestamp = state.toEndEpochMillis(),
                        onDismiss = closePicker,
                        onConfirm = { hour, minute -> onDurationChange(state.durationUntil(hour, minute)) }
                    )
                }
            ) { contentColor -> EndTimeText(state, contentColor) }
        }
    )
}

/** The tiles that change the first and last day of an all-day item. */
@Composable
private fun DayPickerTiles(
    state: ItemEditorState,
    canEditFirstDay: Boolean,
    onFirstDayChange: (LocalDate) -> Unit,
    onLastDayChange: (LocalDate) -> Unit
) {
    StartEndTiles(
        start = { modifier ->
            PickerTile(
                modifier = modifier,
                desktopMenuWidth = DesktopDatePickerMenuWidth,
                isEnabled = canEditFirstDay,
                picker = { closePicker -> DayPicker(day = state.date, state = state, onDayChosen = onFirstDayChange, onDismiss = closePicker) }
            ) { contentColor -> FirstDayText(state, contentColor) }
        },
        end = { modifier ->
            PickerTile(
                modifier = modifier,
                desktopMenuWidth = DesktopDatePickerMenuWidth,
                picker = { closePicker -> DayPicker(day = state.allDayLastDate(), state = state, onDayChosen = onLastDayChange, onDismiss = closePicker) }
            ) { contentColor -> LastDayText(state, contentColor) }
        }
    )
}

/** Places the start and end tiles side by side in equal widths. */
@Composable
private fun StartEndTiles(start: @Composable (Modifier) -> Unit, end: @Composable (Modifier) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(TimeSectionGap)) {
        start(Modifier.weight(1f))
        end(Modifier.weight(1f))
    }
}

/** What the start tile says: the start time, with its date only when the item runs past midnight. */
@Composable
private fun StartTimeText(state: ItemEditorState, contentColor: Color) {
    TileText(
        title = stringResource(Res.string.calendar_starts),
        value = formatTimeOfDay(state.hour, state.minute, LocalUsesTwentyFourHourClock.current),
        valueStyle = MaterialTheme.typography.titleLarge,
        footnote = if (state.endDate() == state.date) null else shortDateText(state.date),
        contentColor = contentColor
    )
}

/** What the end tile says: the end time, with its date only when the item runs past midnight. */
@Composable
private fun EndTimeText(state: ItemEditorState, contentColor: Color) {
    val endDate = state.endDate()
    TileText(
        title = stringResource(Res.string.calendar_ends),
        value = formatTimeOfDay(state.endHour(), state.endMinute(), LocalUsesTwentyFourHourClock.current),
        valueStyle = MaterialTheme.typography.titleLarge,
        footnote = if (endDate == state.date) null else shortDateText(endDate),
        contentColor = contentColor
    )
}

/** What the start tile says for an all-day item. */
@Composable
private fun FirstDayText(state: ItemEditorState, contentColor: Color) {
    TileText(
        title = stringResource(Res.string.calendar_first_day),
        value = shortDateText(state.date),
        valueStyle = MaterialTheme.typography.bodyLarge,
        contentColor = contentColor
    )
}

/** What the end tile says for an all-day item. */
@Composable
private fun LastDayText(state: ItemEditorState, contentColor: Color) {
    TileText(
        title = stringResource(Res.string.calendar_last_day),
        value = shortDateText(state.allDayLastDate()),
        valueStyle = MaterialTheme.typography.bodyLarge,
        contentColor = contentColor
    )
}

/** The text inside a tile: a small title, the value and an optional small line under it. */
@Composable
private fun TileText(title: String, value: String, valueStyle: TextStyle, contentColor: Color, footnote: String? = null) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = TileSidePadding, vertical = TileVerticalPadding)) {
        TileSmallText(text = title, contentColor = contentColor)
        Text(
            text = value,
            style = valueStyle,
            fontWeight = FontWeight.Normal,
            color = contentColor,
            maxLines = 1,
            autoSize = shrinkToFitOneLine(valueStyle)
        )
        if (footnote != null) TileSmallText(text = footnote, contentColor = contentColor)
    }
}

/** One small, slightly faded line inside a tile. */
@Composable
private fun TileSmallText(text: String, contentColor: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = contentColor.copy(alpha = TILE_TITLE_ALPHA),
        maxLines = 1,
        autoSize = shrinkToFitOneLine(MaterialTheme.typography.labelSmall)
    )
}

/** A filled tile that only shows its content. */
@Composable
private fun ViewTile(modifier: Modifier, content: @Composable (contentColor: Color) -> Unit) {
    Box(
        modifier = modifier
            .clip(DefaultBlockShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .highContrastBorder(DefaultBlockShape)
    ) {
        content(MaterialTheme.colorScheme.onSurface)
    }
}

/** A filled tile that opens a picker and takes the main color while that picker is open. */
@Composable
private fun PickerTile(
    desktopMenuWidth: Dp,
    picker: @Composable (closePicker: () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    isEnabled: Boolean = true,
    content: @Composable (contentColor: Color) -> Unit
) {
    PickerOpener(desktopMenuWidth = desktopMenuWidth, picker = picker, modifier = modifier) { isPickerOpen, openPicker ->
        val containerColor = if (isPickerOpen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
        val contentColor = if (isPickerOpen) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (isEnabled) 1f else DISABLED_ROW_ALPHA)
                .clip(DefaultBlockShape)
                .background(containerColor)
                .highContrastBorder(DefaultBlockShape)
                .clickable(enabled = isEnabled, role = Role.Button, onClick = openPicker)
        ) {
            content(contentColor)
        }
    }
}
