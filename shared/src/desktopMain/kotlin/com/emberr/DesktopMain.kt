// Starts the desktop app: the main window, sticky note windows, the tray and the startup work.
package com.emberr

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import coil3.memory.MemoryCache
import coil3.network.ktor3.KtorNetworkFetcherFactory
import com.emberr.core.desktop.DesktopAppStorage
import com.emberr.core.desktop.DesktopSingleInstance
import com.emberr.core.desktop.UiThreadStallWatchdog
import com.emberr.core.desktop.eraseAppDataIfRequested
import com.emberr.core.desktop.filesToOpenFrom
import com.emberr.core.security.secrets.DesktopSecretStore
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.prefs.SyncConstants
import com.emberr.data.local.room.entity.NoteKind
import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.calendar.upgradeOldCalendarData
import com.emberr.di.desktopModule
import com.emberr.di.sharedModule
import com.emberr.domain.media.LocalMediaGarbageCollector
import com.emberr.domain.media.LocalMediaGcTrigger
import com.emberr.domain.selfhost.sync.ForegroundSyncPoller
import com.emberr.domain.selfhost.crypto.SecureSyncKeyStorage
import com.emberr.domain.ai.external.SecureAiKeyStorage
import com.emberr.domain.cloud.CloudAvailability
import com.emberr.domain.cloud.account.CloudAccountStorage
import com.emberr.domain.selfhost.sync.SelfHostSyncLog
import com.emberr.domain.selfhost.sync.SelfHostSyncScheduler
import com.emberr.domain.cloud.sync.CloudSyncScheduler
import com.emberr.domain.textfile.defaultapp.addEmberrToWindowsOpenWithList
import com.emberr.domain.update.AppUpdateController
import com.emberr.domain.update.StagedUpdateStartResult
import com.emberr.domain.update.detectStagedUpdateInstallation
import com.emberr.presentation.desktop.SmoothShrinkImageDecoder
import com.emberr.domain.util.system.appVersionName
import com.emberr.domain.util.system.isWindowsDesktop
import com.emberr.domain.util.system.StartupLog
import com.emberr.domain.util.system.timeStartupStep
import com.emberr.presentation.EmberrApp
import com.emberr.presentation.LocalImagePicker
import com.emberr.presentation.settings.privacy.PlainTextSecretWarningDialog
import com.emberr.presentation.settings.data.importer.showOnlyImages
import com.emberr.presentation.desktop.DesktopEscapeKeyBus
import com.emberr.presentation.desktop.DesktopSearchShortcutBus
import com.emberr.presentation.desktop.DesktopRestartBus
import com.emberr.presentation.desktop.DesktopToastHost
import com.emberr.presentation.desktop.EmberrSystemTray
import com.emberr.presentation.desktop.SlowFrameReporter
import com.emberr.presentation.desktop.TrayMenuAction
import com.emberr.domain.plugins.Plugin
import com.emberr.domain.plugins.PluginSettingsRepository
import com.emberr.presentation.desktop.tabs.handleTabShortcut
import com.emberr.presentation.desktop.update.AppUpdatePromptDialog
import com.emberr.presentation.desktop.update.SelfHostUpdateRequiredPrompt
import com.emberr.presentation.desktop.window.CustomWindowFrameSupport
import com.emberr.presentation.desktop.window.DesktopAppRelauncher
import com.emberr.presentation.desktop.window.DesktopWindowTheme
import com.emberr.presentation.desktop.window.EmberrWindowFrame
import com.emberr.presentation.desktop.window.handleInterfaceScaleShortcut
import com.emberr.presentation.desktop.window.raiseWindowToFront
import com.emberr.presentation.desktop.window.WindowFrameSize
import com.emberr.presentation.home.note.NoteScreen
import com.emberr.presentation.markdownfile.page.LocalOpenTextFiles
import com.emberr.presentation.markdownfile.page.OpenTextFiles
import com.emberr.presentation.shared.canvas.CanvasScreen
import com.emberr.presentation.shared.StickyNoteWindowBus
import com.emberr.domain.sync.LanSyncServerController
import com.emberr.domain.util.export.handleExportBackup
import com.emberr.domain.util.export.handleExportMarkdown
import com.emberr.domain.util.export.handleExportMarkdownVault
import com.emberr.domain.util.export.handleExportPdf
import com.emberr.presentation.navigation.Screen
import com.emberr.presentation.shared.editor.ActiveEditorRegistry
import com.emberr.presentation.shared.editor.GlobalEditorState
import com.emberr.presentation.shared.LanguageChangeTransitionHost
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.FlowPreview
import com.emberr.domain.reminders.DesktopReminderShownBus
import com.emberr.domain.reminders.ReminderClickBus
import com.emberr.domain.reminders.ReminderRescheduler
import com.emberr.domain.util.language.applySavedAppLanguage
import com.emberr.domain.util.language.appliedAppLanguageTag
import com.emberr.domain.util.language.stringInAppLanguage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.withContext
import org.koin.core.Koin
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin
import org.koin.core.qualifier.named
import java.awt.Frame
import java.nio.file.Path
import javax.swing.JOptionPane
import javax.swing.SwingUtilities
import kotlin.time.Duration.Companion.milliseconds
import emberr.shared.generated.resources.desktop_backup_only_on_android_message
import emberr.shared.generated.resources.desktop_backup_only_on_android_title
import emberr.shared.generated.resources.desktop_error
import emberr.shared.generated.resources.desktop_file_not_found_message
import emberr.shared.generated.resources.desktop_file_not_found_title
import emberr.shared.generated.resources.desktop_open_file_failed
import emberr.shared.generated.resources.desktop_select_document
import emberr.shared.generated.resources.desktop_select_image
import emberr.shared.generated.resources.desktop_sticky_note
import emberr.shared.generated.resources.desktop_tray_close_window
import emberr.shared.generated.resources.desktop_tray_open_emberr
import emberr.shared.generated.resources.desktop_tray_quit
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.getString
import emberr.shared.generated.resources.Res

