// The Data settings: backups, moving data in and out, and clearing it.
package com.emberr.presentation.settings.data

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.account.PasswordField
import com.emberr.presentation.shared.components.dialogs.EmberrAlertDialog
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import com.emberr.presentation.shared.components.visuals.EmberrShadowElevation
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import com.emberr.domain.util.time.formatTimeOfDay
import com.emberr.domain.util.time.weekdayName
import kotlinx.datetime.DayOfWeek
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.common_cancel
import emberr.shared.generated.resources.settings_automatic_backups
import emberr.shared.generated.resources.settings_backup_day
import emberr.shared.generated.resources.settings_backup_frequency_daily
import emberr.shared.generated.resources.settings_backup_frequency_weekly
import emberr.shared.generated.resources.settings_backup_location
import emberr.shared.generated.resources.settings_backup_location_change
import emberr.shared.generated.resources.settings_backup_time
import emberr.shared.generated.resources.settings_clear_all_data
import emberr.shared.generated.resources.settings_clear_all_data_dialog_title
import emberr.shared.generated.resources.settings_erase
import emberr.shared.generated.resources.settings_erase_cloud_dialog_message
import emberr.shared.generated.resources.settings_erase_cloud_password
import emberr.shared.generated.resources.settings_erasing
import emberr.shared.generated.resources.settings_export_backup
import emberr.shared.generated.resources.settings_group_danger_zone
import emberr.shared.generated.resources.settings_import
import org.jetbrains.compose.resources.stringResource
import com.emberr.presentation.settings.components.SettingsActionRow
import com.emberr.presentation.settings.components.SettingsDivider
import com.emberr.presentation.settings.components.SettingsGroup
import com.emberr.presentation.settings.components.SettingsSegmentedOptions
import com.emberr.presentation.settings.components.SettingsToggleRow

private val BackupFrequencyLabels = mapOf(
    "Daily" to Res.string.settings_backup_frequency_daily,
    "Weekly" to Res.string.settings_backup_frequency_weekly
)

/** Shows the backup, import, export and storage rows. */
@Composable
internal fun DataSettingsSection(
    autoBackupEnabled: Boolean,
    backupFrequency: String,
    backupTime: String,
    backupDay: String,
    onExportClick: () -> Unit,
    onImportNotesClick: () -> Unit,
    onAutoBackupChange: (Boolean) -> Unit,
    onBackupFrequencySelected: (String) -> Unit,
    onPickBackupDay: () -> Unit,
    onPickBackupTime: () -> Unit,
    onChooseBackupFolder: () -> Unit
) {
    SettingsGroup(title = null) {
        SettingsActionRow(
            title = stringResource(Res.string.settings_import),
            onClick = onImportNotesClick
        )
        SettingsDivider()
        SettingsActionRow(
            title = stringResource(Res.string.settings_export_backup),
            onClick = onExportClick
        )

        if (!isDesktopPlatform) {
            SettingsDivider()
            SettingsToggleRow(
                title = stringResource(Res.string.settings_automatic_backups),
                isChecked = autoBackupEnabled,
                onCheckedChange = onAutoBackupChange
            )

            AnimatedVisibility(
                visible = autoBackupEnabled,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsSegmentedOptions(
                        options = BackupFrequencyLabels.keys.toList(),
                        selectedOption = backupFrequency,
                        optionLabel = { frequency -> stringResource(BackupFrequencyLabels.getValue(frequency)) },
                        onOptionSelected = onBackupFrequencySelected,
                        modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
                    )

                    if (backupFrequency == "Weekly") {
                        SettingsDivider()
                        SettingsActionRow(
                            title = stringResource(Res.string.settings_backup_day),
                            trailingLabel = backupDayLabel(backupDay),
                            onClick = onPickBackupDay
                        )
                    }

                    SettingsDivider()
                    SettingsActionRow(
                        title = stringResource(Res.string.settings_backup_time),
                        trailingLabel = backupTimeLabel(backupTime, LocalUsesTwentyFourHourClock.current),
                        onClick = onPickBackupTime
                    )

                    SettingsDivider()
                    SettingsActionRow(
                        title = stringResource(Res.string.settings_backup_location),
                        trailingLabel = stringResource(Res.string.settings_backup_location_change),
                        onClick = onChooseBackupFolder
                    )
                }
            }
        }
    }
}

/** Shows the row that clears all data. */
@Composable
internal fun DangerZoneSettingsSection(onClearAllData: () -> Unit) {
    SettingsGroup(title = stringResource(Res.string.settings_group_danger_zone)) {
        SettingsActionRow(
            title = stringResource(Res.string.settings_clear_all_data),
            isDestructive = true,
            onClick = onClearAllData
        )
    }
}

/** Asks for the password before erasing the synced data on the server. */
@Composable
internal fun EraseCloudDataDialog(
    isErasing: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onErase: (password: String) -> Unit
) {
    var password by remember { mutableStateOf("") }

    EmberrAlertDialog(
        onDismissRequest = { if (!isErasing) onDismiss() },
        title = stringResource(Res.string.settings_clear_all_data_dialog_title)
    ) {
        Text(
            text = stringResource(Res.string.settings_erase_cloud_dialog_message),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
        )
        Spacer(Modifier.height(16.dp))
        PasswordField(
            password = password,
            onPasswordChanged = { password = it },
            placeholder = stringResource(Res.string.settings_erase_cloud_password),
            onSubmit = { onErase(password) }
        )
        if (errorMessage != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error
            )
        }
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            EmberrButtonSecondary(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                enabled = !isErasing
            )
            Button(
                onClick = { onErase(password) },
                enabled = !isErasing && password.isNotEmpty(),
                modifier = Modifier.weight(1f).height(46.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = EmberrShadowElevation.None)
            ) {
                Text(
                    text = if (isErasing) stringResource(Res.string.settings_erasing) else stringResource(Res.string.settings_erase),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
        }
    }
}

/** The saved English weekday in the current language. */
internal fun backupDayLabel(savedDay: String): String =
    DayOfWeek.entries.firstOrNull { it.name.equals(savedDay, ignoreCase = true) }?.let(::weekdayName) ?: savedDay

/** The saved backup time in the chosen clock style. */
private fun backupTimeLabel(backupTime: String, usesTwentyFourHourClock: Boolean): String {
    val hour = backupTime.substringBefore(":").toIntOrNull()
    val minute = backupTime.substringAfter(":").toIntOrNull()
    if (hour == null || minute == null) return backupTime
    return formatTimeOfDay(hour, minute, usesTwentyFourHourClock)
}
