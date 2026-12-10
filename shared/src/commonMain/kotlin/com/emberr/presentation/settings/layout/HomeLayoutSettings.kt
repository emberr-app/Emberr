package com.emberr.presentation.settings.layout

import androidx.compose.runtime.Composable
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.home.overview.OverviewSection
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.settings_daily_notes
import emberr.shared.generated.resources.settings_daily_notes_off_footnote
import emberr.shared.generated.resources.settings_daily_quote
import emberr.shared.generated.resources.settings_group_overview
import emberr.shared.generated.resources.settings_mic_button
import emberr.shared.generated.resources.settings_open_home_first
import emberr.shared.generated.resources.settings_overview_sidebar_footnote
import org.jetbrains.compose.resources.stringResource
import com.emberr.presentation.home.overview.label
import com.emberr.presentation.settings.components.SettingsDivider
import com.emberr.presentation.settings.components.SettingsGroup
import com.emberr.presentation.settings.components.SettingsToggleRow

@Composable
internal fun HomeLayoutSettingsSection(
    dailyNotesEnabled: Boolean,
    dailyQuoteVisible: Boolean,
    startOnHome: Boolean,
    micButtonVisible: Boolean,
    hiddenOverviewSections: Set<String>,
    onDailyNotesEnabledChange: (Boolean) -> Unit,
    onDailyQuoteVisibleChange: (Boolean) -> Unit,
    onStartOnHomeChange: (Boolean) -> Unit,
    onMicButtonVisibleChange: (Boolean) -> Unit,
    onOverviewSectionVisibleChange: (OverviewSection, Boolean) -> Unit
) {
    SettingsGroup(
        title = null,
        footnote = if (dailyNotesEnabled) null else stringResource(Res.string.settings_daily_notes_off_footnote)
    ) {
        SettingsToggleRow(
            title = stringResource(Res.string.settings_daily_notes),
            isChecked = dailyNotesEnabled,
            onCheckedChange = onDailyNotesEnabledChange
        )
        if (dailyNotesEnabled) {
            SettingsDivider()
            SettingsToggleRow(
                title = stringResource(Res.string.settings_daily_quote),
                isChecked = dailyQuoteVisible,
                onCheckedChange = onDailyQuoteVisibleChange
            )
        }
        if (!isDesktopPlatform && dailyNotesEnabled) {
            SettingsDivider()
            SettingsToggleRow(
                title = stringResource(Res.string.settings_open_home_first),
                isChecked = startOnHome,
                onCheckedChange = onStartOnHomeChange
            )
        }
        if (!isDesktopPlatform) {
            SettingsDivider()
            SettingsToggleRow(
                title = stringResource(Res.string.settings_mic_button),
                isChecked = micButtonVisible,
                onCheckedChange = onMicButtonVisibleChange
            )
        }
    }
    SettingsGroup(
        title = stringResource(Res.string.settings_group_overview),
        footnote = if (isDesktopPlatform) stringResource(Res.string.settings_overview_sidebar_footnote) else null
    ) {
        OverviewSection.entries.forEachIndexed { index, overviewSection ->
            if (index > 0) SettingsDivider()
            SettingsToggleRow(
                title = overviewSection.label(),
                isChecked = overviewSection.storageKey !in hiddenOverviewSections,
                onCheckedChange = { isVisible -> onOverviewSectionVisibleChange(overviewSection, isVisible) }
            )
        }
    }
}
