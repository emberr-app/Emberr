// Sets up the whole app: phone navigation, bottom bar, search, and the desktop main window.
package com.emberr.presentation

import androidx.compose.animation.*
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.voice_default_task_text
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.emberr.domain.backup.manual.BackupContentChoice
import com.emberr.domain.util.eventbus.AiEventBus
import com.emberr.domain.util.eventbus.WidgetCalendarItemBus
import com.emberr.domain.util.system.appVersionName
import com.emberr.domain.util.system.isDebugBuild
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.daily.DailyScreen
import com.emberr.presentation.navigation.Screen
import com.emberr.presentation.notetabs.LeaveClosedNoteOnBack
import com.emberr.presentation.notetabs.NoteTabPictures
import com.emberr.presentation.notetabs.NoteTabZoom
import com.emberr.presentation.notetabs.NoteTabsScreen
import com.emberr.presentation.notetabs.NoteTabsViewModel
import com.emberr.presentation.notetabs.OpeningNotePicture
import com.emberr.presentation.notetabs.RememberNoteAsTab
import com.emberr.presentation.notetabs.RememberZoomedNote
import com.emberr.presentation.notetabs.canBePictured
import com.emberr.presentation.notetabs.leavesRoomForZoomingNote
import com.emberr.presentation.notetabs.standsStillWhileZooming
import com.emberr.presentation.notetabs.prepareNoteTabZoom
import com.emberr.presentation.shared.editor.ActiveEditorRegistry
import com.emberr.presentation.notetabs.zoomsOutOfTabCard
import com.emberr.presentation.settings.home.SettingsSection
import com.emberr.presentation.settings.home.settingsSectionNamed
import com.emberr.presentation.onboarding.OnboardingScreen
import com.emberr.presentation.shared.TopBarFadeStyle
import com.emberr.presentation.shared.components.input.KmpBackHandler
import com.emberr.presentation.shared.components.visuals.LocalEmberrBlurSource
import com.emberr.presentation.shared.components.visuals.isBlurFallbackForced
import com.emberr.presentation.shared.components.layout.rememberShrinkOnScrollState
import com.emberr.presentation.trash.TrashScreen
import com.emberr.presentation.inbox.InboxScreen
import com.emberr.domain.inbox.InboxSyncStatus
import com.emberr.presentation.people.ContactImportResultToasts
import com.emberr.presentation.people.PeopleScreen
import com.emberr.presentation.people.PersonView
import com.emberr.presentation.properties.PropertiesScreen
import dev.chrisbanes.haze.HazeState
import com.emberr.presentation.splash.LoadingScreen
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.util.export.MarkdownExport
import com.emberr.domain.repository.NoteRepository
import com.emberr.data.local.room.entity.NoteKind
import com.emberr.presentation.shared.canvas.CanvasScreen
import com.emberr.presentation.shared.canvas.CanvasToolPillHost
import com.emberr.domain.util.system.AppPermission
import com.emberr.domain.util.system.rememberAppPermissionCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import com.emberr.presentation.voice.VoiceTaskDialog
import com.emberr.presentation.voice.VoiceTaskViewModel
import com.emberr.presentation.search.SearchResultsList
import com.emberr.presentation.search.SearchViewModel
import com.emberr.presentation.share.ShareReceiverSheet
import com.emberr.presentation.share.ShareViewModel
import com.emberr.presentation.whatsnew.EmberrUpdatePeek
import com.emberr.presentation.whatsnew.WhatsNewScreen
import dev.chrisbanes.haze.hazeSource
import kotlin.time.Duration.Companion.milliseconds

private val DESKTOP_SIDEBAR_WIDTH = 340.dp
private const val ONBOARDING_OVERLAY_FADE_MILLIS = 650
private const val ONBOARDING_SWAP_FADE_OUT_MILLIS = 300
private const val ONBOARDING_SWAP_FADE_IN_MILLIS = 380
private const val TAB_SWITCH_FADE_MILLIS = 250
private const val NOTE_SAVE_WAIT_MILLIS = 300L
private val TAB_ROUTES = setOf(Screen.Daily.route, Screen.Home.route, Screen.NoteTabs.route)

private const val FULL_SCREEN_OVERLAY_BLUR_Z_INDEX = 2f
private val SEARCH_BAR_RESERVED_HEIGHT = EXPANDED_BOTTOM_BAR_PILL_HEIGHT + BOTTOM_BAR_BOTTOM_PADDING + 6.dp

private val ABOUT_SUB_SCREEN_ROUTES = setOf(Screen.OpenSourceLicenses.route, Screen.ThirdPartyServices.route)
private val SETTINGS_SUB_SCREEN_ROUTES = setOf(
    Screen.SelfHostSetup.route,
    Screen.EmberrCloud.route,
    Screen.About.route,
    Screen.WhatsNew.route,
    Screen.ImportNotes.route,
    Screen.KeyboardToolbarSettings.route,
    Screen.ColorThemeSettings.route
)
private val SETTINGS_PAGE_AND_SUB_SCREEN_ROUTES = SETTINGS_SUB_SCREEN_ROUTES + Screen.SettingsPage.route

val LocalImageOverlay = staticCompositionLocalOf<(((@Composable () -> Unit)?) -> Unit)?> { null }
val LocalCanvasFullScreenOverlay = staticCompositionLocalOf<(((@Composable () -> Unit)?) -> Unit)?> { null }

val LocalImagePicker = staticCompositionLocalOf<(onPathSelected: (String) -> Unit) -> Unit> { {} }
val LocalPhotoTaker = staticCompositionLocalOf<(onPathSelected: (String) -> Unit) -> Unit> { {} }
val LocalDocumentPicker = staticCompositionLocalOf<(onPathSelected: (String) -> Unit) -> Unit> { {} }
val LocalFileOpener = staticCompositionLocalOf<(filePath: String, mimeType: String) -> Unit> { { _, _ -> } }
val LocalNoteOpener = staticCompositionLocalOf<((noteId: String) -> Unit)?> { null }

