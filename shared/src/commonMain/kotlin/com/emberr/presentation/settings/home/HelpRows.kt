package com.emberr.presentation.settings.home

import androidx.compose.runtime.Composable
import com.emberr.domain.util.system.appVersionName
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.common_version_label
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import com.emberr.presentation.settings.components.SettingsActionRow
import com.emberr.presentation.settings.components.SettingsDivider
import com.emberr.presentation.settings.components.SettingsGroup

@Composable
internal fun HelpSettingsSection(onRowClick: (SettingsHomeRow) -> Unit) {
    SettingsGroup(title = null) {
        SettingsHomeRow.entries.forEachIndexed { index, row ->
            if (index > 0) SettingsDivider()
            SettingsActionRow(
                icon = painterResource(row.icon),
                title = stringResource(row.titleResource),
                trailingLabel = if (row == SettingsHomeRow.ABOUT_EMBERR) {
                    appVersionName?.let { stringResource(Res.string.common_version_label, it) }
                } else {
                    null
                },
                onClick = { onRowClick(row) }
            )
        }
    }
}

@Composable
internal fun HelpSidebarRows(isAboutSelected: Boolean, onRowClick: (SettingsHomeRow) -> Unit) {
    SettingsHomeRow.entries.forEach { row ->
        SettingsSidebarLinkRow(
            title = stringResource(row.titleResource),
            isSelected = row == SettingsHomeRow.ABOUT_EMBERR && isAboutSelected,
            onClick = { onRowClick(row) }
        )
    }
}
