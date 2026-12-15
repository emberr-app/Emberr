package com.emberr.presentation.settings.general

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.AppPermission
import com.emberr.domain.util.system.restartApplication
import com.emberr.presentation.shared.editor.ActiveEditorRegistry
import kotlinx.coroutines.launch
import com.emberr.domain.util.system.rememberAppPermissionCoordinator
import com.emberr.presentation.shared.components.dialogs.EmberrAlertDialog
import com.emberr.presentation.shared.components.buttons.EmberrButtonPrimary
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.common_off
import emberr.shared.generated.resources.common_on
import emberr.shared.generated.resources.settings_first_day_of_week
import emberr.shared.generated.resources.settings_group_date_time
import emberr.shared.generated.resources.settings_group_reminders
import emberr.shared.generated.resources.settings_language
import emberr.shared.generated.resources.settings_restart_later
import emberr.shared.generated.resources.settings_restart_now
import emberr.shared.generated.resources.settings_restart_to_apply_title
import emberr.shared.generated.resources.settings_search_languages
import emberr.shared.generated.resources.settings_time_format
import emberr.shared.generated.resources.settings_unrestricted_background
import emberr.shared.generated.resources.settings_unrestricted_background_footnote
import org.jetbrains.compose.resources.stringResource
import com.emberr.presentation.settings.components.SettingsActionRow
import com.emberr.presentation.settings.components.SettingsChoice
import com.emberr.presentation.settings.components.SettingsChoiceRow
import com.emberr.presentation.settings.components.SettingsDivider
import com.emberr.presentation.settings.components.SettingsGroup

private val LanguageMenuMaxHeight = 520.dp

@Composable
internal fun GeneralSettingsSection(
    languageLabel: String,
    languageChoices: List<SettingsChoice>,
    timeFormatLabel: String,
    timeFormatChoices: List<SettingsChoice>,
    firstDayOfWeekLabel: String,
    firstDayOfWeekChoices: List<SettingsChoice>
) {
    SettingsGroup(title = null) {
        SettingsChoiceRow(
            title = stringResource(Res.string.settings_language),
            value = languageLabel,
            choices = languageChoices,
            searchPlaceholder = stringResource(Res.string.settings_search_languages),
            desktopMenuMaxHeight = LanguageMenuMaxHeight
        )
    }
    SettingsGroup(title = stringResource(Res.string.settings_group_date_time)) {
        SettingsChoiceRow(
            title = stringResource(Res.string.settings_time_format),
            value = timeFormatLabel,
            choices = timeFormatChoices
        )
        SettingsDivider()
        SettingsChoiceRow(
            title = stringResource(Res.string.settings_first_day_of_week),
            value = firstDayOfWeekLabel,
            choices = firstDayOfWeekChoices
        )
    }
}

@Composable
internal fun RemindersSettingsSection() {
    SettingsGroup(
        title = stringResource(Res.string.settings_group_reminders),
        footnote = stringResource(Res.string.settings_unrestricted_background_footnote)
    ) {
        val permissionCoordinator = rememberAppPermissionCoordinator()
        val isUnrestricted = permissionCoordinator.isGranted(AppPermission.UnrestrictedBackground)

        SettingsActionRow(
            title = stringResource(Res.string.settings_unrestricted_background),
            trailingLabel = if (isUnrestricted) stringResource(Res.string.common_on) else stringResource(Res.string.common_off),
            onClick = { permissionCoordinator.request(AppPermission.UnrestrictedBackground) }
        )
    }
}

@Composable
internal fun RestartToApplyDialog(message: String, onDismiss: () -> Unit) {
    val coroutineScope = rememberCoroutineScope()

    EmberrAlertDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.settings_restart_to_apply_title)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
        )
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            EmberrButtonSecondary(
                text = stringResource(Res.string.settings_restart_later),
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )
            EmberrButtonPrimary(
                text = stringResource(Res.string.settings_restart_now),
                onClick = {
                    coroutineScope.launch {
                        ActiveEditorRegistry.flushAllPending()
                        restartApplication()
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}
