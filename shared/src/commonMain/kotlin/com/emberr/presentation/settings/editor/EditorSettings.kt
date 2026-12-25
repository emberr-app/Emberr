// The Editor page of the settings.
package com.emberr.presentation.settings.editor

import androidx.compose.runtime.Composable
import com.emberr.domain.util.system.isDesktopPlatform
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.settings_automatic_links
import emberr.shared.generated.resources.settings_automatic_links_footnote
import emberr.shared.generated.resources.settings_keyboard_toolbar
import org.jetbrains.compose.resources.stringResource
import com.emberr.presentation.settings.components.SettingsActionRow
import com.emberr.presentation.settings.components.SettingsGroup
import com.emberr.presentation.settings.components.SettingsToggleRow

/** Shows the editor settings, with the ones that only fit this kind of device below. */
@Composable
internal fun EditorSettingsSection(
    automaticLinksEnabled: Boolean,
    onAutomaticLinksEnabledChange: (Boolean) -> Unit,
    onKeyboardToolbarClick: () -> Unit
) {
    SettingsGroup(
        title = null,
        footnote = stringResource(Res.string.settings_automatic_links_footnote)
    ) {
        SettingsToggleRow(
            title = stringResource(Res.string.settings_automatic_links),
            isChecked = automaticLinksEnabled,
            onCheckedChange = onAutomaticLinksEnabledChange
        )
    }

    DefaultMarkdownAppSettingsGroup()

    if (!isDesktopPlatform) {
        SettingsGroup(title = null) {
            SettingsActionRow(
                title = stringResource(Res.string.settings_keyboard_toolbar),
                onClick = onKeyboardToolbarClick
            )
        }
    }
}
