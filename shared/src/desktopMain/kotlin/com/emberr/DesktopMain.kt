// Starts the desktop app: the main window, sticky note windows, the tray and the startup work.
package com.emberr

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import coil3.memory.MemoryCache
import coil3.network.ktor3.KtorNetworkFetcherFactory
import com.emberr.core.desktop.DesktopAppStorage
import com.emberr.core.desktop.DesktopSingleInstance
import com.emberr.core.desktop.UiThreadStallWatchdog
import com.emberr.core.desktop.dataside.DesktopDeviceServices
import com.emberr.core.desktop.eraseAppDataIfRequested
import com.emberr.core.desktop.filesToOpenFrom
import com.emberr.data.local.prefs.SyncConstants
import com.emberr.domain.textfile.defaultapp.addEmberrToWindowsOpenWithList
import com.emberr.domain.update.AppUpdateController
import com.emberr.domain.update.StagedUpdateStartResult
import com.emberr.domain.update.detectStagedUpdateInstallation
import com.emberr.presentation.desktop.SmoothShrinkImageDecoder
import com.emberr.domain.util.system.appVersionName
import com.emberr.domain.util.system.isWindowsDesktop
import com.emberr.domain.util.system.StartupLog
import com.emberr.domain.util.system.timeStartupStep
import com.emberr.presentation.desktop.DesktopRestartBus
import com.emberr.presentation.desktop.EmberrSystemTray
import com.emberr.presentation.desktop.TrayMenuAction
import com.emberr.presentation.desktop.dataside.DesktopDataSideSwitcher
import com.emberr.presentation.desktop.window.CustomWindowFrameSupport
import com.emberr.presentation.desktop.window.DesktopAppRelauncher
import com.emberr.presentation.desktop.window.MainWindow
import com.emberr.presentation.desktop.window.StickyNoteWindow
import com.emberr.presentation.markdownfile.page.OpenTextFiles
import com.emberr.presentation.shared.StickyNoteWindowBus
import com.emberr.presentation.shared.editor.ActiveEditorRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import com.emberr.domain.reminders.ReminderClickBus
import com.emberr.domain.util.language.applySavedAppLanguage
import com.emberr.domain.util.language.appliedAppLanguageTag
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.withContext
import org.koin.core.context.GlobalContext
import java.nio.file.Path
import emberr.shared.generated.resources.desktop_tray_close_window
import emberr.shared.generated.resources.desktop_tray_open_emberr
import emberr.shared.generated.resources.desktop_tray_quit
import org.jetbrains.compose.resources.stringResource
import emberr.shared.generated.resources.Res

private const val DESKTOP_IMAGE_CACHE_BYTES = 48L * 1024 * 1024
private const val MILLIS_TO_WAIT_FOR_FIRST_FRAME_BEFORE_STARTING_ANYWAY = 4000L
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

/** Runs the app's windows, tray and background work; the files it starts with open in tabs. */
private fun runEmberrDesktopApp(
    stagedUpdateCouldNotStart: Boolean,
    appDataFolderStartsEmpty: Boolean,
    launchArguments: List<String>,
    filesToOpen: List<Path>
) = application {

    val applicationScope = rememberCoroutineScope()
    val openTextFiles = remember { OpenTextFiles(applicationScope).apply { filesToOpen.forEach { file -> requestTab(file) } } }

    val restartApp: () -> Unit = {
        DesktopSingleInstance.releaseOwnership()
        DesktopAppRelauncher.startNewInstance(argumentsToLeaveOut = launchArguments)
        exitApplication()
    }

    val dataSideSwitcher = remember {
        StartupLog.step(
            "Emberr $appVersionName on ${System.getProperty("os.name")} ${System.getProperty("os.version")}, " +
                "Java ${System.getProperty("java.version")}, ${Runtime.getRuntime().availableProcessors()} processors, " +
                "process ${ProcessHandle.current().pid()}"
        )
        UiThreadStallWatchdog.watchForTheNextFewMinutes()
        val switcher = DesktopDataSideSwitcher(
            deviceServices = DesktopDeviceServices(DesktopAppStorage.emberrDirectory),
            openTextFiles = openTextFiles,
            applicationScope = applicationScope,
            appDataFolderStartsEmpty = appDataFolderStartsEmpty,
            restartApp = restartApp
        )
        timeStartupStep("Koin startup") { switcher.openAtStart() }
        applySavedAppLanguage()
        switcher
    }
    val dataSession = dataSideSwitcher.session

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

    // Prepares the open data for the first screen.
    LaunchedEffect(dataSession) { dataSession.backgroundWork.prepareData() }

    // Starts the reminders and syncs of the open data once the window is drawn.
    LaunchedEffect(dataSession, isBackgroundStartupAllowed) {
        if (isBackgroundStartupAllowed) dataSession.backgroundWork.startAfterFirstFrame()
    }

    // Lets Windows offer Emberr for .md and .txt files.
    LaunchedEffect(isBackgroundStartupAllowed) {
        if (!isBackgroundStartupAllowed || !isWindowsDesktop) return@LaunchedEffect
        withContext(Dispatchers.IO) { addEmberrToWindowsOpenWithList() }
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
        restartApp()
    }

    val mainSettingsManager = dataSession.settingsManager
    val usesCustomWindowFrame = remember {
        CustomWindowFrameSupport.isSupportedByDesktop &&
            mainSettingsManager.isCustomWindowFrameEnabled()
    }
    val autoHideTitleBar by mainSettingsManager.autoHideTitleBarFlow
        .collectAsState(initial = SyncConstants.DEFAULT_AUTO_HIDE_TITLE_BAR)

    if (isMainWindowOpen) {
        MainWindow(
            windowState = mainWindowState,
            dataSideSwitcher = dataSideSwitcher,
            openTextFiles = openTextFiles,
            usesCustomWindowFrame = usesCustomWindowFrame,
            autoHideTitleBar = autoHideTitleBar,
            fileOpenRequestCount = fileOpenRequestCount,
            onFirstFrameDrawn = { isBackgroundStartupAllowed = true },
            onCloseRequest = { isMainWindowOpen = false }
        )
    }

    StickyNoteWindowBus.openNoteIds.forEach { stickyNoteId ->
        key(stickyNoteId) {
            StickyNoteWindow(
                noteId = stickyNoteId,
                dataSideSwitcher = dataSideSwitcher,
                usesCustomWindowFrame = usesCustomWindowFrame,
                autoHideTitleBar = autoHideTitleBar
            )
        }
    }
}
