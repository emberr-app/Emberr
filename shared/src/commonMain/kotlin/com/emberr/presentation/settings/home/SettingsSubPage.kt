// The settings pages that open from a row instead of from the list of sections.
package com.emberr.presentation.settings.home

/** A page below Settings, with the page Back leads to and the section it belongs to. */
enum class SettingsSubPage(val parentPage: SettingsSubPage?, val section: SettingsSection?) {
    SELF_HOST(parentPage = null, section = SettingsSection.SYNC),
    EMBERR_CLOUD(parentPage = null, section = null),
    IMPORT(parentPage = null, section = SettingsSection.DATA),
    ABOUT(parentPage = null, section = null),
    COLOR_THEME(parentPage = null, section = SettingsSection.APPEARANCE),
    OPEN_SOURCE_LICENSES(parentPage = ABOUT, section = null),
    THIRD_PARTY_SERVICES(parentPage = ABOUT, section = null)
}
