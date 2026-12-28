// The calendar settings rows that choose the reminders new events and to-dos start with.
package com.emberr.presentation.calendar.reminders

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.NewItemDefaults
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.settings.components.SettingsActionRow
import com.emberr.presentation.settings.components.SettingsDivider
import com.emberr.presentation.settings.components.SettingsRowIcon
import com.emberr.presentation.settings.components.SettingsRowLayout
import com.emberr.presentation.settings.components.SettingsRowTitle
import com.emberr.presentation.shared.components.controls.EmberrChoiceValueMenu
import com.emberr.presentation.shared.components.menus.EmberrMobileMenu
import com.emberr.presentation.shared.components.menus.mobileMenuArea
import com.emberr.presentation.shared.components.menus.rememberMobileMenuAnchor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.bell
import emberr.shared.generated.resources.calendar
import emberr.shared.generated.resources.calendar_all_day
import emberr.shared.generated.resources.calendar_default_reminders_time
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val RowIconGap = 16.dp
private val RowValueGap = 12.dp

/** One row for items with a time and one for all-day items, each opening a menu where several reminders can be ticked. */
@Composable
internal fun DefaultReminderRows(
    newItemDefaults: NewItemDefaults,
    onTimedRemindersChange: (minutesBefore: List<Int>) -> Unit,
    onAllDayRemindersChange: (minutesBefore: List<Int>) -> Unit
) {
    DefaultReminderRow(
        icon = Res.drawable.bell,
        title = stringResource(Res.string.calendar_default_reminders_time),
        pickedMinutesBefore = newItemDefaults.timedReminderMinutesBefore,
        allDay = null,
        onRemindersChange = onTimedRemindersChange
    )
    SettingsDivider()
    DefaultReminderRow(
        icon = Res.drawable.calendar,
        title = stringResource(Res.string.calendar_all_day),
        pickedMinutesBefore = newItemDefaults.allDayReminderMinutesBefore,
        allDay = AllDaySpan(),
        onRemindersChange = onAllDayRemindersChange
    )
}

/** A settings row with the chosen reminders at its end; a custom reminder stays listed after it is unticked. */
@Composable
private fun DefaultReminderRow(
    icon: DrawableResource,
    title: String,
    pickedMinutesBefore: List<Int>,
    allDay: AllDaySpan?,
    onRemindersChange: (minutesBefore: List<Int>) -> Unit
) {
    var addedMinutesBefore by remember { mutableStateOf(emptySet<Int>()) }
    val value = remindersLabel(pickedMinutesBefore, allDay)
    val menuContent: @Composable () -> Unit = {
        ReminderMenuContent(
            pickedMinutesBefore = pickedMinutesBefore,
            allDay = allDay,
            addedMinutesBefore = addedMinutesBefore,
            onRemindersChange = onRemindersChange,
            onAddCustom = { minutesBefore ->
                addedMinutesBefore = addedMinutesBefore + minutesBefore
                onRemindersChange(pickedMinutesBefore + minutesBefore)
            }
        )
    }

    if (isDesktopPlatform) {
        DesktopDefaultReminderRow(icon = icon, title = title, value = value, menuContent = menuContent)
    } else {
        MobileDefaultReminderRow(icon = icon, title = title, value = value, menuContent = menuContent)
    }
}

/** The desktop row, whose value is a button that opens the menu under it. */
@Composable
private fun DesktopDefaultReminderRow(icon: DrawableResource, title: String, value: String, menuContent: @Composable () -> Unit) {
    var isMenuOpen by remember { mutableStateOf(false) }

    SettingsRowLayout(modifier = Modifier) {
        SettingsRowIcon(icon = painterResource(icon))
        Spacer(modifier = Modifier.width(RowIconGap))
        SettingsRowTitle(title = title, subtitle = null, modifier = Modifier.weight(1f))
        Spacer(modifier = Modifier.width(RowValueGap))
        EmberrChoiceValueMenu(
            value = value,
            isMenuOpen = isMenuOpen,
            onMenuOpenChange = { isOpen -> isMenuOpen = isOpen }
        ) {
            menuContent()
        }
    }
}

/** The phone row, which opens the menu when tapped anywhere. */
@Composable
private fun MobileDefaultReminderRow(icon: DrawableResource, title: String, value: String, menuContent: @Composable () -> Unit) {
    var isMenuOpen by remember { mutableStateOf(false) }
    val menuAnchor = rememberMobileMenuAnchor()

    Box(
        modifier = Modifier
            .mobileMenuArea(menuAnchor)
            .onSizeChanged { size -> menuAnchor.triggerBounds = Rect(Offset.Zero, size.toSize()) }
    ) {
        SettingsActionRow(
            icon = painterResource(icon),
            title = title,
            trailingLabel = value,
            onClick = { isMenuOpen = true }
        )
        EmberrMobileMenu(anchor = menuAnchor, expanded = isMenuOpen, onDismissRequest = { isMenuOpen = false }) {
            menuContent()
        }
    }
}
