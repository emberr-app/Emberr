// The settings each search can find, and the search results and no-results cards.
package com.emberr.presentation.settings.home

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.plugins.Plugin
import com.emberr.domain.textfile.defaultMarkdownAppOrNull
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.system.isWindowsDesktop
import com.emberr.presentation.BOTTOM_BAR_BOTTOM_PADDING
import com.emberr.presentation.EXPANDED_BOTTOM_BAR_PILL_HEIGHT
import com.emberr.presentation.home.overview.OverviewSection
import com.emberr.presentation.settings.plugins.titleResource
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.cloud_account
import emberr.shared.generated.resources.settings_ai_features
import emberr.shared.generated.resources.settings_app_lock
import emberr.shared.generated.resources.settings_auto_hide_title_bar
import emberr.shared.generated.resources.settings_auto_lock
import emberr.shared.generated.resources.settings_automatic_backups
import emberr.shared.generated.resources.settings_automatic_links
import emberr.shared.generated.resources.settings_clear_all_data
import emberr.shared.generated.resources.settings_credential_storage
import emberr.shared.generated.resources.settings_custom_title_bar
import emberr.shared.generated.resources.settings_daily_notes
import emberr.shared.generated.resources.settings_daily_quote
import emberr.shared.generated.resources.settings_export_backup
import emberr.shared.generated.resources.settings_first_day_of_week
import emberr.shared.generated.resources.settings_font_size
import emberr.shared.generated.resources.settings_font_style
import emberr.shared.generated.resources.settings_group_lan_sync
import emberr.shared.generated.resources.settings_group_overview
import emberr.shared.generated.resources.settings_import
import emberr.shared.generated.resources.settings_interface_scale
import emberr.shared.generated.resources.settings_keyboard_toolbar
import emberr.shared.generated.resources.settings_language
import emberr.shared.generated.resources.settings_mic_button
import emberr.shared.generated.resources.settings_open_home_first
import emberr.shared.generated.resources.settings_open_markdown_files
import emberr.shared.generated.resources.settings_pair_mobile_device
import emberr.shared.generated.resources.settings_pair_with_desktop
import emberr.shared.generated.resources.settings_screen_security
import emberr.shared.generated.resources.settings_search_no_results
import emberr.shared.generated.resources.settings_self_host
import emberr.shared.generated.resources.settings_show_scrollbar
import emberr.shared.generated.resources.settings_panel_border
import emberr.shared.generated.resources.settings_panel_border_width
import emberr.shared.generated.resources.settings_subnote_opening
import emberr.shared.generated.resources.settings_sync_port
import emberr.shared.generated.resources.settings_theme
import emberr.shared.generated.resources.settings_theme_mode
import emberr.shared.generated.resources.settings_time_format
import emberr.shared.generated.resources.settings_top_bar_fade
import emberr.shared.generated.resources.settings_unrestricted_background
import emberr.shared.generated.resources.settings_update_check_now
import emberr.shared.generated.resources.router2
import emberr.shared.generated.resources.server
import emberr.shared.generated.resources.settings_update_check_on_launch
import emberr.shared.generated.resources.user2
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import com.emberr.presentation.settings.components.SettingsActionRow
import com.emberr.presentation.settings.components.SettingsDivider
import com.emberr.presentation.settings.components.SettingsGroup
import com.emberr.presentation.settings.general.showsAppUpdateSettings

/** One setting the search can find, and the page it is on. */
private class SettingsSearchEntry(
    val titleResource: StringResource,
    val section: SettingsSection,
    val icon: DrawableResource = section.icon
)

/** Where a search result leads. */
internal sealed interface SettingsSearchTarget {
    /** A page of the settings. */
    data class Section(val section: SettingsSection) : SettingsSearchTarget
    /** A row on the first settings screen. */
    data class HomeRow(val row: SettingsHomeRow) : SettingsSearchTarget
    /** The account page. */
    data object Account : SettingsSearchTarget
}

/** One row in the list of search results. */
internal class SettingsSearchResult(
    val title: String,
    val icon: DrawableResource,
    val trailingLabel: String?,
    val target: SettingsSearchTarget
)

/** Adds several settings that are on the same page. */
private fun MutableList<SettingsSearchEntry>.addEntries(section: SettingsSection, vararg titles: StringResource) {
    titles.forEach { title -> add(SettingsSearchEntry(title, section)) }
}

