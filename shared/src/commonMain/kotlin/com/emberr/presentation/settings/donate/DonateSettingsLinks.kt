// The Donate row in the wide Settings sidebar and the Donate card on the Settings list, which both open the Donate page.
package com.emberr.presentation.settings.donate

import androidx.compose.runtime.Composable
import com.emberr.presentation.settings.components.SettingsActionRow
import com.emberr.presentation.settings.components.SettingsGroup
import com.emberr.presentation.settings.home.SettingsSection
import com.emberr.presentation.settings.home.SettingsSidebarRow
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The Donate row under the settings sections in the wide sidebar, which opens the Donate page. */
@Composable
internal fun SettingsSidebarDonateRow(isSelected: Boolean, onClick: () -> Unit) {
    SettingsSidebarRow(
        icon = painterResource(SettingsSection.DONATE.icon),
        title = stringResource(SettingsSection.DONATE.titleResource),
        isSelected = isSelected,
        onClick = onClick
    )
}

/** The Donate card above the help card on the Settings list, which opens the Donate page. */
@Composable
internal fun SettingsDonateCard(onClick: () -> Unit) {
    SettingsGroup(title = null) {
        SettingsActionRow(
            icon = painterResource(SettingsSection.DONATE.icon),
            title = stringResource(SettingsSection.DONATE.titleResource),
            onClick = onClick
        )
    }
}
