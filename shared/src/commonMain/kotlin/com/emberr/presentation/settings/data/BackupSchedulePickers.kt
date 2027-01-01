// The pickers for the time and the day of automatic backups.
package com.emberr.presentation.settings.data

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheet
import com.emberr.presentation.shared.components.buttons.EmberrButtonPrimary
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.common_cancel
import emberr.shared.generated.resources.common_save
import emberr.shared.generated.resources.settings_select_backup_day
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuFieldPadding
import com.emberr.presentation.shared.components.reminders.MinimalTimePickerDialog
import com.emberr.presentation.shared.components.reminders.WheelPicker
import java.util.Calendar
import org.jetbrains.compose.resources.stringResource

private const val DEFAULT_BACKUP_HOUR = 2
private val PhoneDayWheelPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp)
private val DesktopDayPickerWidth = 280.dp

/** Picks the time that backups run. */
@Composable
internal fun BackupTimePicker(backupTime: String, onTimePicked: (String) -> Unit, onDismiss: () -> Unit) {
    val timeParts = backupTime.split(":")
    val hour = timeParts.getOrNull(0)?.toIntOrNull() ?: DEFAULT_BACKUP_HOUR
    val minute = timeParts.getOrNull(1)?.toIntOrNull() ?: 0
    val savedTime = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
    }

    MinimalTimePickerDialog(
        expanded = true,
        initialTimestamp = savedTime.timeInMillis,
        onDismiss = onDismiss,
        onConfirm = { pickedHour, pickedMinute ->
            val hourText = pickedHour.toString().padStart(2, '0')
            val minuteText = pickedMinute.toString().padStart(2, '0')
            onTimePicked("$hourText:$minuteText")
        }
    )
}

/** Picks the weekday that weekly backups run: a menu that saves at once on desktop, a sheet with Save on phones. */
@Composable
internal fun BackupDayPicker(backupDay: String, onDayPicked: (String) -> Unit, onDismiss: () -> Unit) {
    val days = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
    var selectedIndex by remember { mutableIntStateOf(days.indexOf(backupDay).coerceAtLeast(0)) }

    val wheelContent = @Composable {
        Column(
            modifier = Modifier.padding(if (isDesktopPlatform) PaddingValues(0.dp) else PhoneDayWheelPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            WheelPicker(
                items = days.map(::backupDayLabel),
                selectedIndex = selectedIndex,
                onItemSelected = { dayIndex ->
                    val isNewDay = dayIndex != selectedIndex
                    selectedIndex = dayIndex
                    if (isDesktopPlatform && isNewDay) onDayPicked(days[dayIndex])
                },
                itemHeight = if (isDesktopPlatform) 40.dp else 44.dp
            )
        }
    }

    if (isDesktopPlatform) {
        EmberrDesktopMenu(
            expanded = true,
            onDismissRequest = onDismiss
        ) {
            Column(modifier = Modifier.width(DesktopDayPickerWidth).wrapContentHeight().padding(EmberrDesktopMenuFieldPadding)) {
                wheelContent()
            }
        }
    } else {
        EmberrBottomSheet(
            expanded = true,
            onDismiss = onDismiss,
            title = stringResource(Res.string.settings_select_backup_day)
        ) {
            wheelContent()
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                EmberrButtonSecondary(
                    text = stringResource(Res.string.common_cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                EmberrButtonPrimary(
                    text = stringResource(Res.string.common_save),
                    onClick = {
                        onDayPicked(days[selectedIndex])
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
