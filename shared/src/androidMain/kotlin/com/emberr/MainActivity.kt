// The Android app's single activity: it sets up the theme, the screens and what opening the app from outside does.
package com.emberr

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.documentfile.provider.DocumentFile
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import coil3.gif.AnimatedImageDecoder
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.crossfade
import com.emberr.domain.applock.AppLockManager
import com.emberr.domain.backup.manual.BackupContentChoice
import com.emberr.domain.model.PendingShare
import com.emberr.domain.util.eventbus.WidgetComposeRequest
import com.emberr.domain.util.eventbus.WidgetComposeRequestBus
import com.emberr.domain.util.eventbus.WidgetCalendarDateBus
import com.emberr.domain.util.eventbus.WidgetCalendarItemBus
import com.emberr.domain.util.eventbus.WidgetNavigationBus
import com.emberr.domain.util.eventbus.ShareEventBus
import com.emberr.presentation.applock.SystemUnlockPrompt
import com.emberr.presentation.applock.openAppLockScreen
import com.emberr.presentation.settings.data.importer.backupProblemText
import com.emberr.presentation.settings.sync.selfhost.SelfHostUpdateRequiredDialog
import com.emberr.presentation.share.pendingShareForSharedText
import com.emberr.presentation.share.removeBrowserHighlightLink
import com.emberr.presentation.shared.FirstContentRenderSignal
import com.emberr.presentation.shared.LaunchAnimationSignal
import com.emberr.presentation.shared.editor.ActiveEditorRegistry
import com.emberr.presentation.splash.playLogoZoomExit
import com.emberr.presentation.widget.calendar.refreshCalendarWidgets
import com.emberr.presentation.widget.calendaragenda.refreshCalendarAgendaWidgets
import com.emberr.presentation.widget.note.refreshNoteWidgets
import com.emberr.presentation.widget.notelist.refreshNoteListWidgets
import com.emberr.presentation.widget.noteshortcut.refreshNoteShortcutWidgets
import com.emberr.presentation.widget.notecard.refreshNoteCardWidgets
import com.emberr.presentation.widget.todaytasks.refreshTodayTasksWidgets
import com.emberr.presentation.widget.upcomingevents.refreshUpcomingEventsWidgets
import com.emberr.presentation.widget.tasks.refreshTaskWidgets
import com.emberr.presentation.widget.redrawAllWidgets
import com.emberr.presentation.widget.calendarDateUriScheme
import com.emberr.presentation.widget.calendarItemUriScheme
import com.emberr.presentation.widget.calendarItemShownDateExtra
import com.emberr.presentation.widget.widgetBirthdayPersonNoteIdExtra
import com.emberr.presentation.widget.widgetContinueDailyExtra
import com.emberr.presentation.widget.widgetDailyDateExtra
import com.emberr.presentation.widget.widgetDailyScreenExtra
import com.emberr.presentation.widget.widgetCalendarScreenExtra
import com.emberr.presentation.widget.widgetHomeScreenExtra
import com.emberr.presentation.widget.widgetNewEventExtra
import com.emberr.presentation.widget.widgetNewNoteExtra
import com.emberr.presentation.widget.widgetNewTaskExtra
import com.emberr.presentation.widget.widgetNoteIdExtra
import com.emberr.presentation.widget.widgetSpaceIdExtra
import com.emberr.presentation.widget.widgetTasksScreenExtra
import com.emberr.presentation.EmberrApp
import com.emberr.ui.theme.EmberrTheme
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.android.ext.android.inject
import java.io.File
import java.util.UUID
import android.text.format.DateFormat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.emberr.domain.media.LocalMediaGarbageCollector
import com.emberr.domain.media.LocalMediaGcTrigger
import com.emberr.domain.space.DeletedSpaceTrigger
import com.emberr.domain.sync.AutoSyncTrigger
import com.emberr.domain.sync.LanSyncRunner
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.merge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.emberr.domain.util.time.timeFormatPreferenceNamed
import com.emberr.domain.util.time.androidSystemFirstDayOfWeek
import com.emberr.domain.util.time.firstDayOfWeekPreferenceNamed
import com.emberr.ui.theme.FontSizePreference
import com.emberr.ui.theme.FontStylePreference
import com.emberr.ui.theme.ThemePreference
import com.emberr.ui.theme.collectColorThemeSettings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.util.export.generateAndSaveAndroidPdf
import com.emberr.domain.util.export.MarkdownExport
import com.emberr.domain.util.export.MarkdownZipWriter
import com.emberr.domain.util.export.MarkdownVaultExporter
import com.emberr.domain.util.export.MARKDOWN_VAULT_FILE_NAME
import com.emberr.domain.update.AndroidUpdateChecker
import com.emberr.presentation.navigation.Screen
import com.emberr.presentation.shared.LanguageChangeTransitionHost
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource
import kotlin.time.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.todayIn
import androidx.core.content.IntentCompat
import android.provider.OpenableColumns