private val settingsSearchEntries: List<SettingsSearchEntry> = buildList {
    addEntries(SettingsSection.GENERAL, Res.string.settings_language, Res.string.settings_time_format, Res.string.settings_first_day_of_week)
    addEntries(
        SettingsSection.APPEARANCE,
        Res.string.settings_theme_mode,
        Res.string.settings_theme,
        Res.string.settings_top_bar_fade,
        Res.string.settings_interface_scale,
        Res.string.settings_font_size,
        Res.string.settings_font_style
    )
    addEntries(SettingsSection.EDITOR, Res.string.settings_automatic_links)
    if (defaultMarkdownAppOrNull() != null) addEntries(SettingsSection.EDITOR, Res.string.settings_open_markdown_files)
    addEntries(SettingsSection.HOME_AND_LAYOUT, Res.string.settings_daily_notes, Res.string.settings_daily_quote, Res.string.settings_group_overview)
    OverviewSection.entries.forEach { overviewSection -> addEntries(SettingsSection.HOME_AND_LAYOUT, overviewSection.titleResource) }
    Plugin.shownOnThisDevice().forEach { plugin -> addEntries(SettingsSection.PLUGINS, plugin.titleResource) }
    add(SettingsSearchEntry(Res.string.settings_self_host, SettingsSection.SYNC, Res.drawable.server))
    add(SettingsSearchEntry(Res.string.settings_group_lan_sync, SettingsSection.SYNC, Res.drawable.router2))
    addEntries(SettingsSection.DATA, Res.string.settings_import, Res.string.settings_export_backup, Res.string.settings_clear_all_data)
    addEntries(SettingsSection.PRIVACY_AND_SECURITY, Res.string.settings_ai_features)

    if (isDesktopPlatform) {
        addEntries(
            SettingsSection.WINDOW,
            Res.string.settings_subnote_opening,
            Res.string.settings_show_scrollbar,
            Res.string.settings_panel_border,
            Res.string.settings_panel_border_width
        )
        if (!isWindowsDesktop) {
            addEntries(
                SettingsSection.WINDOW,
                Res.string.settings_custom_title_bar,
                Res.string.settings_auto_hide_title_bar
            )
        }
        addEntries(SettingsSection.SYNC, Res.string.settings_pair_mobile_device, Res.string.settings_sync_port)
        addEntries(SettingsSection.PRIVACY_AND_SECURITY, Res.string.settings_credential_storage)
    } else {
        addEntries(SettingsSection.GENERAL, Res.string.settings_unrestricted_background)
        addEntries(SettingsSection.EDITOR, Res.string.settings_keyboard_toolbar)
        addEntries(SettingsSection.HOME_AND_LAYOUT, Res.string.settings_open_home_first, Res.string.settings_mic_button)
        addEntries(SettingsSection.SYNC, Res.string.settings_pair_with_desktop)
        addEntries(SettingsSection.DATA, Res.string.settings_automatic_backups)
        addEntries(
            SettingsSection.PRIVACY_AND_SECURITY,
            Res.string.settings_app_lock,
            Res.string.settings_auto_lock,
            Res.string.settings_screen_security
        )
    }
}

private val appUpdateSearchEntries: List<SettingsSearchEntry> = buildList {
    addEntries(SettingsSection.GENERAL, Res.string.settings_update_check_now, Res.string.settings_update_check_on_launch)
}

/** Finds the pages, settings and rows whose name contains the typed text. */
@Composable
internal fun settingsSearchResults(query: String, isAccountAvailable: Boolean): List<SettingsSearchResult> {
    val donateSections = if (showsDonatePage()) listOf(SettingsSection.DONATE) else emptyList()
    val sectionResults = (settingsSectionGroups.flatten() + donateSections).map { section ->
        SettingsSearchResult(
            title = stringResource(section.titleResource),
            icon = section.icon,
            trailingLabel = null,
            target = SettingsSearchTarget.Section(section)
        )
    }
    val updateEntries = if (showsAppUpdateSettings()) appUpdateSearchEntries else emptyList()
    val settingResults = (settingsSearchEntries + updateEntries).map { entry ->
        SettingsSearchResult(
            title = stringResource(entry.titleResource),
            icon = entry.icon,
            trailingLabel = stringResource(entry.section.titleResource),
            target = SettingsSearchTarget.Section(entry.section)
        )
    }
    val homeRowResults = SettingsHomeRow.entries.map { row ->
        SettingsSearchResult(
            title = stringResource(row.titleResource),
            icon = row.icon,
            trailingLabel = null,
            target = SettingsSearchTarget.HomeRow(row)
        )
    }
    val accountResult = SettingsSearchResult(
        title = stringResource(Res.string.cloud_account),
        icon = Res.drawable.user2,
        trailingLabel = null,
        target = SettingsSearchTarget.Account
    )
    val accountResults = if (isAccountAvailable) listOf(accountResult) else emptyList()
    val trimmedQuery = query.trim()
    return (accountResults + sectionResults + settingResults + homeRowResults)
        .filter { result -> trimmedQuery.isNotEmpty() && result.title.contains(trimmedQuery, ignoreCase = true) }
        .distinctBy { result -> result.title to result.target }
}

/** The space to keep free at the bottom so the search bar covers nothing. */
@Composable
internal fun settingsSearchBarReservedHeight(): Dp =
    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() +
        EXPANDED_BOTTOM_BAR_PILL_HEIGHT + BOTTOM_BAR_BOTTOM_PADDING

/** Lists the results, or says that nothing was found. */
@Composable
internal fun SettingsSearchResultsCard(
    results: List<SettingsSearchResult>,
    onResultClick: (SettingsSearchTarget) -> Unit
) {
    if (results.isEmpty()) {
        SettingsSearchNoResults(modifier = Modifier.fillMaxWidth().padding(top = 48.dp))
        return
    }

    SettingsGroup(title = null) {
        results.forEachIndexed { index, result ->
            if (index > 0) SettingsDivider()
            SettingsActionRow(
                icon = painterResource(result.icon),
                title = result.title,
                trailingLabel = result.trailingLabel,
                onClick = { onResultClick(result.target) }
            )
        }
    }
}

/** Says that no setting matches the search. */
@Composable
internal fun SettingsSearchNoResults(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(Res.string.settings_search_no_results),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
        textAlign = TextAlign.Center,
        modifier = modifier.padding(horizontal = 24.dp)
    )
}
