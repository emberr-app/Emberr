// The main window on desktop, with the whole app in it.
package com.emberr.presentation.desktop.window

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowState
import com.emberr.core.desktop.DesktopSingleInstance
import com.emberr.domain.plugins.Plugin
import com.emberr.domain.reminders.ReminderClickBus
import com.emberr.domain.util.export.DesktopExportThreads
import com.emberr.domain.util.export.handleExportBackup
import com.emberr.domain.util.export.handleExportMarkdown
import com.emberr.domain.util.export.handleExportMarkdownVault
import com.emberr.domain.util.export.handleExportPdf
import com.emberr.domain.util.language.appliedAppLanguageTag
import com.emberr.domain.util.language.stringInAppLanguage
import com.emberr.domain.util.system.StartupLog
import com.emberr.presentation.EmberrApp
import com.emberr.presentation.desktop.DesktopEscapeKeyBus
import com.emberr.presentation.desktop.DesktopSearchShortcutBus
import com.emberr.presentation.desktop.DesktopToastHost
import com.emberr.presentation.desktop.SlowFrameReporter
import com.emberr.presentation.desktop.dataside.DataSideStage
import com.emberr.presentation.desktop.dataside.DesktopDataSideSwitcher
import com.emberr.presentation.desktop.dataside.SideScreen
import com.emberr.presentation.desktop.tabs.handleTabShortcut
import com.emberr.presentation.desktop.update.AppUpdatePromptDialog
import com.emberr.presentation.desktop.update.SelfHostUpdateRequiredPrompt
import com.emberr.presentation.markdownfile.page.LocalOpenTextFiles
import com.emberr.presentation.markdownfile.page.OpenTextFiles
import com.emberr.presentation.navigation.Screen
import com.emberr.presentation.settings.privacy.PlainTextSecretWarningDialog
import com.emberr.presentation.shared.LanguageChangeTransitionHost
import com.emberr.presentation.shared.editor.GlobalEditorState
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.desktop_backup_only_on_android_message
import emberr.shared.generated.resources.desktop_backup_only_on_android_title
import emberr.shared.generated.resources.desktop_select_document
import emberr.shared.generated.resources.desktop_select_image
import kotlinx.coroutines.flow.filterNotNull
import java.awt.Frame
import java.io.File
import javax.swing.JOptionPane

private const val MAIN_WINDOW_TITLE = "Emberr"

/** Shows the main window and reports when its first frame is drawn. */
@Composable
fun MainWindow(
    windowState: WindowState,
    dataSideSwitcher: DesktopDataSideSwitcher,
    openTextFiles: OpenTextFiles,
    usesCustomWindowFrame: Boolean,
    autoHideTitleBar: Boolean,
    fileOpenRequestCount: Int,
    onFirstFrameDrawn: () -> Unit,
    onCloseRequest: () -> Unit
) {
    val dataSession = dataSideSwitcher.session

    Window(
        onCloseRequest = onCloseRequest,
        title = MAIN_WINDOW_TITLE,
        state = windowState,
        undecorated = usesCustomWindowFrame,
        transparent = usesCustomWindowFrame,
        icon = painterResource("app_icon.png"),
        onPreviewKeyEvent = { event -> handleMainWindowShortcut(event, dataSideSwitcher) },
        onKeyEvent = { event ->
            if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) DesktopEscapeKeyBus.notifyPressed()
            GlobalEditorState.undoOrRedoShortcutOfLastUsedEditor?.invoke(event) ?: false
        }
    ) {
        // Lets the background work start once the window is drawn.
        LaunchedEffect(Unit) {
            withFrameNanos { }
            StartupLog.step("First frame of the main window drawn")
            onFirstFrameDrawn()
        }

        SlowFrameReporter.ReportSlowFramesDuringInput()
        RaiseWindowWhenAsked(window, fileOpenRequestCount)

        key(dataSession) {
            DesktopWindowTheme(window, windowState) {
                EmberrWindowFrame(
                    windowState = windowState,
                    isEnabled = usesCustomWindowFrame,
                    windowTitle = MAIN_WINDOW_TITLE,
                    autoHideTitleBar = autoHideTitleBar,
                    hasTopRowAtStart = dataSession.settingsManager.isOnboardingCompleted(),
                    onCloseRequest = onCloseRequest
                ) {
                    SideScreen(dataSideSwitcher) {
                        CompositionLocalProvider(LocalOpenTextFiles provides openTextFiles) {
                            MainWindowApp(window, mediaDirectory = dataSession.storage.mediaDirectory)
                        }
                        PlainTextSecretWarningDialog()
                        AppUpdatePromptDialog()
                        SelfHostUpdateRequiredPrompt()
                    }
                    DesktopToastHost()
                }
            }
        }
    }
}