private val updateCheckDelayAfterOpening = 30000L.milliseconds
private val lanSyncDelayAfterOpening = 2000L.milliseconds

class MainActivity : FragmentActivity() {

    private val pickImage = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? -> imagePickerCallback?.invoke(uri?.toString() ?: "") }

    private val pickDocument = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? -> documentPickerCallback?.invoke(uri?.toString() ?: "") }

    private var imagePickerCallback: ((String) -> Unit)? = null
    private var documentPickerCallback: ((String) -> Unit)? = null
    private var takePhotoCallback: ((String) -> Unit)? = null
    private var currentPhotoUri: Uri? = null
    private var systemUsesTwentyFourHourClock by mutableStateOf(false)
    private var systemFirstDayOfWeek by mutableStateOf(androidSystemFirstDayOfWeek())

    private val mediaStorageHelper: com.emberr.domain.util.media.MediaStorageHelper by inject()
    private val manualBackupExporter: com.emberr.domain.backup.manual.AndroidManualBackupExporter by inject()
    private val markdownVaultExporter: MarkdownVaultExporter by inject()

    private suspend fun markdownZipSavedMessage(missingAttachmentCount: Int?): String {
        if (missingAttachmentCount == null) return getString(R.string.message_file_save_failed)
        val missingNotice = MarkdownZipWriter.missingAttachmentsNotice(missingAttachmentCount)
        return if (missingNotice == null) getString(R.string.message_markdown_saved)
        else getString(R.string.message_markdown_saved_with_notice, missingNotice)
    }

    private val takePhoto = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && currentPhotoUri != null) {
            takePhotoCallback?.invoke(currentPhotoUri.toString())
        }
    }

    private val settingsViewModel: com.emberr.presentation.settings.SettingsViewModel by inject()
    private val activeSpaceStore: com.emberr.domain.space.ActiveSpaceStore by inject()
    private val updateChecker: AndroidUpdateChecker by inject()
    private val settingsManager: com.emberr.data.local.prefs.SettingsManager by inject()
    private val noteRepository: com.emberr.domain.repository.NoteRepository by inject()
    private val appLockManager: AppLockManager by inject()

    lateinit var systemUnlockPrompt: SystemUnlockPrompt
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        val splashShownAt = TimeSource.Monotonic.markNow()
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
        enableEdgeToEdge()
        systemUnlockPrompt = SystemUnlockPrompt(this)

        lifecycleScope.launch {
            appLockManager.isScreenSecurityOn.collect { isScreenSecurityOn -> hideContentInRecents(isScreenSecurityOn) }
        }

        lifecycleScope.launch {
            delay(updateCheckDelayAfterOpening)
            updateChecker.checkOnLaunchOnce()
        }

        lifecycleScope.launch {
            FirstContentRenderSignal.awaitFirstContentOrTimeout()
            if (settingsManager.isDailyNotesEnabled()) loadTodaysDailyNoteIntoMemory()
        }

        val opensOnDaily = settingsManager.isDailyNotesEnabled() && !settingsManager.isStartOnHomeEnabled()
        val isReopenedFromRecents = (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0
        val startScreenRoute = if (opensOnDaily) Screen.Daily.route else Screen.Home.route
        val routeForThisLaunch = if (isReopenedFromRecents) startScreenRoute else consumeWidgetRoute(intent) ?: startScreenRoute

        val opensOnDailyOrHome = routeForThisLaunch.startsWith(Screen.Daily.createRoute()) ||
                routeForThisLaunch == Screen.Home.route
        splashScreen.setKeepOnScreenCondition { !EmberrApplication.isReady }
        splashScreen.setOnExitAnimationListener { splashScreenViewProvider ->
            lifecycleScope.launch {
                if (opensOnDailyOrHome) {
                    val timeLeftToWait = FirstContentRenderSignal.longestWaitForFirstContent - splashShownAt.elapsedNow()
                    FirstContentRenderSignal.awaitFirstContentOrTimeout(longestWait = timeLeftToWait)
                }
                playLogoZoomExit(splashScreenViewProvider, onFinished = LaunchAnimationSignal::reportLaunchAnimationFinished)
            }
        }

        if (!isReopenedFromRecents) handleIntent(intent)

        val lanSyncRunner: LanSyncRunner by inject()

        var hasResumedBefore = false
        var pendingLanSyncStart: Job? = null
        systemUsesTwentyFourHourClock = DateFormat.is24HourFormat(this)

        lifecycle.addObserver(LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    appLockManager.onAppReturned()
                    if (appLockManager.isLocked.value) openAppLockScreen()
                    systemUsesTwentyFourHourClock = DateFormat.is24HourFormat(this@MainActivity)
                    systemFirstDayOfWeek = androidSystemFirstDayOfWeek()
                    val waitBeforeLanSync = if (hasResumedBefore) Duration.ZERO else lanSyncDelayAfterOpening
                    hasResumedBefore = true
                    pendingLanSyncStart = lifecycleScope.launch {
                        delay(waitBeforeLanSync)
                        lanSyncRunner.triggerAutoSync()
                        lanSyncRunner.startForegroundWatchdog()
                    }
                }
                Lifecycle.Event.ON_PAUSE -> {
                    pendingLanSyncStart?.cancel()
                    lanSyncRunner.stopForegroundWatchdog()
                    lifecycleScope.launch(Dispatchers.Default) {
                        ActiveEditorRegistry.flushAllPending()
                        lanSyncRunner.syncBeforeLeaving()
                        refreshNoteWidgets(this@MainActivity)
                        refreshTaskWidgets(this@MainActivity)
                        refreshNoteListWidgets(this@MainActivity)
                        refreshNoteShortcutWidgets(this@MainActivity)
                        refreshNoteCardWidgets(this@MainActivity)
                        refreshTodayTasksWidgets(this@MainActivity)
                        refreshCalendarWidgets(this@MainActivity)
                        refreshCalendarAgendaWidgets(this@MainActivity)
                        refreshUpcomingEventsWidgets(this@MainActivity)
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    if (!systemUnlockPrompt.isShowing) appLockManager.onAppLeft()
                }
                else -> {}
            }
        })

        @OptIn(FlowPreview::class)
        lifecycleScope.launch {
            AutoSyncTrigger.syncRequests
                .debounce(1500L.milliseconds)
                .collect {
                    lanSyncRunner.triggerFastSync()
                }
        }

        lifecycleScope.launch {
            DeletedSpaceTrigger.deletedSpaceIds.collect {
                refreshNoteListWidgets(this@MainActivity)
            }
        }

        @OptIn(FlowPreview::class)
        lifecycleScope.launch {
            merge(
                settingsViewModel.colorThemePreference.drop(1),
                settingsViewModel.themedTextAndIcons.drop(1),
                settingsViewModel.colorThemeStrength.drop(1)
            ).debounce(500L.milliseconds).collect {
                redrawAllWidgets(this@MainActivity)
            }
        }

        val localMediaGarbageCollector: LocalMediaGarbageCollector by inject()
        @OptIn(FlowPreview::class)
        lifecycleScope.launch {
            LocalMediaGcTrigger.cleanupRequests
                .debounce(2000L.milliseconds)
                .collect {
                    localMediaGarbageCollector.deleteExpiredTempFiles()
                }
        }

        setContent {
            setSingletonImageLoaderFactory { context ->
                ImageLoader.Builder(context)
                    .components {
                        add(KtorNetworkFetcherFactory(HttpClient(OkHttp)))
                        add(AnimatedImageDecoder.Factory())
                    }
                    .crossfade(true)
                    .build()
            }

            val fontSizePreferenceName by settingsViewModel.fontSizePreference.collectAsState()
            val fontSizePreference = runCatching { FontSizePreference.valueOf(fontSizePreferenceName) }
                .getOrDefault(FontSizePreference.DEFAULT)

            val fontStylePreferenceName by settingsViewModel.fontStylePreference.collectAsState()
            val fontStylePreference = runCatching { FontStylePreference.valueOf(fontStylePreferenceName) }
                .getOrDefault(FontStylePreference.POPPINS)

            val timeFormatPreferenceName by settingsViewModel.timeFormatPreference.collectAsState()
            val usesTwentyFourHourClock = timeFormatPreferenceNamed(timeFormatPreferenceName)
                .usesTwentyFourHourClock(systemUsesTwentyFourHourClock)

            val firstDayOfWeekPreferenceName by settingsViewModel.firstDayOfWeekPreference.collectAsState()
            val firstDayOfWeek = firstDayOfWeekPreferenceNamed(firstDayOfWeekPreferenceName)
                .firstDayOfWeek(systemFirstDayOfWeek)

            val automaticLinksEnabled by settingsViewModel.automaticLinksEnabled.collectAsState()
            val enabledPlugins by settingsViewModel.enabledPlugins.collectAsState()

            val themePreferenceName by settingsViewModel.themePreference.collectAsState()
            val themePreference = runCatching { ThemePreference.valueOf(themePreferenceName) }
                .getOrDefault(ThemePreference.SYSTEM)
            val darkTheme = when (themePreference) {
                ThemePreference.LIGHT -> false
                ThemePreference.DARK -> true
                ThemePreference.SYSTEM -> isSystemInDarkTheme()
            }

            val colorThemeSettings = settingsManager.collectColorThemeSettings()
            val interfaceScalePercent by settingsViewModel.interfaceScalePercent.collectAsState()

            EmberrTheme(
                darkTheme = darkTheme,
                fontSizePreference = fontSizePreference,
                fontStylePreference = fontStylePreference,
                colorThemeSettings = colorThemeSettings,
                usesTwentyFourHourClock = usesTwentyFourHourClock,
                firstDayOfWeek = firstDayOfWeek,
                automaticLinksEnabled = automaticLinksEnabled,
                enabledPlugins = enabledPlugins,
                interfaceScalePercent = interfaceScalePercent
            ) {
                Surface(color = Color.Transparent, modifier = Modifier.fillMaxSize()) {
                    val context = LocalContext.current

                    val backupFolderPickerLauncher = rememberLauncherForActivityResult(
                        ActivityResultContracts.OpenDocumentTree()
                    ) { uri ->
                        uri?.let {
                            try {
                                // Take persistable permission so the background worker can use it forever
                                val takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                                context.contentResolver.takePersistableUriPermission(it, takeFlags)

                                // Save the URI and turn on the toggle in the ViewModel
                                settingsViewModel.setBackupDirectory(it.toString())
                                settingsViewModel.setAutoBackupEnabled(true)

                                Toast.makeText(context, getString(R.string.message_backup_folder_linked), Toast.LENGTH_SHORT).show()
                            } catch (_: Exception) {
                                Toast.makeText(context, getString(R.string.message_backup_folder_link_failed), Toast.LENGTH_SHORT).show()
                            }
                        }
                    }

                    // State to hold payloads while the OS file picker is open
                    var pendingMarkdownExport by remember { mutableStateOf<MarkdownExport?>(null) }
                    var pendingPdfTitle by remember { mutableStateOf("") }
                    var pendingPdfBlocks by remember { mutableStateOf(emptyList<NoteBlock>()) }
                    var pendingExportSpaceIds by rememberSaveable { mutableStateOf(emptyList<String>()) }
                    var pendingExportIncludesDailyNotes by rememberSaveable { mutableStateOf(true) }
                    var pendingExportIncludesCalendar by rememberSaveable { mutableStateOf(true) }
                    var pendingVaultSpaceIds by rememberSaveable { mutableStateOf(emptyList<String>()) }

                    // Markdown Saver
                    val exportMarkdownLauncher = rememberLauncherForActivityResult(
                        ActivityResultContracts.CreateDocument("text/markdown")
                    ) { uri ->
                        uri?.let {
                            try {
                                context.contentResolver.openOutputStream(it)?.use { stream ->
                                    stream.write(pendingMarkdownExport?.markdown.orEmpty().toByteArray())
                                }
                                Toast.makeText(context, getString(R.string.message_markdown_saved), Toast.LENGTH_SHORT).show()
                            } catch (_: Exception) {
                                Toast.makeText(context, getString(R.string.message_file_save_failed), Toast.LENGTH_SHORT).show()
                            }
                        }
                    }

                    val exportMarkdownZipLauncher = rememberLauncherForActivityResult(
                        ActivityResultContracts.CreateDocument("application/zip")
                    ) { uri ->
                        val export = pendingMarkdownExport
                        if (uri != null && export != null) {
                            lifecycleScope.launch(Dispatchers.IO) {
                                val message = try {
                                    val missingAttachmentCount = context.contentResolver.openOutputStream(uri)?.use { stream ->
                                        MarkdownZipWriter.write(export, stream) { storedFileName ->
                                            File(mediaStorageHelper.getAbsoluteMediaPath(storedFileName))
                                        }
                                    }
                                    markdownZipSavedMessage(missingAttachmentCount)
                                } catch (_: Exception) {
                                    getString(R.string.message_file_save_failed)
                                }
                                withContext(Dispatchers.Main) {
                                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }

                    // PDF Saver
                    val exportPdfLauncher = rememberLauncherForActivityResult(
                        ActivityResultContracts.CreateDocument("application/pdf")
                    ) { uri ->
                        uri?.let { generateAndSaveAndroidPdf(context, it, pendingPdfTitle, pendingPdfBlocks, mediaStorageHelper) }
                    }

                    val exportMarkdownVaultLauncher = rememberLauncherForActivityResult(
                        ActivityResultContracts.CreateDocument("application/zip")
                    ) { uri ->
                        val spaceIds = pendingVaultSpaceIds.toSet()
                        if (uri != null && spaceIds.isNotEmpty()) {
                            lifecycleScope.launch(Dispatchers.IO) {
                                val message = try {
                                    val vault = markdownVaultExporter.build(spaceIds)
                                    val missingAttachmentCount = context.contentResolver.openOutputStream(uri)?.use { stream ->
                                        MarkdownZipWriter.writeVault(vault, stream) { storedFileName ->
                                            File(mediaStorageHelper.getAbsoluteMediaPath(storedFileName))
                                        }
                                    }
                                    markdownZipSavedMessage(missingAttachmentCount)
                                } catch (_: Exception) {
                                    getString(R.string.message_file_save_failed)
                                }
                                withContext(Dispatchers.Main) {
                                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }

                    val exportBackupLauncher = rememberLauncherForActivityResult(
                        ActivityResultContracts.CreateDocument("application/zip")
                    ) { uri ->
                        uri?.let { destinationUri ->
                            val choice = BackupContentChoice(
                                spaceIds = pendingExportSpaceIds.toSet(),
                                includesDailyNotes = pendingExportIncludesDailyNotes,
                                includesCalendar = pendingExportIncludesCalendar
                            )
                            // Writes the backup off the main thread and deletes the empty picked file if writing fails
                            lifecycleScope.launch(Dispatchers.IO) {
                                try {
                                    manualBackupExporter.exportToZip(destinationUri, choice)

                                    withContext(Dispatchers.Main) {
                                        Toast.makeText(context, getString(R.string.message_backup_saved), Toast.LENGTH_SHORT).show()
                                    }
                                } catch (e: Exception) {
                                    DocumentFile.fromSingleUri(context, destinationUri)?.delete()
                                    withContext(Dispatchers.Main) {
                                        Toast.makeText(context, getString(R.string.message_export_failed, backupProblemText(e)), Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        }
                    }

                    LanguageChangeTransitionHost(languageTag = LocalConfiguration.current.locales[0].toLanguageTag()) {
                        EmberrApp(
                            startRoute = routeForThisLaunch,
                            onExitApp = { finish() },
                            onPickImage = { callback ->
                                imagePickerCallback = callback
                                pickImage.launch("image/*")
                            },
                            onTakePhoto = { callback ->
                                takePhotoCallback = callback

                                val photoFile = java.io.File(this@MainActivity.filesDir, "camera_${UUID.randomUUID()}.jpg")
                                if (!photoFile.exists()) {
                                    photoFile.createNewFile()
                                }

                                currentPhotoUri = androidx.core.content.FileProvider.getUriForFile(
                                    this@MainActivity,
                                    "${applicationContext.packageName}.fileprovider",
                                    photoFile
                                )
                                takePhoto.launch(currentPhotoUri!!)
                            },
                            onPickDocument = { callback ->
                                documentPickerCallback = callback
                                pickDocument.launch("*/*")
                            },
                            onOpenFile = { filePath, mimeType ->
                                try {
                                    // Use our smart helper to perfectly locate the file!
                                    val absolutePath = mediaStorageHelper.getAbsoluteMediaPath(filePath)
                                    val file = java.io.File(absolutePath)

                                    if (!file.exists()) {
                                        Toast.makeText(this@MainActivity, getString(R.string.message_file_no_longer_available), Toast.LENGTH_LONG).show()
                                    } else {
                                        val uri = androidx.core.content.FileProvider.getUriForFile(
                                            this@MainActivity,
                                            "${applicationContext.packageName}.fileprovider",
                                            file
                                        )

                                        var finalMimeType = mimeType
                                        if (finalMimeType == "*/*" || finalMimeType.isBlank()) {
                                            val extension = file.extension.lowercase()
                                            finalMimeType = android.webkit.MimeTypeMap.getSingleton()
                                                .getMimeTypeFromExtension(extension) ?: "*/*"
                                        }

                                        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                                            setDataAndType(uri, finalMimeType)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        startActivity(viewIntent)
                                    }
                                } catch (e: ActivityNotFoundException) {
                                    Toast.makeText(this@MainActivity, getString(R.string.message_no_app_for_document), Toast.LENGTH_LONG).show()
                                } catch (e: Exception) {
                                    Toast.makeText(this@MainActivity, getString(R.string.message_failed_to_open_file, e.message), Toast.LENGTH_LONG).show()
                                }
                            },
                            onExportMarkdown = { export ->
                                pendingMarkdownExport = export
                                if (export.isZip) exportMarkdownZipLauncher.launch(export.fileName)
                                else exportMarkdownLauncher.launch(export.fileName)
                            },
                            onExportPdf = { fileName, title, blocks ->
                                pendingPdfTitle = title
                                pendingPdfBlocks = blocks
                                exportPdfLauncher.launch(fileName)
                            },
                            onExportBackup = { choice ->
                                pendingExportSpaceIds = choice.spaceIds.toList()
                                pendingExportIncludesDailyNotes = choice.includesDailyNotes
                                pendingExportIncludesCalendar = choice.includesCalendar
                                val fileName = "EmberrBackup_${System.currentTimeMillis()}.emberr"
                                exportBackupLauncher.launch(fileName)
                            },
                            onExportMarkdownVault = { spaceIds ->
                                pendingVaultSpaceIds = spaceIds.toList()
                                exportMarkdownVaultLauncher.launch(MARKDOWN_VAULT_FILE_NAME)
                            },
                            onRequestBackupFolder = {
                                backupFolderPickerLauncher.launch(null)
                            }
                        )
                    }

                    SelfHostUpdateRequiredDialog(onUpdateClick = updateChecker::openReleasePage)

                    val isAppLocked by appLockManager.isLocked.collectAsState()
                    if (isAppLocked) {
                        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
                    }
                }
            }
        }
    }

    private suspend fun loadTodaysDailyNoteIntoMemory() {
        val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
        val datesDailyScreenReadsOnOpen = listOf(
            "global_pinned",
            today.toString(),
            today.minus(1, DateTimeUnit.DAY).toString()
        )
        try {
            datesDailyScreenReadsOnOpen.forEach { dateString -> noteRepository.getDailyNote(dateString) }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        appLockManager.onReturnedFromEmberrPicker()
        super.onActivityResult(requestCode, resultCode, data)
    }

    private fun hideContentInRecents(hide: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            setRecentsScreenshotEnabled(!hide)
        } else if (hide) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        consumeWidgetRoute(intent)?.let { route -> WidgetNavigationBus.requestRoute(route) }
        handleIntent(intent)
    }

    private fun takeWidgetSpaceId(intent: Intent): String? {
        val pinnedSpaceId = intent.getStringExtra(widgetSpaceIdExtra)?.takeIf { it.isNotBlank() }
        intent.removeExtra(widgetSpaceIdExtra)
        return pinnedSpaceId
    }

    private fun consumeWidgetRoute(intent: Intent?): String? {
        intent ?: return null

        val noteId = intent.getStringExtra(widgetNoteIdExtra)?.takeIf { it.isNotBlank() }
        if (noteId != null) {
            intent.removeExtra(widgetNoteIdExtra)
            return Screen.Note.createRoute(noteId)
        }

        val widgetSpaceId = takeWidgetSpaceId(intent)

        if (intent.getBooleanExtra(widgetTasksScreenExtra, false)) {
            intent.removeExtra(widgetTasksScreenExtra)
            if (intent.getBooleanExtra(widgetNewTaskExtra, false)) {
                intent.removeExtra(widgetNewTaskExtra)
                WidgetComposeRequestBus.request(WidgetComposeRequest.NEW_TASK)
            }
            return Screen.Reminders.route
        }

        val calendarItemId = intent.data
            ?.takeIf { uri -> uri.scheme == calendarItemUriScheme }
            ?.lastPathSegment
            ?.takeIf { it.isNotBlank() }

        if (calendarItemId != null) {
            val birthdayPersonNoteId = intent.getStringExtra(widgetBirthdayPersonNoteIdExtra)?.takeIf { it.isNotBlank() }
            intent.removeExtra(widgetBirthdayPersonNoteIdExtra)
            val shownDateString = intent.getStringExtra(calendarItemShownDateExtra)?.takeIf { it.isNotBlank() }
            intent.removeExtra(calendarItemShownDateExtra)
            WidgetCalendarItemBus.requestItem(calendarItemId, shownDateString = shownDateString, birthdayPersonNoteId = birthdayPersonNoteId)
            intent.data = null
            return Screen.Calendar.route
        }

        val calendarDate = intent.data
            ?.takeIf { uri -> uri.scheme == calendarDateUriScheme }
            ?.lastPathSegment
            ?.takeIf { it.isNotBlank() }

        if (calendarDate != null) {
            WidgetCalendarDateBus.requestDate(calendarDate)
            intent.data = null
            return Screen.Calendar.route
        }

        if (intent.getBooleanExtra(widgetCalendarScreenExtra, false)) {
            intent.removeExtra(widgetCalendarScreenExtra)
            if (intent.getBooleanExtra(widgetNewEventExtra, false)) {
                intent.removeExtra(widgetNewEventExtra)
                WidgetComposeRequestBus.request(WidgetComposeRequest.NEW_EVENT)
            }
            return Screen.Calendar.route
        }

        if (intent.getBooleanExtra(widgetDailyScreenExtra, false)) {
            intent.removeExtra(widgetDailyScreenExtra)
            val requestedDateString = intent.getStringExtra(widgetDailyDateExtra)
            intent.removeExtra(widgetDailyDateExtra)
            val continuesTodaysDaily = intent.getBooleanExtra(widgetContinueDailyExtra, false)
            intent.removeExtra(widgetContinueDailyExtra)
            if (continuesTodaysDaily) {
                WidgetComposeRequestBus.request(WidgetComposeRequest.CONTINUE_DAILY)
                val todayString = Clock.System.todayIn(TimeZone.currentSystemDefault()).toString()
                return Screen.Daily.createRoute(todayString)
            }
            return Screen.Daily.createRoute(requestedDateString)
        }

        if (intent.getBooleanExtra(widgetHomeScreenExtra, false)) {
            intent.removeExtra(widgetHomeScreenExtra)
            widgetSpaceId?.let { spaceId -> runCatching { activeSpaceStore.setActiveSpace(spaceId) } }
            if (intent.getBooleanExtra(widgetNewNoteExtra, false)) {
                intent.removeExtra(widgetNewNoteExtra)
                WidgetComposeRequestBus.request(WidgetComposeRequest.NEW_NOTE)
            }
            return Screen.Home.route
        }

        return null
    }

    private fun handleIntent(intent: Intent?) {
        intent ?: return

        when (intent.action) {
            Intent.ACTION_SEND -> handleSingleShare(intent)
            Intent.ACTION_SEND_MULTIPLE -> handleMultipleShare(intent)
        }
    }

    private fun handleSingleShare(intent: Intent) {
        when {
            intent.type == "text/plain" -> {
                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)?.let(::removeBrowserHighlightLink)?.trim()
                if (!sharedText.isNullOrEmpty()) {
                    ShareEventBus.postPendingShare(pendingShareForSharedText(sharedText))
                }
            }
            else -> {
                val uri = extractSingleUri(intent) ?: return
                val mimeType = resolveMimeType(uri, intent.type)
                if (mimeType.startsWith("image/")) {
                    ShareEventBus.postPendingShare(PendingShare.Image(uri.toString()))
                } else {
                    val fileName = queryDisplayName(uri) ?: "Shared file"
                    ShareEventBus.postPendingShare(PendingShare.Document(uri.toString(), mimeType, fileName))
                }
            }
        }
    }

    private fun handleMultipleShare(intent: Intent) {
        val uris = extractMultipleUris(intent)
        if (uris.isEmpty()) return

        val items: List<PendingShare> = uris.map { uri ->
            val mimeType = resolveMimeType(uri, intent.type)
            if (mimeType.startsWith("image/")) {
                PendingShare.Image(uri.toString())
            } else {
                val fileName = queryDisplayName(uri) ?: "Shared file"
                PendingShare.Document(uri.toString(), mimeType, fileName)
            }
        }

        ShareEventBus.postPendingShare(PendingShare.Multiple(items))
    }

    private fun extractSingleUri(intent: Intent): Uri? {
        IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.let { return it }
        return intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
    }

    private fun extractMultipleUris(intent: Intent): List<Uri> {
        val streamUris = IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
        if (streamUris.isNotEmpty()) return streamUris

        val clipData = intent.clipData ?: return emptyList()
        return (0 until clipData.itemCount).mapNotNull { index -> clipData.getItemAt(index)?.uri }
    }

    private fun resolveMimeType(uri: Uri, fallback: String?): String {
        return try {
            contentResolver.getType(uri) ?: fallback ?: "*/*"
        } catch (e: Exception) {
            e.printStackTrace()
            fallback ?: "*/*"
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0 && cursor.moveToFirst()) cursor.getString(nameIndex) else null
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
