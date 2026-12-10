package com.emberr.presentation.settings.privacy

import androidx.compose.runtime.Composable
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.settings_ai_features
import emberr.shared.generated.resources.settings_ai_removing_data
import emberr.shared.generated.resources.settings_group_ai
import org.jetbrains.compose.resources.stringResource
import com.emberr.presentation.settings.components.SettingsGroup
import com.emberr.presentation.settings.components.SettingsToggleRow

@Composable
internal fun AiSettingsSection(
    aiFeaturesDisabled: Boolean,
    isPurgingAiData: Boolean,
    onDisableRequested: () -> Unit,
    onEnableRequested: () -> Unit
) {
    SettingsGroup(title = stringResource(Res.string.settings_group_ai)) {
        SettingsToggleRow(
            title = stringResource(Res.string.settings_ai_features),
            isChecked = !aiFeaturesDisabled,
            subtitle = if (isPurgingAiData) stringResource(Res.string.settings_ai_removing_data) else null,
            onCheckedChange = { isTurningOn ->
                if (!isPurgingAiData) {
                    if (isTurningOn) onEnableRequested() else onDisableRequested()
                }
            }
        )
    }
}
