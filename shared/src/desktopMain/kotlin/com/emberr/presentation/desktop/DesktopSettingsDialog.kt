// Shows Settings and its sub-pages in the shared full-window dialog on desktop.
package com.emberr.presentation.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isBackPressed
import androidx.compose.ui.input.pointer.onPointerEvent
import com.emberr.domain.backup.manual.BackupContentChoice
import com.emberr.presentation.settings.SettingsScreen
import com.emberr.presentation.settings.components.LocalSettingsCardColor
import com.emberr.presentation.settings.home.SettingsSubPage
import com.emberr.presentation.shared.components.dialogs.EmberrWindowDialog
import com.emberr.presentation.shared.components.layout.LocalDesktopSidebarToggle
import com.emberr.presentation.sync.SyncViewModel
import com.emberr.ui.theme.LocalAppIsDark

/** Opens Settings in the shared window dialog, with lighter cards in dark themes. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun DesktopSettingsDialog(
    navigation: DesktopNavigationState,
    syncViewModel: SyncViewModel,
    onExportBackup: (choice: BackupContentChoice) -> Unit,
    onExportMarkdownVault: (spaceIds: Set<String>) -> Unit
) {
    EmberrWindowDialog(
        isOpen = navigation.isSettingsOpen,
        onDismissRequest = navigation::closeSettings
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .onPointerEvent(PointerEventType.Press) { event ->
                    if (event.buttons.isBackPressed) navigation.goBackFromSettingsSubPage()
                }
        ) {
            val cardColor = if (LocalAppIsDark.current) MaterialTheme.colorScheme.surfaceVariant else null
            CompositionLocalProvider(
                LocalDesktopSidebarToggle provides null,
                LocalSettingsCardColor provides cardColor
            ) {
                SettingsScreen(
                    onNavigateBack = navigation::closeSettings,
                    onExportReady = onExportBackup,
                    onExportMarkdownVaultReady = onExportMarkdownVault,
                    onNavigateToSelfHostSetup = { navigation.showSettingsSubPage(SettingsSubPage.SELF_HOST) },
                    onNavigateToEmberrCloud = { navigation.showSettingsSubPage(SettingsSubPage.EMBERR_CLOUD) },
                    onNavigateToAbout = { navigation.showSettingsSubPage(SettingsSubPage.ABOUT) },
                    onNavigateToImportNotes = { navigation.showSettingsSubPage(SettingsSubPage.IMPORT) },
                    onNavigateToColorThemeSettings = { navigation.showSettingsSubPage(SettingsSubPage.COLOR_THEME) },
                    onOpenWhatsNew = navigation::openWhatsNew,
                    desktopSubPage = navigation.settingsSubPage,
                    onDesktopSubPageChange = navigation::showSettingsSubPage,
                    syncViewModel = syncViewModel
                )
            }
        }
    }
}
