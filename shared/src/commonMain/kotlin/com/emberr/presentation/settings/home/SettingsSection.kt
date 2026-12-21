// The pages and help rows listed on the settings home screen, and how they are grouped.
package com.emberr.presentation.settings.home

import androidx.compose.runtime.Composable
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.settings.general.showsAppUpdateSettings
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.badge_question_mark
import emberr.shared.generated.resources.doc_text
import emberr.shared.generated.resources.folder_sync
import emberr.shared.generated.resources.heart
import emberr.shared.generated.resources.house
import emberr.shared.generated.resources.info
import emberr.shared.generated.resources.lock
import emberr.shared.generated.resources.message
import emberr.shared.generated.resources.palette
import emberr.shared.generated.resources.refresh_cw
import emberr.shared.generated.resources.settings_about_emberr
import emberr.shared.generated.resources.settings_faq
import emberr.shared.generated.resources.settings_group_appearance
import emberr.shared.generated.resources.settings_group_data_storage
import emberr.shared.generated.resources.settings_group_desktop_window
import emberr.shared.generated.resources.settings_group_editor
import emberr.shared.generated.resources.settings_privacy_policy
import emberr.shared.generated.resources.settings_section_donate
import emberr.shared.generated.resources.settings_section_general
import emberr.shared.generated.resources.settings_section_home_layout
import emberr.shared.generated.resources.settings_section_plugins
import emberr.shared.generated.resources.settings_section_privacy_security
import emberr.shared.generated.resources.settings_section_sync
import emberr.shared.generated.resources.settings_send_feedback
import emberr.shared.generated.resources.settings_whats_new
import emberr.shared.generated.resources.sidebar
import emberr.shared.generated.resources.sliders_horizontal
import emberr.shared.generated.resources.star
import emberr.shared.generated.resources.text_type
import emberr.shared.generated.resources.widget2
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource

/** A settings page listed on the settings home screen, with its title, icon and whether its desktop heading is centered. */
enum class SettingsSection(
    val titleResource: StringResource,
    val icon: DrawableResource,
    val isHeadingCentered: Boolean = false
) {
    GENERAL(Res.string.settings_section_general, Res.drawable.sliders_horizontal),
    APPEARANCE(Res.string.settings_group_appearance, Res.drawable.palette),
    EDITOR(Res.string.settings_group_editor, Res.drawable.text_type),
    HOME_AND_LAYOUT(Res.string.settings_section_home_layout, Res.drawable.house),
    WINDOW(Res.string.settings_group_desktop_window, Res.drawable.sidebar),
    PLUGINS(Res.string.settings_section_plugins, Res.drawable.widget2),
    SYNC(Res.string.settings_section_sync, Res.drawable.refresh_cw),
    DATA(Res.string.settings_group_data_storage, Res.drawable.folder_sync),
    PRIVACY_AND_SECURITY(Res.string.settings_section_privacy_security, Res.drawable.lock),
    DONATE(Res.string.settings_section_donate, Res.drawable.heart, isHeadingCentered = true)
}

/** Whether Settings lists the Donate page: on desktop and Android installs outside Google Play, which doesn't allow outside payment links. */
@Composable
internal fun showsDonatePage(): Boolean = showsAppUpdateSettings()

/** A help or info row under the settings pages, such as FAQ or About Emberr. */
internal enum class SettingsHomeRow(val titleResource: StringResource, val icon: DrawableResource) {
    FAQ(Res.string.settings_faq, Res.drawable.badge_question_mark),
    SEND_FEEDBACK(Res.string.settings_send_feedback, Res.drawable.message),
    WHATS_NEW(Res.string.settings_whats_new, Res.drawable.star),
    PRIVACY_POLICY(Res.string.settings_privacy_policy, Res.drawable.doc_text),
    ABOUT_EMBERR(Res.string.settings_about_emberr, Res.drawable.info)
}

/** The settings pages in the cards they are grouped into on the home screen, leaving out pages this platform doesn't have. */
internal val settingsSectionGroups: List<List<SettingsSection>> = listOf(
    listOfNotNull(
        SettingsSection.GENERAL,
        SettingsSection.APPEARANCE,
        SettingsSection.EDITOR,
        SettingsSection.HOME_AND_LAYOUT,
        SettingsSection.WINDOW.takeIf { isDesktopPlatform },
        SettingsSection.PLUGINS
    ),
    listOf(SettingsSection.SYNC, SettingsSection.DATA, SettingsSection.PRIVACY_AND_SECURITY)
)

/** The settings page saved under this name, or null if no page has it. */
internal fun settingsSectionNamed(name: String?): SettingsSection? =
    SettingsSection.entries.firstOrNull { section -> section.name == name }