private const val DESKTOP_IMAGE_CACHE_BYTES = 48L * 1024 * 1024
private const val MILLIS_TO_WAIT_FOR_FIRST_FRAME_BEFORE_STARTING_ANYWAY = 4000L
private const val MILLIS_TO_WAIT_BEFORE_SECRET_STORE_AND_LAN_SYNC = 2_000L
private const val MILLIS_TO_WAIT_BEFORE_FIRST_SELF_HOST_SYNC = 5_000L
private const val MILLIS_TO_WAIT_BEFORE_UPDATE_CHECK = 30_000L

/** Starts the desktop app, or passes the files to open to the one that is already running and wakes it. */
fun main(arguments: Array<String>) {
    val filesToOpen = filesToOpenFrom(arguments)
    if (!DesktopSingleInstance.claimOwnershipOrWakeRunningApp(filesToOpen)) return

    val stagedUpdateInstallation = detectStagedUpdateInstallation()
    val stagedUpdateStartResult = if (filesToOpen.isEmpty()) {
        stagedUpdateInstallation?.installNewerStagedUpdateInsteadOfStarting(appVersionName)
    } else {
        null
    }
    if (stagedUpdateStartResult == StagedUpdateStartResult.InstallerStarted) {
        DesktopSingleInstance.releaseOwnership()
        return
    }
    stagedUpdateInstallation?.installStagedUpdateWhenAppQuits(appVersionName)

    eraseAppDataIfRequested(DesktopAppStorage.emberrDirectory)
    val appDataFolderStartsEmpty = DesktopAppStorage.holdsNoAppData(DesktopAppStorage.emberrDirectory)

    runEmberrDesktopApp(
        stagedUpdateCouldNotStart = stagedUpdateStartResult == StagedUpdateStartResult.InstallerCouldNotStart,
        appDataFolderStartsEmpty = appDataFolderStartsEmpty,
        launchArguments = arguments.toList(),
        filesToOpen = filesToOpen
    )
}

