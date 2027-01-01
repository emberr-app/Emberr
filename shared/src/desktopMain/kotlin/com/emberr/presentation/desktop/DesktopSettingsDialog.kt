// Shows Settings and its sub-pages in the shared window dialog on desktop, which fills the window for sign-up and login.
package com.emberr.presentation.desktop

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import com.emberr.domain.backup.manual.BackupContentChoice
import com.emberr.presentation.settings.SettingsScreen
import com.emberr.presentation.settings.components.LocalSettingsCardColor
import com.emberr.presentation.settings.home.SettingsSubPage
import com.emberr.presentation.account.CloudAccountScreen
import com.emberr.presentation.account.CloudAccountViewModel
import com.emberr.presentation.shared.components.dialogs.EmberrWindowDialog
import com.emberr.presentation.sync.SyncViewModel
import com.emberr.ui.theme.LocalAppIsDark
import org.koin.compose.viewmodel.koinViewModel

private const val EXPAND_MILLIS = 300

/** Opens Settings in the shared window dialog, with lighter cards in dark themes, and the sign-up and login steps over the whole window. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun DesktopSettingsDialog(
    navigation: DesktopNavigationState,
    syncViewModel: SyncViewModel,
    onExportBackup: (choice: BackupContentChoice) -> Unit,
    onExportMarkdownVault: (spaceIds: Set<String>) -> Unit
) {
    val settingsDialog = navigation.settingsDialog
    val isSignInFlowShown = isOnSignInStep(settingsDialog)
    EscapeStepsBackInsideAccount(settingsDialog)
    EmberrWindowDialog(
        isOpen = settingsDialog.isOpen,
        onDismissRequest = settingsDialog::close,
        expandProgress = animatedExpandProgress(isExpanded = isSignInFlowShown, openCount = settingsDialog.openCount),
        usesPageColors = isSignInFlowShown
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .onPointerEvent(PointerEventType.Press) { event ->
                    if (event.isMouseBackButtonPress) settingsDialog.goBackFromSubPage()
                }
        ) {
            val cardColor = if (LocalAppIsDark.current) MaterialTheme.colorScheme.surfaceVariant else null
            if (isSignInFlowShown) {
                CloudAccountScreen(onNavigateBack = settingsDialog::leaveSubPage, showTopBar = false)
            } else {
                CompositionLocalProvider(LocalSettingsCardColor provides cardColor) {
                    SettingsScreen(
                        onNavigateBack = settingsDialog::close,
                        onExportReady = onExportBackup,
                        onExportMarkdownVaultReady = onExportMarkdownVault,
                        onNavigateToSelfHostSetup = { settingsDialog.showSubPage(SettingsSubPage.SELF_HOST) },
                        onNavigateToEmberrCloud = { settingsDialog.showSubPage(SettingsSubPage.EMBERR_CLOUD) },
                        onNavigateToAbout = { settingsDialog.showSubPage(SettingsSubPage.ABOUT) },
                        onNavigateToImportNotes = { settingsDialog.showSubPage(SettingsSubPage.IMPORT) },
                        onNavigateToColorThemeSettings = { settingsDialog.showSubPage(SettingsSubPage.COLOR_THEME) },
                        onOpenWhatsNew = navigation::openWhatsNew,
                        desktopSubPage = settingsDialog.subPage,
                        onDesktopSubPageChange = settingsDialog::showSubPage,
                        syncViewModel = syncViewModel
                    )
                }
            }
        }
    }
}

/** Grows or shrinks the dialog between pages; each new opening starts at its final size. */
@Composable
private fun animatedExpandProgress(isExpanded: Boolean, openCount: Int): Float {
    val expandProgress by key(openCount) {
        animateFloatAsState(
            targetValue = if (isExpanded) 1f else 0f,
            animationSpec = tween(EXPAND_MILLIS, easing = FastOutSlowInEasing),
            label = "settings-dialog-expand"
        )
    }
    return expandProgress
}

/** Tells whether the dialog shows a sign-up or login step. */
@Composable
private fun isOnSignInStep(settingsDialog: DesktopSettingsDialogState): Boolean {
    if (settingsDialog.subPage != SettingsSubPage.EMBERR_CLOUD) return false
    val accountViewModel: CloudAccountViewModel = koinViewModel()
    val accountState by accountViewModel.screenState.collectAsState()
    return accountState.isInSignedOutFlow
}

/** Lets Escape and the mouse back button go one account step back, and keeps their usual meaning on other pages. */
@Composable
private fun EscapeStepsBackInsideAccount(settingsDialog: DesktopSettingsDialogState) {
    if (settingsDialog.subPage != SettingsSubPage.EMBERR_CLOUD) {
        // Gives Escape its usual meaning.
        SideEffect { settingsDialog.goBackInsidePage = null }
        return
    }
    val accountViewModel: CloudAccountViewModel = koinViewModel()
    val accountState by accountViewModel.screenState.collectAsState()
    // Points Escape at the previous step while there is one.
    SideEffect { settingsDialog.goBackInsidePage = if (accountState.canGoBack) accountViewModel::goBack else null }
}