/** Shows the whole app: the desktop main window, or the phone's screens with the bottom bar and the sheets above them. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalSharedTransitionApi::class)
@Composable
fun EmberrApp(
    startRoute: String,
    HomeViewModel: com.emberr.presentation.home.HomeViewModel = koinViewModel(),
    onPickImage: (onPathSelected: (String) -> Unit) -> Unit = {},
    onPickDocument: (onPathSelected: (String) -> Unit) -> Unit = {},
    onOpenFile: (filePath: String, mimeType: String) -> Unit = { _, _ -> },
    onTakePhoto: (onPathSelected: (String) -> Unit) -> Unit = {},
    onExportMarkdown: (MarkdownExport) -> Unit = {},
    onExportBackup: (choice: BackupContentChoice) -> Unit = {},
    onExportMarkdownVault: (spaceIds: Set<String>) -> Unit = {},
    onRequestBackupFolder: () -> Unit,
    onExportPdf: (fileName: String, title: String, blocks: List<NoteBlock>) -> Unit = { _, _, _ -> },
    onExitApp: () -> Unit = {}
) {

    val navController = rememberNavController()
    val homeGridState = remember { LazyStaggeredGridState() }
    val noteRepository: NoteRepository = koinInject()
    val settingsManager = koinInject<com.emberr.data.local.prefs.SettingsManager>()
    val isUpdatePeekDue = rememberSaveable { claimUpdatePeekForThisLaunch(settingsManager) }
    val isDailyNotesEnabled by settingsManager.dailyNotesEnabledFlow.collectAsState(
        initial = settingsManager.isDailyNotesEnabled()
    )

    ContactImportResultToasts()

    // Follows the setting that shows plain fades instead of blur
    LaunchedEffect(settingsManager) {
        settingsManager.topBarFadeStyleFlow.collect { styleName ->
            isBlurFallbackForced.value = styleName == TopBarFadeStyle.FALLBACK.name
        }
    }

    // Opens the screen asked for by a widget or a notification
    LaunchedEffect(Unit) {
        com.emberr.domain.util.eventbus.WidgetNavigationBus.requestedRoutes.collect { requestedRoute ->
            com.emberr.domain.util.eventbus.WidgetNavigationBus.consumeRequestedRoute()
            try {
                val openEntry = navController.currentBackStackEntry
                val openRoutePattern = openEntry?.destination?.route
                val isAlreadyOpen = if (openRoutePattern == Screen.Note.route) {
                    requestedRoute == Screen.Note.createRoute(
                        openEntry.savedStateHandle.get<String>("noteId").orEmpty()
                    )
                } else {
                    openRoutePattern == requestedRoute
                }

                val isDailyRoute = requestedRoute.startsWith(Screen.Daily.createRoute())

                if (isDailyRoute && settingsManager.isDailyNotesEnabled()) {
                    navController.navigate(requestedRoute) {
                        popUpTo(navController.graph.id) { inclusive = true }
                        launchSingleTop = true
                    }
                } else if (!isAlreadyOpen) {
                    navController.navigate(requestedRoute) {
                        popUpTo(navController.graph.startDestinationId)
                        launchSingleTop = true
                    }
                }
            } catch (cause: Exception) {
                cause.printStackTrace()
            }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val voiceTaskViewModel: VoiceTaskViewModel = koinViewModel()
    val voiceTaskSessionState by voiceTaskViewModel.sessionState.collectAsState()
    val defaultVoiceTaskText = stringResource(Res.string.voice_default_task_text)
    // Gives voice tasks their default text in the current language
    LaunchedEffect(defaultVoiceTaskText) { voiceTaskViewModel.setDefaultTaskText(defaultVoiceTaskText) }
    var isVoiceTaskDialogOpen by rememberSaveable { mutableStateOf(false) }

    val hazeState = remember { HazeState() }
    val density = LocalDensity.current

    val micPermissionCoordinator = rememberAppPermissionCoordinator()
    val hasMicPermission = micPermissionCoordinator.isGranted(AppPermission.Microphone)
    var isMicPermissionPending by remember { mutableStateOf(false) }

    // Starts listening once the microphone permission that was asked for is given
    LaunchedEffect(hasMicPermission) {
        if (isMicPermissionPending && hasMicPermission) {
            isMicPermissionPending = false
            voiceTaskViewModel.startListening()
        }
    }

    val requestMicPermission: () -> Unit = {
        if (hasMicPermission) {
            voiceTaskViewModel.startListening()
        } else {
            isMicPermissionPending = true
            micPermissionCoordinator.request(AppPermission.Microphone)
        }
    }

    var activeTab by remember {
        val opensOnDaily = isDailyNotesEnabled && !settingsManager.isStartOnHomeEnabled()
        mutableStateOf(if (opensOnDaily) Screen.Daily.route else Screen.Home.route)
    }
    val bottomBarShrinkState = rememberShrinkOnScrollState()

    // Phone search: the bottom bar turns into the search field, and results cover the screen once there is a query
    val searchViewModel: SearchViewModel = koinViewModel()
    val searchQuery by searchViewModel.query.collectAsState()
    val searchResults by searchViewModel.results.collectAsState()
    val calendarItemSearchResults by searchViewModel.calendarItemResults.collectAsState()
    val personSearchResults by searchViewModel.personResults.collectAsState()
    var openedPersonNoteId by remember { mutableStateOf<String?>(null) }
    val openHomeAsOnlyScreen: () -> Unit = {
        navController.navigate(Screen.Home.route) {
            popUpTo(navController.graph.id) { inclusive = true }
        }
    }
    val leaveOpenNotesForHome: () -> Unit = {
        val startScreen = navController.graph.findStartDestination()
        val isStartScreenInBackStack = startScreen.route in TAB_ROUTES &&
            runCatching { navController.getBackStackEntry(startScreen.id) }.isSuccess
        if (isStartScreenInBackStack) {
            navController.navigate(Screen.Home.route) {
                popUpTo(startScreen.id)
                launchSingleTop = true
            }
        } else {
            openHomeAsOnlyScreen()
        }
    }
    val openNoteWithOwnTab: (String) -> Unit = { noteId ->
        val openRoute = navController.currentDestination?.route
        if (openRoute == Screen.Note.route || openRoute == Screen.NoteTabs.route) leaveOpenNotesForHome()
        navController.navigate(Screen.Note.createRoute(noteId))
    }
    var isSearchBarOpen by remember { mutableStateOf(false) }
    val areSearchResultsVisible = isSearchBarOpen && searchQuery.isNotBlank()
    val closeSearchBar: () -> Unit = {
        isSearchBarOpen = false
        bottomBarShrinkState.expand()
        searchViewModel.onQueryChange("")
    }

    // Remembers the last main tab and shows the bottom bar at full size on every new screen
    LaunchedEffect(currentRoute) {
        if (currentRoute == Screen.Daily.route || currentRoute == Screen.Home.route) {
            activeTab = currentRoute
        }
        bottomBarShrinkState.expand()
    }

    // AI chat ViewModel
    val ragViewModel: com.emberr.presentation.ai.RagViewModel = koinViewModel()

    val isAiDisabled by settingsManager.aiFeaturesDisabledFlow.collectAsState(
        initial = settingsManager.isAiFeaturesDisabled()
    )
    val isMicButtonVisible by settingsManager.micButtonVisibleFlow.collectAsState(
        initial = settingsManager.isMicButtonVisible()
    )

    // Controls the AI chat overlay
    var showAiChatOverlay by remember { mutableStateOf(false) }

    var isSelectionActive by remember { mutableStateOf(false) }
    var isNoteTabsButtonHidden by remember { mutableStateOf(false) }
    val canvasToolPillHost = remember { CanvasToolPillHost() }
    val noteTabZoom = remember { NoteTabZoom() }
    val noteTabPictures = remember { NoteTabPictures() }
    val noteTabsCoroutineScope = rememberCoroutineScope()
    var openingNoteTabsJob by remember { mutableStateOf<Job?>(null) }
    val openNoteTabsFromNote: () -> Unit = {
        if (openingNoteTabsJob?.isActive != true) {
            // Saves the note, takes its picture for its card, then opens the Tabs screen over it, so Back returns to it
            openingNoteTabsJob = noteTabsCoroutineScope.launch {
                waitForOpenNotesToSave(noteTabsCoroutineScope)
                val takenPictures = noteTabZoom.zoomedNoteId?.let { noteId -> noteTabPictures.takePictures(noteId) }
                if (navController.currentDestination?.route == Screen.Note.route) {
                    noteTabZoom.cardPicture = takenPictures?.small
                    noteTabZoom.fullSizePicture = takenPictures?.sharp
                    navController.navigate(Screen.NoteTabs.route) { launchSingleTop = true }
                }
            }
        }
    }

    val isTopLevelScreen = currentRoute == Screen.Daily.route ||
            currentRoute == Screen.Home.route ||
            currentRoute == Screen.NoteTabs.route ||
            currentRoute == Screen.Note.route
    val isHiddenInsideNote = currentRoute == Screen.Note.route && isNoteTabsButtonHidden
    val isBottomBarVisible = isTopLevelScreen && !isSelectionActive && !isHiddenInsideNote
    val navigationBarBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val expectedBottomBarHeight = 58.dp + navigationBarBottomInset
    var measuredBottomBarHeight by remember { mutableStateOf<Dp?>(null) }
    val bottomBarHeightDp = measuredBottomBarHeight ?: expectedBottomBarHeight
    var suppressBottomBarEnterAnimation by remember { mutableStateOf(true) }
    // Lets the bottom bar slide in from its second appearance on
    LaunchedEffect(isBottomBarVisible) {
        if (isBottomBarVisible) suppressBottomBarEnterAnimation = false
    }

    var isSidebarVisible by remember { mutableStateOf(settingsManager.isDesktopSidebarVisible()) }
    val toggleSidebar: () -> Unit = {
        isSidebarVisible = !isSidebarVisible
        settingsManager.saveDesktopSidebarVisible(isSidebarVisible)
    }

    val aiChatCoroutineScope = rememberCoroutineScope()
    var pendingAiChatClearJob by remember { mutableStateOf<Job?>(null) }

    val dismissAiChat: () -> Unit = {
        showAiChatOverlay = false
        pendingAiChatClearJob?.cancel()
        // Clears the chat a moment after it closes, so it stays readable while it slides away
        pendingAiChatClearJob = aiChatCoroutineScope.launch {
            delay(2000.milliseconds)
            ragViewModel.clearChat()
        }
    }

    val openAiChat: () -> Unit = {
        if (isAiDisabled) {
            if (showAiChatOverlay) dismissAiChat()
        } else if (isDesktopPlatform) {
            if (showAiChatOverlay) {
                dismissAiChat()
            } else {
                pendingAiChatClearJob?.cancel()
                pendingAiChatClearJob = null
                ragViewModel.clearChat()
                AiEventBus.requestImmediateIndex()
                showAiChatOverlay = true
            }
        } else {
            if (currentRoute == Screen.AiChat.route) {
                navController.popBackStack()
            } else {
                pendingAiChatClearJob?.cancel()
                pendingAiChatClearJob = null
                ragViewModel.clearChat()
                AiEventBus.requestImmediateIndex()
                navController.navigate(Screen.AiChat.route)
            }
        }
    }

    // Closes and clears the AI chat when AI is turned off
    LaunchedEffect(isAiDisabled) {
        if (isAiDisabled) {
            showAiChatOverlay = false
            if (!isDesktopPlatform && currentRoute == Screen.AiChat.route) navController.popBackStack()
            ragViewModel.clearChat()
        }
    }

    var fullScreenContent by remember { mutableStateOf<(@Composable () -> Unit)?>(null) }

    var isStatusBarInsetReady by remember { mutableStateOf(isDesktopPlatform) }
    if (!isDesktopPlatform) {
        val statusBarInsetTopPx = WindowInsets.statusBars.getTop(density)
        // Shows the app as soon as the status bar height is known
        LaunchedEffect(statusBarInsetTopPx) {
            if (statusBarInsetTopPx > 0) isStatusBarInsetReady = true
        }
        // Shows the app anyway when the status bar height never arrives
        LaunchedEffect(Unit) {
            delay(500.milliseconds)
            isStatusBarInsetReady = true
        }
    }

    CompositionLocalProvider(
        LocalImageOverlay provides { content -> fullScreenContent = content },
        LocalImagePicker provides onPickImage,
        LocalPhotoTaker provides onTakePhoto,
        LocalDocumentPicker provides onPickDocument,
        LocalFileOpener provides onOpenFile,
        LocalNoteOpener provides if (isDesktopPlatform) null else { noteId -> navController.navigate(Screen.Note.createRoute(noteId)) },
        LocalEmberrBlurSource provides if (isDesktopPlatform) null else hazeState
    ) {
        if (isDesktopPlatform) {
            var isOnboardingCompleted by remember { mutableStateOf(settingsManager.isOnboardingCompleted()) }
            var hasSplashFinished by remember { mutableStateOf(false) }
            var hasFirstFrameRendered by remember { mutableStateOf(false) }

            // Waits for the first drawn frame before showing the main screen
            LaunchedEffect(Unit) {
                withFrameNanos { }
                hasFirstFrameRendered = true
            }

            Box(
                modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            ) {
                AnimatedContent(
                    targetState = hasFirstFrameRendered && isOnboardingCompleted,
                    transitionSpec = {
                        fadeIn(
                            tween(
                                ONBOARDING_SWAP_FADE_IN_MILLIS,
                                delayMillis = ONBOARDING_SWAP_FADE_OUT_MILLIS
                            )
                        ) togetherWith fadeOut(tween(ONBOARDING_SWAP_FADE_OUT_MILLIS))
                    },
                    label = "onboarding-handoff"
                ) { showsMainScreen ->
                    if (showsMainScreen) {
                        DesktopMainScreenWrapper(
                            isSidebarVisible = isSidebarVisible,
                            sidebarWidth = DESKTOP_SIDEBAR_WIDTH,
                            onToggleSidebar = toggleSidebar,
                            onSelectionModeChange = { isActive -> isSelectionActive = isActive },
                            onPickImage = onPickImage,
                            onTakePhoto = onTakePhoto,
                            onPickDocument = onPickDocument,
                            onOpenFile = onOpenFile,
                            onExportMarkdown = onExportMarkdown,
                            onExportPdf = onExportPdf,
                            onExportBackup = onExportBackup,
                            onExportMarkdownVault = onExportMarkdownVault,
                            onAiIconTap = openAiChat,
                            isAiChatVisible = showAiChatOverlay,
                            ragViewModel = ragViewModel,
                            onDismissAiChat = dismissAiChat,
                            isUpdatePeekDue = isUpdatePeekDue && hasSplashFinished
                        )
                    } else if (hasFirstFrameRendered) {
                        OnboardingScreen(onFinished = { isOnboardingCompleted = true })
                    }
                }

                if (!hasSplashFinished) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        awaitPointerEvent().changes.forEach { change -> change.consume() }
                                    }
                                }
                            }
                    ) {
                        LoadingScreen(onLoadingComplete = { hasSplashFinished = true })
                    }
                }

                fullScreenContent?.invoke()
            }
            return@CompositionLocalProvider
        }

        if (!isStatusBarInsetReady) {
            Box(
                modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            )
            return@CompositionLocalProvider
        }

        val shareViewModel: ShareViewModel = koinViewModel()
        val currentShare by shareViewModel.currentShare.collectAsState()
        val linkableNotes by shareViewModel.linkableNotes.collectAsState()
        val shareNavigateToNoteId by shareViewModel.navigateToNoteId.collectAsState()
        val spaceViewModel: com.emberr.presentation.space.SpaceViewModel = koinViewModel()
        val shareSpaces by spaceViewModel.spaces.collectAsState()
        val shareActiveSpaceId by spaceViewModel.activeSpaceId.collectAsState()

        val noteTabsViewModel: NoteTabsViewModel = koinViewModel()
        val noteTabCount by noteTabsViewModel.tabCount.collectAsState()

        // Opens the note that something was shared into
        LaunchedEffect(shareNavigateToNoteId) {
            shareNavigateToNoteId?.let { id ->
                openNoteWithOwnTab(id)
                shareViewModel.clearNavigation()
            }
        }

        var isOnboardingCompleted by remember {
            mutableStateOf(settingsManager.isOnboardingCompleted())
        }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0)
        ) { innerPadding ->
            SharedTransitionLayout(
                modifier = Modifier.fillMaxSize()
            ) {
                val sharedTransitionScope = this@SharedTransitionLayout

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .nestedScroll(bottomBarShrinkState.nestedScrollConnection)
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = startRoute,
                        modifier = Modifier
                            .padding(top = innerPadding.calculateTopPadding())
                            .consumeWindowInsets(innerPadding)
                            .hazeSource(state = hazeState),
                        enterTransition = { EnterTransition.None },
                        exitTransition = { ExitTransition.None }
                    ) {

                        // Always part of the app, because opening a missing screen crashes
                        composable(Screen.Splash.route) {
                            LoadingScreen(
                                onLoadingComplete = {
                                    val opensOnDaily = isDailyNotesEnabled && !settingsManager.isStartOnHomeEnabled()
                                    val firstRoute = if (opensOnDaily) Screen.Daily.createRoute() else Screen.Home.route
                                    navController.navigate(firstRoute) {
                                        popUpTo(Screen.Splash.route) { inclusive = true }
                                    }
                                }
                            )
                        }

                        composable(
                            route = Screen.Daily.route,
                            arguments = listOf(navArgument("date") { type = NavType.StringType; nullable = true }),
                            enterTransition = { tabSwitchEnterTransition() },
                            exitTransition = { tabSwitchExitTransition() },
                            popEnterTransition = { tabSwitchBackEnterTransition() },
                            popExitTransition = { tabSwitchBackExitTransition() }
                        ) { backStackEntry ->
                            DailyScreen(
                                bottomContentPadding = if (isSelectionActive) 0.dp else bottomBarHeightDp,
                                onSelectionModeChange = { isActive -> isSelectionActive = isActive },
                                onPickImage = onPickImage,
                                onTakePhoto = onTakePhoto,
                                onPickDocument = onPickDocument,
                                onOpenFile = onOpenFile,
                                onNavigateToEditor = { noteId ->
                                    navController.navigate(Screen.Note.createRoute(noteId))
                                },
                                onNavigateToCalendar = { navController.navigate(Screen.Calendar.route) },
                                onNavigateToInbox = { navController.navigate(Screen.Inbox.route) },
                                onNavigateToPeople = { navController.navigate(Screen.People.route) },
                                onNavigateToSettings = { navController.navigate(Screen.Settings.route) },
                                onNavigateToProperties = { navController.navigate("properties_route") },
                                onNavigateToTrash = { navController.navigate("trash_route") },
                                isSearchActive = isSearchBarOpen,
                                dateArg = backStackEntry.savedStateHandle.get<String>("date")
                            )
                        }

                        composable(
                            route = Screen.Home.route,
                            enterTransition = { tabSwitchEnterTransition() },
                            exitTransition = { tabSwitchExitTransition() },
                            popEnterTransition = { tabSwitchBackEnterTransition() },
                            popExitTransition = { tabSwitchBackExitTransition() }
                        ) {
                            com.emberr.presentation.home.HomeScreen(
                                viewModel = HomeViewModel,
                                gridState = homeGridState,
                                bottomContentPadding = if (isSelectionActive) 0.dp else bottomBarHeightDp,
                                onNavigateToEditor = { noteId ->
                                    navController.navigate(
                                        Screen.Note.createRoute(
                                            noteId
                                        )
                                    )
                                },
                                onSelectionModeChange = { isActive ->
                                    isSelectionActive = isActive
                                },
                                onNavigateToCalendar = { navController.navigate(Screen.Calendar.route) },
                                onNavigateToInbox = { navController.navigate(Screen.Inbox.route) },
                                onNavigateToReminders = { navController.navigate(Screen.Reminders.route) },
                                onNavigateToBookmarks = { navController.navigate(Screen.Bookmarks.route) },
                                onNavigateToImages = { navController.navigate(Screen.Images.route) },
                                onNavigateToDocuments = { navController.navigate(Screen.Documents.route) },
                                onNavigateToPeople = { navController.navigate(Screen.People.route) },
                                onNavigateToProperties = { navController.navigate("properties_route") },
                                onNavigateToTrash = { navController.navigate("trash_route") },
                                onToggleSidebar = toggleSidebar,
                                onNavigateToSettings = { navController.navigate(Screen.Settings.route) },
                            )
                        }

                        composable(
                            route = "trash_route",
                            enterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            exitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            popEnterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            },
                            popExitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            }
                        ) {
                            TrashScreen(onNavigateBack = { navController.popBackStack() })
                        }

                        composable(
                            route = Screen.Inbox.route,
                            enterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            exitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            popEnterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            },
                            popExitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            }
                        ) {
                            InboxScreen(
                                onNavigateBack = { navController.popBackStack() },
                                onOpenSyncSettings = { status -> navController.navigate(syncSettingsRouteFor(status)) }
                            )
                        }

                        composable(
                            route = Screen.People.route,
                            enterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            exitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            popEnterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            },
                            popExitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            }
                        ) {
                            PeopleScreen(onNavigateBack = { navController.popBackStack() })
                        }

                        composable(
                            route = "properties_route",
                            enterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            exitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            popEnterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            },
                            popExitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            }
                        ) {
                            PropertiesScreen(onNavigateBack = { navController.popBackStack() })
                        }

                        composable(
                            route = Screen.NoteTabs.route,
                            enterTransition = {
                                if (prepareNoteTabZoom(noteTabZoom)) EnterTransition.None else tabSwitchEnterTransition()
                            },
                            exitTransition = {
                                if (prepareNoteTabZoom(noteTabZoom)) ExitTransition.None else tabSwitchExitTransition()
                            },
                            popEnterTransition = {
                                if (prepareNoteTabZoom(noteTabZoom, isGoingBack = true)) EnterTransition.None else tabSwitchBackEnterTransition()
                            },
                            popExitTransition = {
                                if (prepareNoteTabZoom(noteTabZoom, isGoingBack = true)) ExitTransition.None else tabSwitchBackExitTransition()
                            }
                        ) { backStackEntry ->
                            val isOpenedFromNote = remember(backStackEntry) {
                                navController.previousBackStackEntry?.destination?.route == Screen.Note.route
                            }
                            LeaveClosedNoteOnBack(
                                viewModel = noteTabsViewModel,
                                zoom = noteTabZoom,
                                isOpenedFromNote = isOpenedFromNote,
                                onOpenHome = leaveOpenNotesForHome
                            )
                            NoteTabsScreen(
                                viewModel = noteTabsViewModel,
                                zoom = noteTabZoom,
                                pictures = noteTabPictures,
                                bottomContentPadding = bottomBarHeightDp,
                                onOpenNote = openNoteWithOwnTab,
                                modifier = Modifier.leavesRoomForZoomingNote(noteTabZoom, transition)
                            )
                        }

                        composable(
                            route = Screen.Note.route,
                            arguments = listOf(navArgument("noteId") { type = NavType.StringType }),
                            enterTransition = {
                                if (prepareNoteTabZoom(noteTabZoom)) {
                                    EnterTransition.None
                                } else {
                                    slideIntoContainer(
                                        AnimatedContentTransitionScope.SlideDirection.Left,
                                        tween(300)
                                    )
                                }
                            },
                            exitTransition = {
                                if (prepareNoteTabZoom(noteTabZoom) || targetState.destination.route == Screen.Note.route) {
                                    ExitTransition.None
                                } else {
                                    slideOutOfContainer(
                                        AnimatedContentTransitionScope.SlideDirection.Left,
                                        tween(300)
                                    )
                                }
                            },
                            popEnterTransition = {
                                if (prepareNoteTabZoom(noteTabZoom, isGoingBack = true) || initialState.destination.route == Screen.Note.route) {
                                    EnterTransition.None
                                } else {
                                    slideIntoContainer(
                                        AnimatedContentTransitionScope.SlideDirection.Right,
                                        tween(300)
                                    )
                                }
                            },
                            popExitTransition = {
                                if (prepareNoteTabZoom(noteTabZoom, isGoingBack = true)) {
                                    ExitTransition.None
                                } else {
                                    slideOutOfContainer(
                                        AnimatedContentTransitionScope.SlideDirection.Right,
                                        tween(300)
                                    )
                                }
                            }
                        ) { backStackEntry ->
                            val routedNoteId = backStackEntry.savedStateHandle.get<String>("noteId") ?: ""
                            val isFirstScreenOfLaunch = remember(backStackEntry) { navController.previousBackStackEntry == null }
                            val leaveNote: () -> Unit = {
                                if (isFirstScreenOfLaunch) openHomeAsOnlyScreen() else navController.popBackStack()
                            }
                            KmpBackHandler(enabled = isFirstScreenOfLaunch, onBack = openHomeAsOnlyScreen)
                            val isOpenedFromNote = remember(backStackEntry) {
                                navController.previousBackStackEntry?.destination?.route == Screen.Note.route
                            }
                            NoteRouteContent(
                                noteId = routedNoteId,
                                isOpenedFromNote = isOpenedFromNote,
                                noteRepository = noteRepository,
                                zoom = noteTabZoom,
                                pictures = noteTabPictures,
                                toolPillHost = canvasToolPillHost,
                                isSearchActive = isSearchBarOpen,
                                onLeaveNote = leaveNote,
                                onOpenSubNote = { subNoteId -> navController.navigate(Screen.Note.createRoute(subNoteId)) },
                                onOpenPerson = { personNoteId -> openedPersonNoteId = personNoteId },
                                onTabsButtonHiddenChange = { isHidden -> isNoteTabsButtonHidden = isHidden },
                                onSelectionModeChange = { isActive -> isSelectionActive = isActive },
                                onPickImage = onPickImage,
                                onTakePhoto = onTakePhoto,
                                onPickDocument = onPickDocument,
                                onOpenFile = onOpenFile,
                                onExportMarkdown = onExportMarkdown,
                                onExportPdf = onExportPdf
                            )
                        }

                        composable(
                            route = Screen.Reminders.route,
                            enterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            exitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            popEnterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            },
                            popExitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            }
                        ) {
                            com.emberr.presentation.home.overview.tasks.TasksScreen(
                                onNavigateBack = { if (!navController.popBackStack()) onExitApp() },
                                onNavigateToEditor = { noteId ->
                                    navController.navigate(
                                        Screen.Note.createRoute(
                                            noteId
                                        )
                                    )
                                }
                            )
                        }

                        composable(
                            route = Screen.Calendar.route,
                            enterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            exitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            popEnterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            },
                            popExitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            }
                        ) {
                            val sourceNoteScope = rememberCoroutineScope()
                            com.emberr.presentation.calendar.CalendarScreen(
                                onNavigateBack = { navController.popBackStack() },
                                onOpenSourceNote = { task ->
                                    val noteId = task.taskNoteId
                                    if (noteId != null && task.taskSource == com.emberr.data.local.room.entity.TaskSource.DAILY) {
                                        // Finds the date of the daily page the task is on, then opens that page
                                        sourceNoteScope.launch {
                                            val dailyDateString = runCatching { noteRepository.getNoteById(noteId)?.dateString }.getOrNull()
                                            if (dailyDateString != null) {
                                                navController.navigate(Screen.Daily.createRoute(dailyDateString)) {
                                                    popUpTo(navController.graph.id) { inclusive = true }
                                                    launchSingleTop = true
                                                }
                                            }
                                        }
                                    } else if (noteId != null) {
                                        navController.navigate(Screen.Note.createRoute(noteId))
                                    }
                                }
                            )
                        }

                        composable(
                            route = Screen.Bookmarks.route,
                            enterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            exitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            popEnterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            },
                            popExitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            }
                        ) {
                            com.emberr.presentation.home.overview.bookmarks.BookmarksScreen(
                                onNavigateBack = { navController.popBackStack() })
                        }

                        composable(
                            route = Screen.Images.route,
                            enterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            exitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            popEnterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            },
                            popExitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            }
                        ) {
                            val imagesViewModel: com.emberr.presentation.home.overview.images.ImagesViewModel =
                                koinViewModel()
                            com.emberr.presentation.home.overview.images.ImagesScreen(
                                onNavigateBack = { navController.popBackStack() },
                                onTriggerImagePicker = {
                                    onPickImage { path ->
                                        imagesViewModel.createNewImageWithFile(
                                            path
                                        )
                                    }
                                },
                                viewModel = imagesViewModel
                            )
                        }

                        composable(
                            route = Screen.Documents.route,
                            enterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            exitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            popEnterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            },
                            popExitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            }
                        ) {
                            val documentsViewModel: com.emberr.presentation.home.overview.documents.DocumentsViewModel =
                                koinViewModel()
                            com.emberr.presentation.home.overview.documents.DocumentsScreen(
                                onNavigateBack = { navController.popBackStack() },
                                onTriggerDocumentPicker = {
                                    onPickDocument { path ->
                                        documentsViewModel.createNewDocumentWithFile(
                                            path
                                        )
                                    }
                                },
                                onOpenFile = onOpenFile,
                                viewModel = documentsViewModel
                            )
                        }

                        composable(
                            route = Screen.Settings.route,
                            enterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            exitTransition = {
                                if (targetState.destination.route in SETTINGS_PAGE_AND_SUB_SCREEN_ROUTES) {
                                    ExitTransition.None
                                } else {
                                    slideOutOfContainer(
                                        AnimatedContentTransitionScope.SlideDirection.Left,
                                        tween(300)
                                    )
                                }
                            },
                            popEnterTransition = {
                                if (initialState.destination.route in SETTINGS_PAGE_AND_SUB_SCREEN_ROUTES) {
                                    EnterTransition.None
                                } else {
                                    slideIntoContainer(
                                        AnimatedContentTransitionScope.SlideDirection.Right,
                                        tween(300)
                                    )
                                }
                            },
                            popExitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            }
                        ) {
                            val leaveSettings: () -> Unit = {
                                val isDailyInBackStack = runCatching {
                                    navController.getBackStackEntry(Screen.Daily.route)
                                }.isSuccess
                                if (!isDailyNotesEnabled && isDailyInBackStack) {
                                    navController.navigate(Screen.Home.route) {
                                        popUpTo(navController.graph.id) { inclusive = true }
                                    }
                                } else {
                                    navController.popBackStack()
                                }
                            }
                            KmpBackHandler(enabled = !isDailyNotesEnabled, onBack = leaveSettings)
                            com.emberr.presentation.settings.SettingsScreen(
                                onNavigateBack = leaveSettings,
                                onExportReady = onExportBackup,
                                onExportMarkdownVaultReady = onExportMarkdownVault,
                                onRequestBackupFolder = onRequestBackupFolder,
                                onNavigateToSelfHostSetup = { navController.navigate(Screen.SelfHostSetup.route) },
                                onNavigateToEmberrCloud = { navController.navigate(Screen.EmberrCloud.route) },
                                onNavigateToAbout = { navController.navigate(Screen.About.route) },
                                onNavigateToImportNotes = { navController.navigate(Screen.ImportNotes.route) },
                                onNavigateToKeyboardToolbarSettings = { navController.navigate(Screen.KeyboardToolbarSettings.route) },
                                onNavigateToColorThemeSettings = { navController.navigate(Screen.ColorThemeSettings.route) },
                                onOpenWhatsNew = { navController.navigate(Screen.WhatsNew.route) },
                                onOpenSection = { section -> navController.navigate(Screen.SettingsPage.createRoute(section)) }
                            )
                        }

                        composable(
                            route = Screen.WhatsNew.route,
                            enterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            exitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            popEnterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            },
                            popExitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            }
                        ) {
                            WhatsNewScreen(onClose = { navController.popBackStack() })
                        }

                        composable(
                            route = Screen.SettingsPage.route,
                            arguments = listOf(navArgument("section") { type = NavType.StringType }),
                            enterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            exitTransition = {
                                if (targetState.destination.route in SETTINGS_SUB_SCREEN_ROUTES) {
                                    ExitTransition.None
                                } else {
                                    slideOutOfContainer(
                                        AnimatedContentTransitionScope.SlideDirection.Left,
                                        tween(300)
                                    )
                                }
                            },
                            popEnterTransition = {
                                if (initialState.destination.route in SETTINGS_SUB_SCREEN_ROUTES) {
                                    EnterTransition.None
                                } else {
                                    slideIntoContainer(
                                        AnimatedContentTransitionScope.SlideDirection.Right,
                                        tween(300)
                                    )
                                }
                            },
                            popExitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            }
                        ) { backStackEntry ->
                            val settingsHomeEntry = remember(backStackEntry) {
                                runCatching { navController.getBackStackEntry(Screen.Settings.route) }.getOrDefault(backStackEntry)
                            }
                            val section = settingsSectionNamed(backStackEntry.savedStateHandle.get<String>("section"))
                                ?: SettingsSection.GENERAL
                            com.emberr.presentation.settings.SettingsScreen(
                                onNavigateBack = { navController.popBackStack() },
                                onExportReady = onExportBackup,
                                onExportMarkdownVaultReady = onExportMarkdownVault,
                                onRequestBackupFolder = onRequestBackupFolder,
                                onNavigateToSelfHostSetup = { navController.navigate(Screen.SelfHostSetup.route) },
                                onNavigateToEmberrCloud = { navController.navigate(Screen.EmberrCloud.route) },
                                onNavigateToAbout = { navController.navigate(Screen.About.route) },
                                onNavigateToImportNotes = { navController.navigate(Screen.ImportNotes.route) },
                                onNavigateToKeyboardToolbarSettings = { navController.navigate(Screen.KeyboardToolbarSettings.route) },
                                onNavigateToColorThemeSettings = { navController.navigate(Screen.ColorThemeSettings.route) },
                                onOpenWhatsNew = { navController.navigate(Screen.WhatsNew.route) },
                                section = section,
                                viewModel = koinViewModel(viewModelStoreOwner = settingsHomeEntry),
                                syncViewModel = koinViewModel(viewModelStoreOwner = settingsHomeEntry)
                            )
                        }

                        composable(
                            route = Screen.ColorThemeSettings.route,
                            enterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            exitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            popEnterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            },
                            popExitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            }
                        ) {
                            com.emberr.presentation.settings.appearance.ColorThemeSettingsScreen(
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }

                        composable(
                            route = Screen.KeyboardToolbarSettings.route,
                            enterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            exitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            popEnterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            },
                            popExitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            }
                        ) {
                            com.emberr.presentation.settings.editor.KeyboardToolbarSettingsScreen(
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }

                        composable(
                            route = Screen.SelfHostSetup.route,
                            enterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            exitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            popEnterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            },
                            popExitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            }
                        ) {
                            com.emberr.presentation.settings.sync.selfhost.SelfHostSetupScreen(
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }

                        composable(
                            route = Screen.EmberrCloud.route,
                            enterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            exitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            popEnterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            },
                            popExitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            }
                        ) {
                            if (isDebugBuild) {
                                com.emberr.presentation.settings.sync.cloud.CloudAccountScreen(
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            } else {
                                // Sends people back to Settings, because this screen is only for test builds
                                LaunchedEffect(Unit) {
                                    navController.navigate(Screen.Settings.route) {
                                        popUpTo(Screen.EmberrCloud.route) { inclusive = true }
                                        launchSingleTop = true
                                    }
                                }
                            }
                        }

                        composable(
                            route = Screen.ImportNotes.route,
                            enterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            exitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            popEnterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            },
                            popExitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            }
                        ) {
                            com.emberr.presentation.settings.data.importer.ImportScreen(
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }

                        composable(
                            route = Screen.About.route,
                            enterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            exitTransition = {
                                if (targetState.destination.route in ABOUT_SUB_SCREEN_ROUTES) {
                                    ExitTransition.None
                                } else {
                                    slideOutOfContainer(
                                        AnimatedContentTransitionScope.SlideDirection.Left,
                                        tween(300)
                                    )
                                }
                            },
                            popEnterTransition = {
                                if (initialState.destination.route in ABOUT_SUB_SCREEN_ROUTES) {
                                    EnterTransition.None
                                } else {
                                    slideIntoContainer(
                                        AnimatedContentTransitionScope.SlideDirection.Right,
                                        tween(300)
                                    )
                                }
                            },
                            popExitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            }
                        ) {
                            com.emberr.presentation.settings.about.AboutScreen(
                                onNavigateBack = { navController.popBackStack() },
                                onOpenSourceLicensesClick = { navController.navigate(Screen.OpenSourceLicenses.route) },
                                onThirdPartyServicesClick = { navController.navigate(Screen.ThirdPartyServices.route) }
                            )
                        }

                        composable(
                            route = Screen.OpenSourceLicenses.route,
                            enterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            exitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            popEnterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            },
                            popExitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            }
                        ) {
                            com.emberr.presentation.settings.about.OpenSourceLicensesScreen(
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }

                        composable(
                            route = Screen.ThirdPartyServices.route,
                            enterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            exitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            popEnterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            },
                            popExitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            }
                        ) {
                            com.emberr.presentation.settings.about.ThirdPartyServicesScreen(
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }

                        composable(
                            route = Screen.AiChat.route,
                            enterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            exitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Left,
                                    tween(300)
                                )
                            },
                            popEnterTransition = {
                                slideIntoContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            },
                            popExitTransition = {
                                slideOutOfContainer(
                                    AnimatedContentTransitionScope.SlideDirection.Right,
                                    tween(300)
                                )
                            }
                        ) {
                            // Clears the chat after its screen closes
                            DisposableEffect(Unit) {
                                onDispose {
                                    pendingAiChatClearJob?.cancel()
                                    // Clears the chat a moment after it closes, so it stays readable while it slides away
                                    pendingAiChatClearJob = aiChatCoroutineScope.launch {
                                        delay(2000.milliseconds)
                                        ragViewModel.clearChat()
                                    }
                                }
                            }

                            com.emberr.presentation.ai.AiChatScreen(
                                onDismiss = { navController.popBackStack() },
                                viewModel = ragViewModel,
                                sharedTransitionScope = sharedTransitionScope,
                                animatedContentScope = this,
                                onPickDocument = onPickDocument
                            )
                        }
                    }
                    // Search results cover the screen below the bottom bar; their empty clickable stops taps reaching that screen
                    AnimatedVisibility(
                        visible = areSearchResultsVisible,
                        enter = fadeIn(tween(150)),
                        exit = fadeOut(tween(150)),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        val keyboardOrNavigationBarHeight = WindowInsets.ime.union(WindowInsets.navigationBars)
                            .asPaddingValues()
                            .calculateBottomPadding()
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .hazeSource(state = hazeState, zIndex = 1f)
                                .background(MaterialTheme.colorScheme.background)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { }
                                .statusBarsPadding()
                        ) {
                            SearchResultsList(
                                query = searchQuery,
                                results = searchResults,
                                calendarItemResults = calendarItemSearchResults,
                                personResults = personSearchResults,
                                onNoteClick = { noteId ->
                                    closeSearchBar()
                                    openNoteWithOwnTab(noteId)
                                },
                                onDailyNoteClick = { dateString ->
                                    closeSearchBar()
                                    navController.navigate(Screen.Daily.createRoute(dateString)) {
                                        popUpTo(navController.graph.id) { inclusive = true }
                                        launchSingleTop = true
                                    }
                                },
                                onCalendarItemClick = { item ->
                                    closeSearchBar()
                                    val birthdayPersonNoteId = item.birthdayPersonNoteId
                                    if (birthdayPersonNoteId != null) {
                                        openedPersonNoteId = birthdayPersonNoteId
                                    } else {
                                        WidgetCalendarItemBus.requestItem(item.id, item.dateString)
                                        navController.navigate(Screen.Calendar.route) { launchSingleTop = true }
                                    }
                                },
                                onPersonClick = { personNoteId ->
                                    closeSearchBar()
                                    openedPersonNoteId = personNoteId
                                },
                                onRenameNote = { noteId, newTitle ->
                                    HomeViewModel.renameNote(noteId, newTitle, onDone = searchViewModel::refreshResults)
                                },
                                onSetNoteFavorite = { noteId, isFavorite ->
                                    HomeViewModel.setNotesFavorite(setOf(noteId), isFavorite, onDone = searchViewModel::refreshResults)
                                },
                                onTrashNote = { noteId ->
                                    HomeViewModel.trashNote(noteId, onDone = searchViewModel::refreshResults)
                                },
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 16.dp,
                                    bottom = 24.dp + SEARCH_BAR_RESERVED_HEIGHT + keyboardOrNavigationBarHeight
                                )
                            )
                        }
                    }

                    KmpBackHandler(enabled = isSearchBarOpen) { closeSearchBar() }

                    openedPersonNoteId?.let { personNoteId ->
                        PersonView(personNoteId = personNoteId, onDismiss = { openedPersonNoteId = null })
                    }

                    if (!isDesktopPlatform) {
                        val updatePeekBottomGap by animateDpAsState(
                            targetValue = if (bottomBarShrinkState.isShrunk) {
                                COMPACT_BOTTOM_BAR_PILL_HEIGHT + COMPACT_BOTTOM_BAR_BOTTOM_PADDING
                            } else {
                                EXPANDED_BOTTOM_BAR_PILL_HEIGHT + BOTTOM_BAR_BOTTOM_PADDING
                            },
                            animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing)
                        )
                        EmberrUpdatePeek(
                            isDue = isUpdatePeekDue,
                            canShow = isBottomBarVisible &&
                                currentRoute != Screen.Note.route &&
                                !bottomBarShrinkState.isShrunk &&
                                !isSearchBarOpen,
                            isWhatsNewOpen = currentRoute == Screen.WhatsNew.route,
                            onOpenWhatsNew = { navController.navigate(Screen.WhatsNew.route) },
                            hazeState = hazeState,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(bottom = updatePeekBottomGap)
                        )

                        AnimatedVisibility(
                            visible = isBottomBarVisible,
                            enter = if (suppressBottomBarEnterAnimation) {
                                EnterTransition.None
                            } else {
                                slideInVertically(
                                    initialOffsetY = { it },
                                    animationSpec = tween(
                                        durationMillis = 250,
                                        delayMillis = 100,
                                        easing = FastOutSlowInEasing
                                    )
                                ) + fadeIn(tween(durationMillis = 250, delayMillis = 100))
                            },
                            exit = slideOutVertically(
                                targetOffsetY = { it },
                                animationSpec = tween(
                                    durationMillis = 200,
                                    easing = FastOutSlowInEasing
                                )
                            ) + fadeOut(tween(durationMillis = 200)),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .onGloballyPositioned { coords ->
                                    measuredBottomBarHeight = with(density) { coords.size.height.toDp() }
                                }
                        ) {
                            EmberrBottomBar(
                                navController = navController,
                                hazeState = hazeState,
                                sharedTransitionScope = sharedTransitionScope,
                                bottomBarAnimatedVisibilityScope = this,
                                currentRoute = currentRoute,
                                activeTab = activeTab,
                                noteTabCount = noteTabCount,
                                onLeaveOpenNotes = leaveOpenNotesForHome,
                                onOpenNoteTabsFromNote = openNoteTabsFromNote,
                                canvasToolPill = canvasToolPillHost.toolPill,
                                isDailyNotesEnabled = isDailyNotesEnabled,
                                isMicButtonVisible = isMicButtonVisible,
                                onSearchClick = { isSearchBarOpen = true },
                                isSearchMode = isSearchBarOpen,
                                searchQuery = searchQuery,
                                onSearchQueryChange = searchViewModel::onQueryChange,
                                onCloseSearch = closeSearchBar,
                                onMicClick = {
                                    isVoiceTaskDialogOpen = true
                                    voiceTaskViewModel.startListening(
                                        onPermissionNeeded = { requestMicPermission() }
                                    )
                                },
                                isListening = voiceTaskSessionState.isListening,
                                isCompact = bottomBarShrinkState.isShrunk
                            )
                        }
                    }


                    if (isVoiceTaskDialogOpen) {
                        VoiceTaskDialog(
                            state = voiceTaskSessionState,
                            onMicClick = {
                                voiceTaskViewModel.startListening(
                                    onPermissionNeeded = { requestMicPermission() }
                                )
                            },
                            onTaskEditStart = voiceTaskViewModel::stopListening,
                            onTaskTextChange = voiceTaskViewModel::editTask,
                            onTaskReminderChange = voiceTaskViewModel::setTaskReminder,
                            onAdd = {
                                voiceTaskViewModel.addTasks()
                                isVoiceTaskDialogOpen = false
                            },
                            onDiscard = {
                                voiceTaskViewModel.discardTasks()
                                isVoiceTaskDialogOpen = false
                            }
                        )
                    }

                    ShareReceiverSheet(
                        share = currentShare,
                        linkableNotes = linkableNotes,
                        spaces = shareSpaces,
                        activeSpaceId = shareActiveSpaceId,
                        isDailyNotesEnabled = isDailyNotesEnabled,
                        onSpaceSelected = spaceViewModel::openSpace,
                        onSaveToTodaysDailyNote = { shareViewModel.saveToTodaysDailyNote() },
                        onSaveToInbox = { shareViewModel.saveToInbox() },
                        onNoteSelected = { noteId -> shareViewModel.saveToNote(noteId) },
                        onCreateNote = { title -> shareViewModel.createNoteAndSave(title) },
                        onCreateBlankNote = { shareViewModel.createNoteAndSave("") },
                        onDismiss = { shareViewModel.dismiss() }
                    )

                    fullScreenContent?.let { content ->
                        Box(modifier = Modifier.fillMaxSize().hazeSource(state = hazeState, zIndex = FULL_SCREEN_OVERLAY_BLUR_Z_INDEX)) {
                            content()
                        }
                    }

                    AnimatedVisibility(
                        visible = !isOnboardingCompleted,
                        enter = EnterTransition.None,
                        exit = fadeOut(tween(ONBOARDING_OVERLAY_FADE_MILLIS)),
                        modifier = Modifier
                            .zIndex(20f)
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        awaitPointerEvent()
                                    }
                                }
                            }
                    ) {
                        OnboardingScreen(onFinished = { isOnboardingCompleted = true })
                    }
                }
            }
        }
    }
}

/** Shows the note, canvas or table of a note page, and grows it out of its card when it is opened from the Tabs screen. */
@Composable
private fun AnimatedVisibilityScope.NoteRouteContent(
    noteId: String,
    isOpenedFromNote: Boolean,
    noteRepository: NoteRepository,
    zoom: NoteTabZoom,
    pictures: NoteTabPictures,
    toolPillHost: CanvasToolPillHost,
    isSearchActive: Boolean,
    onLeaveNote: () -> Unit,
    onOpenSubNote: (noteId: String) -> Unit,
    onOpenPerson: (noteId: String) -> Unit,
    onTabsButtonHiddenChange: (Boolean) -> Unit,
    onSelectionModeChange: (Boolean) -> Unit,
    onPickImage: (onPathSelected: (String) -> Unit) -> Unit,
    onTakePhoto: (onPathSelected: (String) -> Unit) -> Unit,
    onPickDocument: (onPathSelected: (String) -> Unit) -> Unit,
    onOpenFile: (filePath: String, mimeType: String) -> Unit,
    onExportMarkdown: (MarkdownExport) -> Unit,
    onExportPdf: (fileName: String, title: String, blocks: List<NoteBlock>) -> Unit
) {
    RememberNoteAsTab(
        noteId = noteId,
        isOpenedFromNote = isOpenedFromNote,
        isFullyOpen = transition.currentState == EnterExitState.Visible
    )
    RememberZoomedNote(noteId = noteId, isOpenedFromNote = isOpenedFromNote, zoom = zoom)
    val noteToOpen by produceState<com.emberr.presentation.home.note.NoteToOpen?>(initialValue = null, noteId) {
        value = com.emberr.presentation.home.note.loadNoteToOpen(noteRepository, noteId)
    }
    val editorListState = rememberLazyListState()
    Box(modifier = Modifier.fillMaxSize().zoomsOutOfTabCard(zoom, transition)) {
        // A canvas opens right away because the bottom bar needs its tool pill; a note waits until the zoom ends
        val isWaitingForZoom = noteToOpen?.kind != NoteKind.CANVAS &&
            zoom.showsPictureOfOpeningNote(transition)
        val shownKind = if (isWaitingForZoom) null else noteToOpen?.kind
        Box(
            modifier = Modifier
                .fillMaxSize()
                .standsStillWhileZooming(zoom, transition)
                .canBePictured(pictures, editorListState)
        ) {
            when (shownKind) {
                NoteKind.CANVAS -> CanvasScreen(
                    noteId = noteId,
                    onNavigateBack = onLeaveNote,
                    toolPillHost = toolPillHost,
                    onToolPillVisibleChange = { isVisible -> onTabsButtonHiddenChange(!isVisible) }
                )
                NoteKind.PERSON -> {
                    // Leaves this empty page and shows the person in their own sheet
                    LaunchedEffect(noteId) {
                        onLeaveNote()
                        onOpenPerson(noteId)
                    }
                }
                NoteKind.NOTE, NoteKind.DATABASE -> com.emberr.presentation.home.note.NoteScreen(
                    noteId = noteId,
                    preloadedNote = noteToOpen?.preloadedNote,
                    onNavigateBack = onLeaveNote,
                    onNavigateToEditor = onOpenSubNote,
                    onSelectionModeChange = onSelectionModeChange,
                    onPickImage = onPickImage,
                    onTakePhoto = onTakePhoto,
                    onPickDocument = onPickDocument,
                    onOpenFile = onOpenFile,
                    onExportMarkdown = onExportMarkdown,
                    onExportPdf = onExportPdf,
                    isSearchActive = isSearchActive,
                    onToolbarVisibleChange = onTabsButtonHiddenChange,
                    editorListState = editorListState
                )
                null -> Unit
            }
        }
        OpeningNotePicture(zoom, transition, isNoteShown = shownKind != null)
    }
}