/** Clears sign-ins and keys that stayed in the system's password store after an earlier install was removed. */
private suspend fun forgetSecretsLeftByAnEarlierInstall(koin: Koin) {
    runCatching { koin.get<SettingsManager>().clearSyncPairing() }
    runCatching { koin.get<SecureSyncKeyStorage>().clearAll() }
    runCatching { koin.get<SecureAiKeyStorage>().clearAll() }
    runCatching { koin.get<CloudAccountStorage>().clearAll() }
}

/** Runs the app's windows, tray and background work; the files it starts with open in tabs. */
private fun runEmberrDesktopApp(
    stagedUpdateCouldNotStart: Boolean,
    appDataFolderStartsEmpty: Boolean,
    launchArguments: List<String>,
    filesToOpen: List<Path>
) = application {

    remember {
        StartupLog.step(
            "Emberr $appVersionName on ${System.getProperty("os.name")} ${System.getProperty("os.version")}, " +
                "Java ${System.getProperty("java.version")}, ${Runtime.getRuntime().availableProcessors()} processors, " +
                "process ${ProcessHandle.current().pid()}"
        )
        UiThreadStallWatchdog.watchForTheNextFewMinutes()
        timeStartupStep("Koin startup") {
            startKoin {
                modules(sharedModule, desktopModule)
            }
        }
        applySavedAppLanguage()
        Unit
    }

    var isBackgroundStartupAllowed by remember { mutableStateOf(false) }

    // Starts the background work after a while even when no main window was drawn.
    LaunchedEffect(Unit) {
        delay(MILLIS_TO_WAIT_FOR_FIRST_FRAME_BEFORE_STARTING_ANYWAY)
        if (!isBackgroundStartupAllowed) StartupLog.step("No first frame after 4 s, starting background work anyway")
        isBackgroundStartupAllowed = true
    }

    setSingletonImageLoaderFactory { context ->
        ImageLoader.Builder(context)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizeBytes(DESKTOP_IMAGE_CACHE_BYTES)
                    .build()
            }
            .components {
                add(KtorNetworkFetcherFactory())
                add(SmoothShrinkImageDecoder.Factory())
            }
            .build()
    }

    // Prepares spaces, daily notes and birthdays off the main thread.
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            timeStartupStep("Space preparation") {
                GlobalContext.get().get<com.emberr.domain.space.SpaceRepository>().prepareSpacesForLaunch()
            }
            timeStartupStep("Daily note and category move to account") {
                GlobalContext.get().get<com.emberr.domain.repository.NoteRepository>()
                    .moveDailyNotesAndCategoriesToAccount(GlobalContext.get().get<CoroutineScope>(named("AppScope")))
            }
            timeStartupStep("Birthdays category keeper start") {
                GlobalContext.get().get<com.emberr.domain.people.BirthdaysCategoryKeeper>().start()
            }
            timeStartupStep("Birthday reminder start") {
                GlobalContext.get().get<com.emberr.domain.people.BirthdayReminderScheduler>().start()
            }
        }
    }

    // Schedules reminders, and schedules the next ones each time some were shown.
    LaunchedEffect(isBackgroundStartupAllowed) {
        if (!isBackgroundStartupAllowed) return@LaunchedEffect
        val reminderRescheduler = GlobalContext.get().get<ReminderRescheduler>()
        timeStartupStep("Reminder rescheduling") {
            withContext(Dispatchers.IO) { reminderRescheduler.rescheduleUpcomingReminders() }
        }
        // Turns calendar data from older versions into events.
        GlobalContext.get().get<CoroutineScope>(named("AppScope")).launch {
            upgradeOldCalendarData(
                taskToEventConverter = GlobalContext.get().get<com.emberr.domain.calendar.TaskToEventConverter>(),
                calendarTaskRepository = GlobalContext.get().get<com.emberr.domain.repository.CalendarTaskRepository>()
            )
        }
        val birthdayReminderScheduler = GlobalContext.get().get<com.emberr.domain.people.BirthdayReminderScheduler>()
        DesktopReminderShownBus.remindersShown.collect {
            withContext(Dispatchers.IO) {
                reminderRescheduler.rescheduleUpcomingReminders()
                birthdayReminderScheduler.rescheduleBirthdayReminders()
            }
        }
    }

    // Lets Windows offer Emberr for .md and .txt files.
    LaunchedEffect(isBackgroundStartupAllowed) {
        if (!isBackgroundStartupAllowed || !isWindowsDesktop) return@LaunchedEffect
        withContext(Dispatchers.IO) { addEmberrToWindowsOpenWithList() }
    }

    // Opens the password store and starts syncing with devices nearby.
    LaunchedEffect(isBackgroundStartupAllowed) {
        if (!isBackgroundStartupAllowed) return@LaunchedEffect
        delay(MILLIS_TO_WAIT_BEFORE_SECRET_STORE_AND_LAN_SYNC)
        withContext(Dispatchers.IO) {
            val koin = GlobalContext.get()
            timeStartupStep("Secret store startup") {
                val desktopSecretStore = koin.get<DesktopSecretStore>()
                desktopSecretStore.initialise()
                desktopSecretStore.awaitReadyState()
            }
            timeStartupStep("LAN sync startup") {
                koin.get<LanSyncServerController>().startIfPaired()
            }
        }
    }

    // Starts the self-hosted sync schedules, then cloud sync once it is available on this device.
    LaunchedEffect(isBackgroundStartupAllowed) {
        if (!isBackgroundStartupAllowed) return@LaunchedEffect
        delay(MILLIS_TO_WAIT_BEFORE_FIRST_SELF_HOST_SYNC)
        withContext(Dispatchers.IO) {
            val koin = GlobalContext.get()
            koin.get<DesktopSecretStore>().awaitReadyState()
            if (appDataFolderStartsEmpty) {
                timeStartupStep("Forgetting secrets left by an earlier install") {
                    forgetSecretsLeftByAnEarlierInstall(koin)
                }
            }
            val secureSyncKeyStorage = koin.get<SecureSyncKeyStorage>()
            val selfHostSyncScheduler = koin.get<SelfHostSyncScheduler>()
            val foregroundSyncPoller = koin.get<ForegroundSyncPoller>()

            val isVaultConfigured = secureSyncKeyStorage.getServerCredentials() != null &&
                    secureSyncKeyStorage.getEncryptionKey() != null

            if (isVaultConfigured) {
                SelfHostSyncLog.d("DesktopMain: vault already configured, arming background sync schedules on launch")
                selfHostSyncScheduler.scheduleDailySyncThenMediaSync()
                foregroundSyncPoller.start()
            } else {
                SelfHostSyncLog.d("DesktopMain: no self-host vault configured, skipping background sync schedules")
            }

            // Starts cloud sync once Emberr Cloud is available on this device.
            launch {
                koin.get<CloudAvailability>().awaitAvailable()
                koin.get<CloudSyncScheduler>().start()
            }
        }
    }

    // Looks for an app update, or reports that the last one could not be installed.
    LaunchedEffect(isBackgroundStartupAllowed) {
        if (!isBackgroundStartupAllowed) return@LaunchedEffect
        if (stagedUpdateCouldNotStart) {
            GlobalContext.get().get<AppUpdateController>().reportInstallerCouldNotStart()
            return@LaunchedEffect
        }
        delay(MILLIS_TO_WAIT_BEFORE_UPDATE_CHECK)
        withContext(Dispatchers.IO) {
            timeStartupStep("Update check") {
                GlobalContext.get().get<AppUpdateController>().checkOnLaunch()
            }
        }
    }

    // Deletes leftover media files once cleanup requests stop coming in.
    @OptIn(FlowPreview::class)
    LaunchedEffect(isBackgroundStartupAllowed) {
        if (!isBackgroundStartupAllowed) return@LaunchedEffect
        val localMediaGarbageCollector = withContext(Dispatchers.IO) {
            GlobalContext.get().get<LocalMediaGarbageCollector>()
        }
        LocalMediaGcTrigger.cleanupRequests
            .debounce(2000L.milliseconds)
            .collect {
                localMediaGarbageCollector.deleteExpiredTempFiles()
            }
    }

    val applicationScope = rememberCoroutineScope()
    val openTextFiles = remember { OpenTextFiles(applicationScope).apply { filesToOpen.forEach { file -> requestTab(file) } } }

    var isMainWindowOpen by remember { mutableStateOf(true) }
    val mainWindowState = rememberWindowState(width = 1200.dp, height = 800.dp)

    val showMainWindow = {
        if (!isMainWindowOpen) {
            StartupLog.step("Main window reopened")
            UiThreadStallWatchdog.watchForTheNextFewMinutes()
        }
        isMainWindowOpen = true
        mainWindowState.isMinimized = false
    }
    val isMainWindowOnScreen = isMainWindowOpen && !mainWindowState.isMinimized
    var fileOpenRequestCount by remember { mutableIntStateOf(0) }
    val quitAfterSaving: () -> Unit = {
        // Quits once every open text file is saved, or shows the one that can't be.
        applicationScope.launch { if (openTextFiles.saveAll()) exitApplication() else showMainWindow() }
    }

    // Opens the main window when a reminder is clicked.
    LaunchedEffect(Unit) {
        ReminderClickBus.pendingReminderId.filterNotNull().collect { showMainWindow() }
    }

    // Opens the main window when Emberr is started a second time.
    LaunchedEffect(Unit) {
        DesktopSingleInstance.showWindowRequests.collect { showMainWindow() }
    }

    // Opens the files that are opened with Emberr while it runs.
    LaunchedEffect(Unit) {
        DesktopSingleInstance.fileOpenRequests.collect { files ->
            files.forEach { file -> openTextFiles.requestTab(file) }
            showMainWindow()
            fileOpenRequestCount++
        }
    }

    if (isBackgroundStartupAllowed) {
    key(appliedAppLanguageTag) {
    EmberrSystemTray(
        iconResourcePath = "tray_icon.png",
        tooltip = "Emberr",
        onIconClick = {
            if (isMainWindowOnScreen) isMainWindowOpen = false else showMainWindow()
        },
        actions = listOf(
            TrayMenuAction(stringResource(Res.string.desktop_tray_open_emberr)) { showMainWindow() },
            TrayMenuAction(stringResource(Res.string.desktop_tray_close_window)) { isMainWindowOpen = false },
            TrayMenuAction(stringResource(Res.string.desktop_tray_quit)) { quitAfterSaving() }
        )
    )
    }
    }

    // Saves everything and starts the app again, unless an open text file can't be saved.
    LaunchedEffect(DesktopRestartBus.isRestartRequested) {
        if (!DesktopRestartBus.isRestartRequested) return@LaunchedEffect
        if (!openTextFiles.saveAll()) {
            DesktopRestartBus.cancelRestart()
            return@LaunchedEffect
        }
        withContext(NonCancellable) { ActiveEditorRegistry.flushAllPending() }
        DesktopSingleInstance.releaseOwnership()
        DesktopAppRelauncher.startNewInstance(argumentsToLeaveOut = launchArguments)
        exitApplication()
    }

    val mainSettingsManager = remember { GlobalContext.get().get<SettingsManager>() }
    val pluginSettingsRepository = remember { GlobalContext.get().get<PluginSettingsRepository>() }
    val useCustomWindowFrame = remember {
        CustomWindowFrameSupport.isSupportedByDesktop &&
            mainSettingsManager.isCustomWindowFrameEnabled()
    }
    val autoHideTitleBar by mainSettingsManager.autoHideTitleBarFlow
        .collectAsState(initial = SyncConstants.DEFAULT_AUTO_HIDE_TITLE_BAR)

    if (isMainWindowOpen) {
    Window(
        onCloseRequest = { isMainWindowOpen = false },
        title = "Emberr",
        state = mainWindowState,
        undecorated = useCustomWindowFrame,
        transparent = useCustomWindowFrame,
        icon = painterResource("app_icon.png"),
        onPreviewKeyEvent = { event ->
            if (event.type == KeyEventType.KeyDown && event.key == Key.F && (event.isCtrlPressed || event.isMetaPressed)) {
                DesktopSearchShortcutBus.requestOpen()
                true
            } else {
                val areTabsOn = Plugin.TABS in pluginSettingsRepository.enabledPlugins.value
                (areTabsOn && handleTabShortcut(event)) || handleInterfaceScaleShortcut(event, mainSettingsManager)
            }
        },
        onKeyEvent = { event ->
            if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) DesktopEscapeKeyBus.notifyPressed()
            GlobalEditorState.undoOrRedoShortcutOfLastUsedEditor?.invoke(event) ?: false
        }
    ) {
        val currentWindow = this.window as Frame
        val selectImageTitle = stringInAppLanguage(Res.string.desktop_select_image)
        val selectDocumentTitle = stringInAppLanguage(Res.string.desktop_select_document)
        val fileNotFoundMessage = stringInAppLanguage(Res.string.desktop_file_not_found_message)
        val fileNotFoundTitle = stringInAppLanguage(Res.string.desktop_file_not_found_title)
        val openFileErrorScope = rememberCoroutineScope()
        val backupOnlyOnAndroidMessage = stringInAppLanguage(Res.string.desktop_backup_only_on_android_message)
        val backupOnlyOnAndroidTitle = stringInAppLanguage(Res.string.desktop_backup_only_on_android_title)

        // Lets the background work start once the window is drawn.
        LaunchedEffect(Unit) {
            withFrameNanos { }
            StartupLog.step("First frame of the main window drawn")
            isBackgroundStartupAllowed = true
        }

        SlowFrameReporter.ReportSlowFramesDuringInput()

        // Brings the window to the front when a reminder is clicked.
        LaunchedEffect(Unit) {
            ReminderClickBus.pendingReminderId.filterNotNull().collect {
                currentWindow.toFront()
                currentWindow.requestFocus()
            }
        }

        // Brings the window to the front when Emberr is started a second time.
        LaunchedEffect(Unit) {
            DesktopSingleInstance.showWindowRequests.collect {
                raiseWindowToFront(currentWindow)
            }
        }

        // Brings the window to the front each time files are opened with Emberr.
        LaunchedEffect(fileOpenRequestCount) {
            if (fileOpenRequestCount > 0) raiseWindowToFront(currentWindow)
        }

        DesktopWindowTheme(currentWindow, mainWindowState) {
            EmberrWindowFrame(
                windowState = mainWindowState,
                isEnabled = useCustomWindowFrame,
                windowTitle = "Emberr",
                autoHideTitleBar = autoHideTitleBar,
                hasTopRowAtStart = mainSettingsManager.isOnboardingCompleted(),
                onCloseRequest = { isMainWindowOpen = false }
            ) {
                CompositionLocalProvider(LocalOpenTextFiles provides openTextFiles) {
                    LanguageChangeTransitionHost(languageTag = appliedAppLanguageTag) {
                        EmberrApp(
                            startRoute = Screen.Splash.route,
                            onPickImage = { onPathSelected ->
                                val dialog = java.awt.FileDialog(currentWindow, selectImageTitle, java.awt.FileDialog.LOAD)
                                dialog.showOnlyImages()
                                dialog.isVisible = true
                                dialog.files.firstOrNull()?.let { file -> onPathSelected(file.absolutePath) }
                            },
                            onPickDocument = { onPathSelected ->
                                val dialog = java.awt.FileDialog(currentWindow, selectDocumentTitle, java.awt.FileDialog.LOAD)
                                dialog.isVisible = true
                                dialog.files.firstOrNull()?.let { file -> onPathSelected(file.absolutePath) }
                            },
                            onOpenFile = { path, _ ->
                                try {
                                    val cleanPath = path.removePrefix("file://")
                                    val originalFile = if (cleanPath.contains("/") || cleanPath.contains("\\")) {
                                        java.io.File(cleanPath)
                                    } else {
                                        java.io.File(DesktopAppStorage.mediaDirectory, cleanPath)
                                    }

                                    if (!originalFile.exists()) {
                                        SwingUtilities.invokeLater {
                                            JOptionPane.showMessageDialog(
                                                currentWindow,
                                                fileNotFoundMessage,
                                                fileNotFoundTitle,
                                                JOptionPane.WARNING_MESSAGE
                                            )
                                        }
                                    } else {
                                        java.awt.Desktop.getDesktop().open(originalFile)
                                    }
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                    // Tells why the file could not be opened.
                                    openFileErrorScope.launch {
                                        val failedMessage = getString(Res.string.desktop_open_file_failed, e.message.toString())
                                        val errorTitle = getString(Res.string.desktop_error)
                                        SwingUtilities.invokeLater {
                                            JOptionPane.showMessageDialog(
                                                currentWindow,
                                                failedMessage,
                                                errorTitle,
                                                JOptionPane.ERROR_MESSAGE
                                            )
                                        }
                                    }
                                }
                            },
                            onExportMarkdown = { export ->
                                Thread { handleExportMarkdown(currentWindow, export) }.start()
                            },
                            onExportPdf = { fileName, title, blocks ->
                                Thread { handleExportPdf(currentWindow, fileName, title, blocks) }.start()
                            },
                            onExportBackup = { choice ->
                                Thread { handleExportBackup(currentWindow, choice) }.start()
                            },
                            onExportMarkdownVault = { spaceIds ->
                                Thread { handleExportMarkdownVault(currentWindow, spaceIds) }.start()
                            },
                            onRequestBackupFolder = {
                                SwingUtilities.invokeLater {
                                    JOptionPane.showMessageDialog(
                                        currentWindow,
                                        backupOnlyOnAndroidMessage,
                                        backupOnlyOnAndroidTitle,
                                        JOptionPane.INFORMATION_MESSAGE
                                    )
                                }
                            }
                        )
                    }
                }

                PlainTextSecretWarningDialog()
                AppUpdatePromptDialog()
                SelfHostUpdateRequiredPrompt()
                DesktopToastHost()
            }
        }
    }
    }

    StickyNoteWindowBus.openNoteIds.forEach { stickyNoteId ->
        key(stickyNoteId) {
            val stickyNoteWindowState = rememberWindowState(width = 320.dp, height = 360.dp)

            Window(
                onCloseRequest = { StickyNoteWindowBus.close(stickyNoteId) },
                title = stringInAppLanguage(Res.string.desktop_sticky_note),
                state = stickyNoteWindowState,
                undecorated = useCustomWindowFrame,
                transparent = useCustomWindowFrame,
                icon = painterResource("app_icon.png"),
                onPreviewKeyEvent = { event -> handleInterfaceScaleShortcut(event, mainSettingsManager) }
            ) {
                key(appliedAppLanguageTag) {
                val stickyWindow = this.window as Frame
                val selectImageTitle = stringResource(Res.string.desktop_select_image)
                val selectDocumentTitle = stringResource(Res.string.desktop_select_document)
                val fileNotFoundMessage = stringResource(Res.string.desktop_file_not_found_message)
                val fileNotFoundTitle = stringResource(Res.string.desktop_file_not_found_title)
                val openFileErrorScope = rememberCoroutineScope()

                DesktopWindowTheme(stickyWindow, stickyNoteWindowState) {
                    EmberrWindowFrame(
                        windowState = stickyNoteWindowState,
                        isEnabled = useCustomWindowFrame,
                        windowTitle = stringResource(Res.string.desktop_sticky_note),
                        frameSize = WindowFrameSize.Compact,
                        autoHideTitleBar = autoHideTitleBar,
                        onCloseRequest = { StickyNoteWindowBus.close(stickyNoteId) }
                    ) {
                    val stickyNoteKind by produceState<NoteKind?>(initialValue = null, stickyNoteId) {
                        value = GlobalContext.get().get<NoteRepository>().getNoteById(stickyNoteId)?.kind ?: NoteKind.NOTE
                    }
                    val pickStickyImage: (onPathSelected: (String) -> Unit) -> Unit = { onPathSelected ->
                        val dialog = java.awt.FileDialog(stickyWindow, selectImageTitle, java.awt.FileDialog.LOAD)
                        dialog.showOnlyImages()
                        dialog.isVisible = true
                        dialog.files.firstOrNull()?.let { file -> onPathSelected(file.absolutePath) }
                    }
                    CompositionLocalProvider(LocalImagePicker provides pickStickyImage) {
                    when (stickyNoteKind) {
                        NoteKind.CANVAS -> CanvasScreen(noteId = stickyNoteId, isStickyNote = true)
                        NoteKind.NOTE, NoteKind.DATABASE, NoteKind.PERSON -> NoteScreen(
                            noteId = stickyNoteId,
                            isStickyNote = true,
                            showBackButton = false,
                            onNavigateBack = {},
                            onPickImage = pickStickyImage,
                            onPickDocument = { onPathSelected ->
                                val dialog = java.awt.FileDialog(stickyWindow, selectDocumentTitle, java.awt.FileDialog.LOAD)
                                dialog.isVisible = true
                                dialog.files.firstOrNull()?.let { file -> onPathSelected(file.absolutePath) }
                            },
                            onOpenFile = { path, _ ->
                                try {
                                    val cleanPath = path.removePrefix("file://")
                                    val originalFile = if (cleanPath.contains("/") || cleanPath.contains("\\")) {
                                        java.io.File(cleanPath)
                                    } else {
                                        java.io.File(DesktopAppStorage.mediaDirectory, cleanPath)
                                    }

                                    if (!originalFile.exists()) {
                                        SwingUtilities.invokeLater {
                                            JOptionPane.showMessageDialog(
                                                stickyWindow,
                                                fileNotFoundMessage,
                                                fileNotFoundTitle,
                                                JOptionPane.WARNING_MESSAGE
                                            )
                                        }
                                    } else {
                                        java.awt.Desktop.getDesktop().open(originalFile)
                                    }
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                    // Tells why the file could not be opened.
                                    openFileErrorScope.launch {
                                        val failedMessage = getString(Res.string.desktop_open_file_failed, e.message.toString())
                                        val errorTitle = getString(Res.string.desktop_error)
                                        SwingUtilities.invokeLater {
                                            JOptionPane.showMessageDialog(
                                                stickyWindow,
                                                failedMessage,
                                                errorTitle,
                                                JOptionPane.ERROR_MESSAGE
                                            )
                                        }
                                    }
                                }
                            },
                            onExportMarkdown = { export ->
                                Thread { handleExportMarkdown(stickyWindow, export) }.start()
                            },
                            onExportPdf = { fileName, title, blocks ->
                                Thread { handleExportPdf(stickyWindow, fileName, title, blocks) }.start()
                            }
                        )
                        null -> Unit
                    }
                    }
                    }
                }
                }
            }
        }
    }
}