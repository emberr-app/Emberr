// Opens the date and time pickers of the event and to-do sheet, at the click on desktop and as a sheet on phones.
package com.emberr.presentation.calendar.itemeditor

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.menus.MenuAtTap
import com.emberr.presentation.shared.components.menus.menuTapAnchor
import com.emberr.presentation.shared.components.menus.rememberMenuTapAnchor
import com.emberr.presentation.shared.components.reminders.MinimalDatePickerDialog
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** Remembers whether a picker is open and shows it, at the click on desktop and as a sheet on phones. */
@Composable
internal fun PickerOpener(
    desktopMenuWidth: Dp,
    picker: @Composable (closePicker: () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (isPickerOpen: Boolean, openPicker: () -> Unit) -> Unit
) {
    var isPickerOpen by remember { mutableStateOf(false) }
    val tapAnchor = rememberMenuTapAnchor()

    Box(modifier = modifier.menuTapAnchor(tapAnchor)) {
        content(isPickerOpen) { isPickerOpen = true }
        if (isPickerOpen) {
            if (isDesktopPlatform) {
                MenuAtTap(tapAnchor, menuWidth = desktopMenuWidth) { picker { isPickerOpen = false } }
            } else {
                picker { isPickerOpen = false }
            }
        }
    }
}

/** The date picker, opened on the given day. */
@Composable
internal fun DayPicker(day: LocalDate, state: ItemEditorState, onDayChosen: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    MinimalDatePickerDialog(
        initialTimestamp = day.atTimeInEpochMillis(state.hour, state.minute),
        onDismiss = onDismiss,
        onConfirm = { millis ->
            val chosenMoment = Instant.fromEpochMilliseconds(millis)
            onDayChosen(chosenMoment.toLocalDateTime(TimeZone.currentSystemDefault()).date)
        }
    )
}