/** Handles search, tab and zoom shortcuts, and swallows every key while the data is being switched. */
private fun handleMainWindowShortcut(event: KeyEvent, dataSideSwitcher: DesktopDataSideSwitcher): Boolean {
    if (dataSideSwitcher.stage != DataSideStage.OPEN) return true

    val isCommandPressed = event.isCtrlPressed || event.isMetaPressed
    if (event.type == KeyEventType.KeyDown && event.key == Key.F && isCommandPressed) {
        DesktopSearchShortcutBus.requestOpen()
        return true
    }

    val dataSession = dataSideSwitcher.session
    val areTabsOn = Plugin.TABS in dataSession.pluginSettingsRepository.enabledPlugins.value
    if (areTabsOn && handleTabShortcut(event)) return true
    return handleInterfaceScaleShortcut(event, dataSession.settingsManager)
}

/** Brings the window to the front for a clicked reminder, a second start of Emberr and files opened with it. */
@Composable
private fun RaiseWindowWhenAsked(window: Frame, fileOpenRequestCount: Int) {
    // Brings the window to the front when a reminder is clicked.
    LaunchedEffect(Unit) {
        ReminderClickBus.pendingReminderId.filterNotNull().collect {
            window.toFront()
            window.requestFocus()
        }
    }

    // Brings the window to the front when Emberr is started a second time.
    LaunchedEffect(Unit) {
        DesktopSingleInstance.showWindowRequests.collect { raiseWindowToFront(window) }
    }

    // Brings the window to the front each time files are opened with Emberr.
    LaunchedEffect(fileOpenRequestCount) {
        if (fileOpenRequestCount > 0) raiseWindowToFront(window)
    }
}

/** Shows the app and connects it to the file dialogs, exports and messages of this window. */
@Composable
private fun MainWindowApp(window: Frame, mediaDirectory: File) {
    val selectImageTitle = stringInAppLanguage(Res.string.desktop_select_image)
    val selectDocumentTitle = stringInAppLanguage(Res.string.desktop_select_document)
    val backupOnlyOnAndroidMessage = stringInAppLanguage(Res.string.desktop_backup_only_on_android_message)
    val backupOnlyOnAndroidTitle = stringInAppLanguage(Res.string.desktop_backup_only_on_android_title)
    val messageScope = rememberCoroutineScope()

    LanguageChangeTransitionHost(languageTag = appliedAppLanguageTag) {
        EmberrApp(
            startRoute = Screen.Splash.route,
            onPickImage = { onPathSelected -> pickImage(window, selectImageTitle, onPathSelected) },
            onPickDocument = { onPathSelected -> pickDocument(window, selectDocumentTitle, onPathSelected) },
            onOpenFile = { path, _ -> openFileOrTellWhy(path, mediaDirectory, window, messageScope) },
            onExportMarkdown = { export ->
                DesktopExportThreads.start { handleExportMarkdown(window, export) }
            },
            onExportPdf = { fileName, title, blocks ->
                DesktopExportThreads.start { handleExportPdf(window, fileName, title, blocks) }
            },
            onExportBackup = { choice ->
                DesktopExportThreads.start { handleExportBackup(window, choice) }
            },
            onExportMarkdownVault = { spaceIds ->
                DesktopExportThreads.start { handleExportMarkdownVault(window, spaceIds) }
            },
            onRequestBackupFolder = {
                showMessage(window, backupOnlyOnAndroidMessage, backupOnlyOnAndroidTitle, JOptionPane.INFORMATION_MESSAGE)
            }
        )
    }
}
