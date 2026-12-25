// Gives every desktop window the look chosen in Settings.
package com.emberr.presentation.desktop.window

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.window.WindowState
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.prefs.SyncConstants
import com.emberr.domain.plugins.PluginSettingsRepository
import com.emberr.domain.theme.resolveLinuxSystemIsDark
import com.emberr.domain.util.time.desktopSystemFirstDayOfWeek
import com.emberr.domain.util.time.desktopSystemUsesTwentyFourHourClock
import com.emberr.domain.util.time.firstDayOfWeekPreferenceNamed
import com.emberr.domain.util.time.timeFormatPreferenceNamed
import com.emberr.ui.theme.EmberrTheme
import com.emberr.ui.theme.FontSizePreference
import com.emberr.ui.theme.FontStylePreference
import com.emberr.ui.theme.ThemePreference
import com.emberr.ui.theme.collectColorThemeSettings
import org.koin.compose.koinInject
import java.awt.Window

/** Applies the theme, fonts, clock, scale and plugins from Settings, and follows them when they change. */
@Composable
fun DesktopWindowTheme(window: Window, windowState: WindowState, content: @Composable () -> Unit) {
    val settingsManager = koinInject<SettingsManager>()
    val pluginSettingsRepository = koinInject<PluginSettingsRepository>()

    val fontSizePreferenceName by settingsManager.fontSizePreferenceFlow
        .collectAsState(initial = SyncConstants.DEFAULT_FONT_SIZE_PREFERENCE)
    val fontStylePreferenceName by settingsManager.fontStylePreferenceFlow
        .collectAsState(initial = SyncConstants.DEFAULT_FONT_STYLE_PREFERENCE)
    val timeFormatPreferenceName by settingsManager.timeFormatPreferenceFlow
        .collectAsState(initial = settingsManager.getTimeFormatPreference())
    val firstDayOfWeekPreferenceName by settingsManager.firstDayOfWeekPreferenceFlow
        .collectAsState(initial = settingsManager.getFirstDayOfWeekPreference())
    val automaticLinksEnabled by settingsManager.automaticLinksEnabledFlow
        .collectAsState(initial = settingsManager.isAutomaticLinksEnabled())
    val interfaceScalePercent by settingsManager.interfaceScalePercentFlow
        .collectAsState(initial = settingsManager.getInterfaceScalePercent())
    val enabledPlugins by pluginSettingsRepository.enabledPlugins.collectAsState()

    FollowLiveDisplayScale(windowState) {
        EmberrTheme(
            darkTheme = settingsManager.collectIsDarkTheme(),
            fontSizePreference = runCatching { FontSizePreference.valueOf(fontSizePreferenceName) }
                .getOrDefault(FontSizePreference.DEFAULT),
            fontStylePreference = runCatching { FontStylePreference.valueOf(fontStylePreferenceName) }
                .getOrDefault(FontStylePreference.POPPINS),
            colorThemeSettings = settingsManager.collectColorThemeSettings(),
            usesTwentyFourHourClock = timeFormatPreferenceNamed(timeFormatPreferenceName)
                .usesTwentyFourHourClock(desktopSystemUsesTwentyFourHourClock()),
            firstDayOfWeek = firstDayOfWeekPreferenceNamed(firstDayOfWeekPreferenceName)
                .firstDayOfWeek(desktopSystemFirstDayOfWeek()),
            automaticLinksEnabled = automaticLinksEnabled,
            enabledPlugins = enabledPlugins,
            interfaceScalePercent = interfaceScalePercent
        ) {
            MatchWindowsTitleBarToAppTheme(window)
            content()
        }
    }
}

/** Follows the light or dark choice, which can also be left to the system. */
@Composable
private fun SettingsManager.collectIsDarkTheme(): Boolean {
    val themePreferenceName by themePreferenceFlow.collectAsState(initial = SyncConstants.DEFAULT_THEME_PREFERENCE)
    val themePreference = runCatching { ThemePreference.valueOf(themePreferenceName) }.getOrDefault(ThemePreference.SYSTEM)
    val linuxSystemIsDark = remember { resolveLinuxSystemIsDark() }
    val systemIsDark = isSystemInDarkTheme()
    return when (themePreference) {
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
        ThemePreference.SYSTEM -> linuxSystemIsDark ?: systemIsDark
    }
}