/** Saves the open notes and canvases, and waits only a short time for it, so a slow save never blocks the tap. */
private suspend fun waitForOpenNotesToSave(coroutineScope: CoroutineScope) {
    // Saves in its own coroutine, so the save still finishes when the wait below gives up
    val saveJob = coroutineScope.launch { ActiveEditorRegistry.saveOpenNotesAndCanvases() }
    withTimeoutOrNull(NOTE_SAVE_WAIT_MILLIS) { saveJob.join() }
}

/** Returns the settings page that belongs to the kind of sync shown in the inbox. */
private fun syncSettingsRouteFor(status: InboxSyncStatus): String = when (status) {
    is InboxSyncStatus.OfLanSync -> Screen.SettingsPage.createRoute(SettingsSection.SYNC)
    is InboxSyncStatus.OfSelfHost -> Screen.SelfHostSetup.route
}

/** Returns true once after an update, and remembers that this version has been shown. */
private fun claimUpdatePeekForThisLaunch(settingsManager: com.emberr.data.local.prefs.SettingsManager): Boolean {
    val currentVersion = appVersionName ?: return false
    if (settingsManager.getLastUpdatePeekVersion() == currentVersion) return false
    settingsManager.saveLastUpdatePeekVersion(currentVersion)
    return settingsManager.isOnboardingCompleted()
}

/** Returns true when both screens are main tabs of the bottom bar. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.isSwitchingTabs(): Boolean =
    initialState.destination.route in TAB_ROUTES && targetState.destination.route in TAB_ROUTES

/** Fades a main tab in over the one before it, or returns null for other screens. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.tabSwitchEnterTransition(): EnterTransition? =
    if (isSwitchingTabs()) fadeIn(tween(durationMillis = TAB_SWITCH_FADE_MILLIS)) else null

/** Keeps the old main tab in place until the next one has faded in over it, or returns null for other screens. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.tabSwitchExitTransition(): ExitTransition? =
    if (isSwitchingTabs()) fadeOut(snap(delayMillis = TAB_SWITCH_FADE_MILLIS)) else null

/** Shows the main tab below at once when going back, or returns null for other screens. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.tabSwitchBackEnterTransition(): EnterTransition? =
    if (isSwitchingTabs()) EnterTransition.None else null

/** Fades the main tab on top out when going back, or returns null for other screens. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.tabSwitchBackExitTransition(): ExitTransition? =
    if (isSwitchingTabs()) fadeOut(tween(durationMillis = TAB_SWITCH_FADE_MILLIS)) else null
