// The settings screen: its home list of pages and the page the user opened.
package com.emberr.presentation.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import com.emberr.domain.backup.manual.BackupContentChoice
import com.emberr.domain.sync.SyncPairingData
import com.emberr.domain.sync.SyncServerStatus
import com.emberr.domain.util.system.isDebugBuild
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.language.AppLanguage
import com.emberr.domain.util.language.appLanguageChangeNeedsRestart
import com.emberr.domain.util.language.chooseAppLanguage
import com.emberr.domain.util.language.chosenAppLanguage
import com.emberr.presentation.settings.about.AboutScreen
import com.emberr.presentation.settings.about.OpenSourceLicensesScreen
import com.emberr.presentation.settings.about.ThirdPartyServicesScreen
import com.emberr.presentation.settings.data.importer.ImportScreen
import com.emberr.presentation.settings.sync.cloud.CloudAccountScreen
import com.emberr.presentation.settings.sync.selfhost.SelfHostSetupScreen
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheet
import com.emberr.presentation.shared.components.dialogs.EmberrAlertDialog
import com.emberr.presentation.shared.components.buttons.EmberrButtonPrimary
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import com.emberr.presentation.shared.components.layout.EmberrFloatingSearchBar
import com.emberr.presentation.shared.components.layout.EmberrSidebarSearchBar
import com.emberr.presentation.shared.components.visuals.emberrBorder
import com.emberr.presentation.shared.components.visuals.EmberrShadowElevation
import com.emberr.presentation.shared.components.layout.EmberrVerticalScrollbar
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheetOption
import com.emberr.presentation.shared.components.controls.EmberrSwitch
import com.emberr.presentation.shared.components.layout.EmberrTopHeaderBar
import com.emberr.presentation.shared.components.input.KmpBackHandler
import com.emberr.presentation.shared.components.layout.TopBarAboveContentLayout
import com.emberr.presentation.shared.components.buttons.TopBarIconButton
import com.emberr.presentation.shared.components.layout.TopHeaderBarButtonSize
import com.emberr.presentation.shared.components.layout.topHeaderBarPadding
import com.emberr.presentation.shared.components.layout.rememberShrinkOnScrollState
import com.emberr.presentation.sync.SyncPairingDialog
import com.emberr.presentation.sync.SyncScannerDialog
import com.emberr.presentation.sync.SyncViewModel
import com.emberr.presentation.sync.text
import com.emberr.domain.util.system.showNativeToast
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import com.emberr.ui.theme.FontSizePreference
import com.emberr.ui.theme.FontStylePreference
import com.emberr.ui.theme.colorThemePreferenceNamed
import com.emberr.ui.theme.fontFamilyFor
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import com.emberr.ui.theme.ThemePreference
import com.emberr.domain.util.time.TimeFormatPreference
import com.emberr.domain.util.time.FirstDayOfWeekPreference
import com.emberr.domain.util.time.timeFormatPreferenceNamed
import com.emberr.domain.util.time.firstDayOfWeekPreferenceNamed
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.chevron_left
import emberr.shared.generated.resources.common_back
import emberr.shared.generated.resources.common_cancel
import emberr.shared.generated.resources.common_close
import emberr.shared.generated.resources.common_delete
import emberr.shared.generated.resources.common_save
import emberr.shared.generated.resources.message_lan_sync_could_not_start
import emberr.shared.generated.resources.message_lan_sync_port_in_use
import emberr.shared.generated.resources.settings_clear_all_data_dialog_message
import emberr.shared.generated.resources.settings_clear_all_data_dialog_title
import emberr.shared.generated.resources.settings_font_size_default
import emberr.shared.generated.resources.settings_font_size_extra_large
import emberr.shared.generated.resources.settings_font_size_extra_small
import emberr.shared.generated.resources.settings_font_size_large
import emberr.shared.generated.resources.settings_font_size_small
import emberr.shared.generated.resources.settings_language_restart_message
import emberr.shared.generated.resources.settings_search_placeholder
import emberr.shared.generated.resources.settings_select_backup_day
import emberr.shared.generated.resources.settings_switch_sync_failed
import emberr.shared.generated.resources.settings_title
import emberr.shared.generated.resources.settings_top_bar_fade
import emberr.shared.generated.resources.settings_top_bar_fade_progressive
import emberr.shared.generated.resources.settings_top_bar_fade_subtitle
import emberr.shared.generated.resources.settings_turn_off
import emberr.shared.generated.resources.settings_turn_off_ai_dialog_message
import emberr.shared.generated.resources.settings_turn_off_ai_dialog_title
import emberr.shared.generated.resources.settings_unpair
import emberr.shared.generated.resources.settings_unpair_dialog_message_desktop
import emberr.shared.generated.resources.settings_unpair_dialog_message_phone
import emberr.shared.generated.resources.settings_unpair_dialog_title
import com.emberr.presentation.shared.SubNoteOpenMode
import com.emberr.presentation.shared.TopBarFadeStyle
import com.emberr.presentation.shared.components.visuals.orHighContrastLine
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuFieldPadding
import com.emberr.presentation.shared.LanguageChangeTransition
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import com.emberr.presentation.home.overview.label
import com.emberr.presentation.settings.appearance.AppearanceSettingsSection
import com.emberr.presentation.settings.appearance.ColorThemeSettingsScreen
import com.emberr.presentation.settings.components.SettingsChoice
import com.emberr.presentation.settings.components.SettingsGroupSidePadding
import com.emberr.presentation.settings.components.SettingsGroupTitleStartPadding
import com.emberr.presentation.settings.components.SettingsMenuToggle
import com.emberr.presentation.settings.components.label
import com.emberr.presentation.settings.components.nameInCurrentLanguage
import com.emberr.presentation.settings.data.DangerZoneSettingsSection
import com.emberr.presentation.settings.data.DataSettingsSection
import com.emberr.presentation.settings.data.EraseCloudDataDialog
import com.emberr.presentation.settings.data.ExportSpacesSheet
import com.emberr.presentation.settings.data.backupDayLabel
import com.emberr.presentation.settings.donate.DonateSettingsSection
import com.emberr.presentation.settings.donate.SettingsDonateCard
import com.emberr.presentation.settings.donate.SettingsSidebarDonateRow
import com.emberr.presentation.settings.editor.EditorSettingsSection
import com.emberr.presentation.settings.plugins.PluginSettingsSection
import com.emberr.presentation.settings.general.AppUpdateSettingsSection
import com.emberr.presentation.settings.general.GeneralSettingsSection
import com.emberr.presentation.settings.general.RemindersSettingsSection
import com.emberr.presentation.settings.general.RestartToApplyDialog
import com.emberr.presentation.settings.home.HelpSettingsSection
import com.emberr.presentation.settings.home.HelpSidebarRows
import com.emberr.presentation.settings.home.SettingsFooter
import com.emberr.presentation.settings.home.SettingsHomeRow
import com.emberr.presentation.settings.home.SettingsSearchResultsCard
import com.emberr.presentation.settings.home.SettingsSearchTarget
import com.emberr.presentation.settings.home.SettingsSection
import com.emberr.presentation.settings.home.SettingsSectionCards
import com.emberr.presentation.settings.home.SettingsSidebarFooter
import com.emberr.presentation.settings.home.SettingsSidebarGroupGap
import com.emberr.presentation.settings.home.SettingsSidebarSearchResults
import com.emberr.presentation.settings.home.SettingsSidebarSections
import com.emberr.presentation.settings.home.SettingsSubPage
import com.emberr.presentation.settings.home.settingsSearchBarReservedHeight
import com.emberr.presentation.settings.home.settingsSearchResults
import com.emberr.presentation.settings.home.settingsSectionNamed
import com.emberr.presentation.settings.home.showsDonatePage
import com.emberr.presentation.settings.layout.HomeLayoutSettingsSection
import com.emberr.presentation.settings.layout.WindowSettingsSection
import com.emberr.presentation.settings.privacy.AiSettingsSection
import com.emberr.presentation.settings.privacy.AppLockSettingsSection
import com.emberr.presentation.settings.privacy.SecretStorageSettingsSection
import com.emberr.presentation.settings.sync.SwitchSyncMethodDialog
import com.emberr.presentation.settings.sync.SyncMethod
import com.emberr.presentation.settings.sync.SyncSettingsSection
import com.emberr.presentation.settings.sync.formatLastSynced

private const val PRIVACY_POLICY_URL = "https://emberr.app/privacy"
private const val FAQ_URL = "https://emberr.app/#faq"
private const val REPORT_ISSUE_URL = "https://github.com/emberr-app/Emberr/issues"
private const val LANGUAGE_NAMES_ROLLED_PAST = 8
private const val LANGUAGE_NAMES_SHOWN_BELOW = 2

private val SettingsPaneMaxWidth = 760.dp
private val SettingsSidebarWidth = 300.dp
private val SettingsSidebarStartPadding = 40.dp
private val SettingsSidebarEndPadding = 20.dp
private val SettingsDesktopPageStartPadding = 56.dp
private val SettingsDesktopPageEndPadding = 64.dp
private val SettingsSidebarLayoutMinWidth = 840.dp
private val SettingsSidebarBottomPadding = 36.dp
private val SettingsPageHeadingStartPadding = SettingsGroupSidePadding + SettingsGroupTitleStartPadding
private val SettingsPageHeadingBottomPadding = 20.dp
private val PhoneDayWheelPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp)
private val DesktopDayPickerWidth = 280.dp

private const val SUB_PAGE_FADE_MILLIS = 150

internal fun desktopSettingsSidePadding(availableWidth: Dp): Dp =
    if (isDesktopPlatform) ((availableWidth - SettingsPaneMaxWidth) / 2).coerceAtLeast(0.dp) else 0.dp

private val FontSizeOptions = listOf(
    FontSizePreference.EXTRA_SMALL.name to Res.string.settings_font_size_extra_small,
    FontSizePreference.SMALL.name to Res.string.settings_font_size_small,
    FontSizePreference.DEFAULT.name to Res.string.settings_font_size_default,
    FontSizePreference.LARGE.name to Res.string.settings_font_size_large,
    FontSizePreference.EXTRA_LARGE.name to Res.string.settings_font_size_extra_large
)

/** The settings screen: the list of settings pages and the open page, plus the backup time and day pickers. */
@Composable
fun SettingsScreen(
    onNavigateBack: () -> Unit,
    onExportReady: (choice: BackupContentChoice) -> Unit = {},
    onExportMarkdownVaultReady: (spaceIds: Set<String>) -> Unit = {},
    onRequestBackupFolder: () -> Unit = {},
    onNavigateToSelfHostSetup: () -> Unit = {},
    onNavigateToEmberrCloud: () -> Unit = {},
    onNavigateToAbout: () -> Unit = {},
    onNavigateToImportNotes: () -> Unit = {},
    onNavigateToKeyboardToolbarSettings: () -> Unit = {},
    onNavigateToColorThemeSettings: () -> Unit = {},
    onOpenWhatsNew: () -> Unit = {},
    section: SettingsSection? = null,
    onOpenSection: (SettingsSection) -> Unit = {},
    desktopSubPage: SettingsSubPage? = null,
    onDesktopSubPageChange: (SettingsSubPage?) -> Unit = {},
    showBackButton: Boolean = true,
    viewModel: SettingsViewModel = koinViewModel(),
    syncViewModel: SyncViewModel = koinViewModel()
) {
    val isPaired by syncViewModel.isPaired.collectAsState()
    val isSelfHostConnected by syncViewModel.isSelfHostConnected.collectAsState()
    val isSignedInToCloud by syncViewModel.isSignedInToCloud.collectAsState()
    val isCloudAvailable by viewModel.isCloudAvailable.collectAsState()
    val clearAllDataErasesCloudData = isCloudAvailable && isSignedInToCloud
    val isErasingCloudData by viewModel.isErasingCloudData.collectAsState()
    val cloudEraseErrorMessage by viewModel.cloudEraseErrorMessage.collectAsState()
    val syncStatus by syncViewModel.syncStatus.collectAsState()
    val syncStatusText = syncStatus.text()
    val lanLastSyncedAt by syncViewModel.lastSyncedAt.collectAsState()
    val lanLastProblem by syncViewModel.lastProblem.collectAsState()
    val lanLastSyncSummary = lanLastProblem?.text()
        ?: formatLastSynced(lanLastSyncedAt.takeIf { it > 0L }, LocalUsesTwentyFourHourClock.current)
    val serverStatus = syncViewModel.serverStatus?.collectAsState()?.value
    val serverUnavailableReason = (serverStatus as? SyncServerStatus.Unavailable)?.let { unavailable ->
        when {
            unavailable.isPortAlreadyTaken -> stringResource(Res.string.message_lan_sync_port_in_use, unavailable.port)
            unavailable.errorDetail != null -> unavailable.errorDetail
            else -> stringResource(Res.string.message_lan_sync_could_not_start, unavailable.port)
        }
    }
    var showPairingDialog by remember { mutableStateOf(false) }
    var activePairingData by remember { mutableStateOf<SyncPairingData?>(null) }
    var showScannerDialog by remember { mutableStateOf(false) }
    var showUnpairConfirmation by remember { mutableStateOf(false) }
    val activeSyncMethod = when {
        isPaired -> SyncMethod.LAN_SYNC
        isSelfHostConnected -> SyncMethod.SELF_HOST
        isSignedInToCloud -> SyncMethod.EMBERR_CLOUD
        else -> null
    }
    var pickedSyncMethodName by rememberSaveable { mutableStateOf(SyncMethod.LAN_SYNC.name) }
    val shownSyncMethod = activeSyncMethod ?: SyncMethod.valueOf(pickedSyncMethodName)
    var syncMethodToSwitchTo by remember { mutableStateOf<SyncMethod?>(null) }
    var syncPortInput by remember { mutableStateOf(syncViewModel.getSyncPort().toString()) }

    val autoBackupEnabled by viewModel.autoBackupEnabled.collectAsState()
    val backupFrequency by viewModel.backupFrequency.collectAsState()
    val syncNetwork by viewModel.syncNetwork.collectAsState()
    val backupDirectoryUri by viewModel.backupDirectoryUri.collectAsState()

    val backupTime by viewModel.backupTime.collectAsState()
    val backupDay by viewModel.backupDay.collectAsState()
    var showTimePicker by remember { mutableStateOf(false) }
    var showDayPicker by remember { mutableStateOf(false) }

    val themePreference by viewModel.themePreference.collectAsState()
    val colorThemePreference by viewModel.colorThemePreference.collectAsState()

    val fontSizePreference by viewModel.fontSizePreference.collectAsState()
    val interfaceScalePercent by viewModel.interfaceScalePercent.collectAsState()
    val fontStylePreference by viewModel.fontStylePreference.collectAsState()

    val timeFormatPreference by viewModel.timeFormatPreference.collectAsState()

    var chosenLanguage by remember { mutableStateOf(chosenAppLanguage()) }
    var showLanguageRestartNotice by remember { mutableStateOf(false) }
    val languageLabels = AppLanguage.entries.associateWith { language -> language.label() }

    val firstDayOfWeekPreference by viewModel.firstDayOfWeekPreference.collectAsState()

    val topBarFadeStyle by viewModel.topBarFadeStyle.collectAsState()
    val topBarFadeProgressive by viewModel.topBarFadeProgressive.collectAsState()
    var showTopBarFadeStyleSheet by remember { mutableStateOf(false) }

    val subNoteOpenMode by viewModel.subNoteOpenMode.collectAsState()

    val showScrollbar by viewModel.showScrollbar.collectAsState()
    val dailyNotesEnabled by viewModel.dailyNotesEnabled.collectAsState()
    val startOnHome by viewModel.startOnHome.collectAsState()
    val micButtonVisible by viewModel.micButtonVisible.collectAsState()
    val dailyQuoteVisible by viewModel.dailyQuoteVisible.collectAsState()
    val automaticLinksEnabled by viewModel.automaticLinksEnabled.collectAsState()
    val enabledPlugins by viewModel.enabledPlugins.collectAsState()
    val hiddenOverviewSections by viewModel.hiddenOverviewSections.collectAsState()
    val customWindowFrameEnabled by viewModel.customWindowFrameEnabled.collectAsState()
    val autoHideTitleBar by viewModel.autoHideTitleBar.collectAsState()
    val panelBorderEnabled by viewModel.panelBorderEnabled.collectAsState()
    val panelBorderWidth by viewModel.panelBorderWidth.collectAsState()

    val aiFeaturesDisabled by viewModel.aiFeaturesDisabled.collectAsState()
    val isPurgingAiData by viewModel.isPurgingAiData.collectAsState()
    val aiPurgeResultMessage by viewModel.aiPurgeResultMessage.collectAsState()
    var showDisableAiConfirmation by remember { mutableStateOf(false) }
    var showClearAllDataConfirmation by remember { mutableStateOf(false) }
    val spaces by viewModel.spaces.collectAsState()
    var showExportSpacesSheet by remember { mutableStateOf(false) }

    // Shows the result of removing the AI data.
    LaunchedEffect(aiPurgeResultMessage) {
        aiPurgeResultMessage?.let { message ->
            showNativeToast(message)
            viewModel.consumeAiPurgeResultMessage()
        }
    }

    // Closes the pairing dialog once the devices are paired.
    LaunchedEffect(isPaired) {
        if (isPaired) showPairingDialog = false
    }

    // Shows how the sync with nearby devices went.
    LaunchedEffect(syncStatus) {
        if (syncStatus.shouldShowAsMessage) {
            showNativeToast(syncStatusText, staysLonger = syncStatus.isProblem)
            syncViewModel.resetSyncStatus()
        }
    }

    val hazeState = remember { HazeState() }
    val listState = rememberLazyListState()
    var desktopSectionName by rememberSaveable { mutableStateOf<String?>(null) }
    var isSearchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val searchResults = settingsSearchResults(searchQuery, isCloudAvailable)
    val isShowingSearchResults = isSearchOpen && searchQuery.isNotBlank()
    val searchBarShrinkState = rememberShrinkOnScrollState()
    val closeSearch = {
        isSearchOpen = false
        searchQuery = ""
        searchBarShrinkState.expand()
    }
    val uriHandler = LocalUriHandler.current
    val openHomeRow: (SettingsHomeRow) -> Unit = { row ->
        when (row) {
            SettingsHomeRow.FAQ -> uriHandler.openUri(FAQ_URL)
            SettingsHomeRow.SEND_FEEDBACK -> uriHandler.openUri(REPORT_ISSUE_URL)
            SettingsHomeRow.WHATS_NEW -> onOpenWhatsNew()
            SettingsHomeRow.PRIVACY_POLICY -> uriHandler.openUri(PRIVACY_POLICY_URL)
            SettingsHomeRow.ABOUT_EMBERR -> onNavigateToAbout()
        }
    }

    KmpBackHandler(enabled = isSearchOpen, onBack = closeSearch)

    val sectionContent: @Composable (SettingsSection) -> Unit = { shownSection ->
        when (shownSection) {
            SettingsSection.GENERAL -> {
                val selectedTimeFormat = timeFormatPreferenceNamed(timeFormatPreference)
                val selectedFirstDayOfWeek = firstDayOfWeekPreferenceNamed(firstDayOfWeekPreference)

                GeneralSettingsSection(
                    languageLabel = chosenLanguage.label(),
                    languageChoices = AppLanguage.entries.map { language ->
                        val languageLabel = languageLabels.getValue(language)
                        SettingsChoice(
                            label = languageLabel,
                            isSelected = language == chosenLanguage,
                            subtitle = language.nameInCurrentLanguage()
                        ) {
                            if (language != chosenLanguage) {
                                val otherLanguageNames = AppLanguage.entries
                                    .filter { other -> other != AppLanguage.SYSTEM && other != chosenLanguage && other != language }
                                    .map { other -> languageLabels.getValue(other) }
                                val namesRolledPast = listOf(languageLabels.getValue(chosenLanguage)) +
                                    otherLanguageNames.take(LANGUAGE_NAMES_ROLLED_PAST)
                                val namesBelow = otherLanguageNames.drop(LANGUAGE_NAMES_ROLLED_PAST).take(LANGUAGE_NAMES_SHOWN_BELOW)
                                chosenLanguage = language
                                if (appLanguageChangeNeedsRestart) {
                                    chooseAppLanguage(language)
                                    showLanguageRestartNotice = true
                                } else {
                                    LanguageChangeTransition.changeLanguage(languageLabel, namesRolledPast, namesBelow) { chooseAppLanguage(language) }
                                }
                            }
                        }
                    },
                    timeFormatLabel = selectedTimeFormat.label(),
                    timeFormatChoices = TimeFormatPreference.entries.map { option ->
                        SettingsChoice(label = option.label(), isSelected = option == selectedTimeFormat) {
                            viewModel.setTimeFormatPreference(option.name)
                        }
                    },
                    firstDayOfWeekLabel = selectedFirstDayOfWeek.label(),
                    firstDayOfWeekChoices = FirstDayOfWeekPreference.entries.map { option ->
                        SettingsChoice(label = option.label(), isSelected = option == selectedFirstDayOfWeek) {
                            viewModel.setFirstDayOfWeekPreference(option.name)
                        }
                    }
                )
                if (!isDesktopPlatform) {
                    RemindersSettingsSection()
                }
                AppUpdateSettingsSection()
            }

            SettingsSection.APPEARANCE -> {
                val selectedFontStyle = runCatching { FontStylePreference.valueOf(fontStylePreference) }
                    .getOrDefault(FontStylePreference.POPPINS)

                val selectedThemeMode = ThemePreference.entries.firstOrNull { it.name == themePreference } ?: ThemePreference.SYSTEM
                AppearanceSettingsSection(
                    themeModeLabel = selectedThemeMode.label(),
                    themeModeChoices = ThemePreference.entries.map { option ->
                        SettingsChoice(label = option.label(), isSelected = option == selectedThemeMode) {
                            viewModel.setThemePreference(option.name)
                        }
                    },
                    colorThemeLabel = colorThemePreferenceNamed(colorThemePreference).label(),
                    fontSizeLabel = fontSizeLabelFor(fontSizePreference),
                    interfaceScalePercent = interfaceScalePercent,
                    fontStyleLabel = selectedFontStyle.label(),
                    topBarFadeStyleLabel = topBarFadeStyleFor(topBarFadeStyle).label(topBarFadeProgressive),
                    fontSizeChoices = FontSizeOptions.map { (preferenceName, labelResource) ->
                        SettingsChoice(label = stringResource(labelResource), isSelected = preferenceName == fontSizePreference) {
                            viewModel.setFontSizePreference(preferenceName)
                        }
                    },
                    fontStyleChoices = FontStylePreference.entries.map { option ->
                        SettingsChoice(
                            label = option.label(),
                            isSelected = option == selectedFontStyle,
                            labelFontFamily = fontFamilyFor(option)
                        ) {
                            viewModel.setFontStylePreference(option.name)
                        }
                    },
                    topBarFadeStyleChoices = TopBarFadeStyle.entries.filter { isDebugBuild || it != TopBarFadeStyle.FALLBACK }.map { option ->
                        SettingsChoice(label = option.label(topBarFadeProgressive), isSelected = option == topBarFadeStyleFor(topBarFadeStyle)) {
                            viewModel.setTopBarFadeStyle(option.name)
                        }
                    },
                    topBarFadeProgressiveToggle = if (
                        topBarFadeStyleFor(topBarFadeStyle) == TopBarFadeStyle.NONE ||
                        topBarFadeStyleFor(topBarFadeStyle).isAlwaysFlatOnThisPlatform
                    ) {
                        null
                    } else {
                        SettingsMenuToggle(label = stringResource(Res.string.settings_top_bar_fade_progressive), isOn = topBarFadeProgressive) {
                            viewModel.setTopBarFadeProgressive(!topBarFadeProgressive)
                        }
                    },
                    onColorThemeClick = onNavigateToColorThemeSettings,
                    onInterfaceScaleChange = { viewModel.setInterfaceScalePercent(it) },
                    onTopBarFadeStyleClick = { showTopBarFadeStyleSheet = true }
                )
            }

            SettingsSection.EDITOR -> EditorSettingsSection(
                automaticLinksEnabled = automaticLinksEnabled,
                onAutomaticLinksEnabledChange = viewModel::setAutomaticLinksEnabled,
                onKeyboardToolbarClick = onNavigateToKeyboardToolbarSettings
            )

            SettingsSection.HOME_AND_LAYOUT -> HomeLayoutSettingsSection(
                dailyNotesEnabled = dailyNotesEnabled,
                dailyQuoteVisible = dailyQuoteVisible,
                startOnHome = startOnHome,
                micButtonVisible = micButtonVisible,
                hiddenOverviewSections = hiddenOverviewSections,
                onDailyNotesEnabledChange = { viewModel.setDailyNotesEnabled(it) },
                onDailyQuoteVisibleChange = { viewModel.setDailyQuoteVisible(it) },
                onStartOnHomeChange = { viewModel.setStartOnHome(it) },
                onMicButtonVisibleChange = { viewModel.setMicButtonVisible(it) },
                onOverviewSectionVisibleChange = { overviewSection, isVisible ->
                    viewModel.setOverviewSectionVisible(overviewSection, isVisible)
                }
            )

            SettingsSection.WINDOW -> {
                val selectedSubNoteOpenMode = runCatching { SubNoteOpenMode.valueOf(subNoteOpenMode) }
                    .getOrDefault(SubNoteOpenMode.SIDE_PANEL)

                WindowSettingsSection(
                    subNoteOpenModeLabel = selectedSubNoteOpenMode.label(),
                    subNoteOpenModeChoices = SubNoteOpenMode.entries.map { option ->
                        SettingsChoice(label = option.label(), isSelected = option == selectedSubNoteOpenMode) {
                            viewModel.setSubNoteOpenMode(option.name)
                        }
                    },
                    showScrollbar = showScrollbar,
                    customWindowFrameEnabled = customWindowFrameEnabled,
                    autoHideTitleBar = autoHideTitleBar,
                    panelBorderEnabled = panelBorderEnabled,
                    panelBorderWidth = panelBorderWidth,
                    onShowScrollbarChange = { viewModel.setShowScrollbar(it) },
                    onCustomWindowFrameChange = { viewModel.setCustomWindowFrameEnabled(it) },
                    onAutoHideTitleBarChange = { viewModel.setAutoHideTitleBar(it) },
                    onPanelBorderEnabledChange = viewModel::setPanelBorderEnabled,
                    onPanelBorderWidthChange = viewModel::setPanelBorderWidth
                )
            }

            SettingsSection.PLUGINS -> PluginSettingsSection(
                enabledPlugins = enabledPlugins,
                onPluginEnabledChange = viewModel::setPluginEnabled,
                onResetPlugin = viewModel::resetPlugin
            )

            SettingsSection.SYNC -> SyncSettingsSection(
                isCloudAvailable = isCloudAvailable,
                shownSyncMethod = shownSyncMethod,
                onSyncMethodPicked = { method ->
                    when {
                        method == shownSyncMethod -> Unit
                        activeSyncMethod == null -> pickedSyncMethodName = method.name
                        else -> syncMethodToSwitchTo = method
                    }
                },
                isPaired = isPaired,
                isSelfHostConnected = isSelfHostConnected,
                isSignedInToCloud = isSignedInToCloud,
                syncNetwork = syncNetwork,
                onSyncNetworkSelected = viewModel::setSyncNetwork,
                syncStatus = syncStatusText,
                lastSyncSummary = lanLastSyncSummary,
                serverUnavailableReason = serverUnavailableReason,
                syncPortInput = syncPortInput,
                onSyncPortChange = { input ->
                    val digitsOnly = input.filter { it.isDigit() }.take(5)
                    syncPortInput = digitsOnly
                    val port = digitsOnly.toIntOrNull()
                    if (port != null && port in 1024..65535) {
                        syncViewModel.setSyncPort(port)
                    }
                },
                onOpenSelfHostSetup = onNavigateToSelfHostSetup,
                onOpenEmberrCloud = onNavigateToEmberrCloud,
                onSyncNow = { syncViewModel.triggerManualSync() },
                onPairMobileDevice = {
                    syncViewModel.startServerForPairing()
                    activePairingData = syncViewModel.generatePairingData()
                    showPairingDialog = true
                },
                onPairWithDesktop = { showScannerDialog = true },
                onUnpair = { showUnpairConfirmation = true }
            )

            SettingsSection.DATA -> {
                DataSettingsSection(
                    autoBackupEnabled = autoBackupEnabled,
                    backupFrequency = backupFrequency,
                    backupTime = backupTime,
                    backupDay = backupDay,
                    onExportClick = { showExportSpacesSheet = true },
                    onImportNotesClick = onNavigateToImportNotes,
                    onAutoBackupChange = { isChecked ->
                        when {
                            !isChecked -> viewModel.setAutoBackupEnabled(false)
                            backupDirectoryUri == null -> onRequestBackupFolder()
                            else -> viewModel.setAutoBackupEnabled(true)
                        }
                    },
                    onBackupFrequencySelected = { frequency ->
                        viewModel.saveBackupSchedule(frequency, backupTime, backupDay)
                    },
                    onPickBackupDay = { showDayPicker = true },
                    onPickBackupTime = { showTimePicker = true },
                    onChooseBackupFolder = onRequestBackupFolder
                )
                DangerZoneSettingsSection(onClearAllData = { showClearAllDataConfirmation = true })
            }

            SettingsSection.PRIVACY_AND_SECURITY -> {
                SecretStorageSettingsSection()
                AppLockSettingsSection()
                AiSettingsSection(
                    aiFeaturesDisabled = aiFeaturesDisabled,
                    isPurgingAiData = isPurgingAiData,
                    onDisableRequested = { showDisableAiConfirmation = true },
                    onEnableRequested = { viewModel.setAiFeaturesDisabled(false) }
                )
            }

            SettingsSection.DONATE -> DonateSettingsSection()

        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val showsSidebar = isDesktopPlatform && maxWidth >= SettingsSidebarLayoutMinWidth
        val desktopSection = settingsSectionNamed(desktopSectionName)
        val shownSection = when {
            !isDesktopPlatform -> section
            showsSidebar && desktopSubPage != null -> desktopSubPage.section
            showsSidebar -> desktopSection ?: SettingsSection.GENERAL
            else -> desktopSection
        }
        val showsHomeList = shownSection == null && desktopSubPage == null
                val openSection: (SettingsSection) -> Unit = { chosenSection ->
            closeSearch()
            if (isDesktopPlatform) {
                desktopSectionName = chosenSection.name
                if (desktopSubPage != null) onDesktopSubPageChange(null)
            } else {
                onOpenSection(chosenSection)
            }
        }
        val openSearchResult: (SettingsSearchTarget) -> Unit = { target ->
            when (target) {
                is SettingsSearchTarget.Section -> openSection(target.section)
                is SettingsSearchTarget.HomeRow -> {
                    closeSearch()
                    openHomeRow(target.row)
                }
            }
        }
        val desktopPageScrollState = remember(shownSection) { ScrollState(0) }
        val isDesktopPageScrolled by remember(desktopPageScrollState, showsHomeList, desktopSubPage) {
            derivedStateOf {
                val isScrolled = if (showsHomeList) listState.canScrollBackward else desktopPageScrollState.value > 0
                desktopSubPage == null && isScrolled
            }
        }
        val surfaceModifier = Modifier
            .fillMaxSize()
            .hazeSource(state = hazeState)
            .background(MaterialTheme.colorScheme.background)
        val subPageContent: @Composable (SettingsSubPage) -> Unit = { page ->
            val goBack = { onDesktopSubPageChange(page.parentPage) }
            when (page) {
                SettingsSubPage.SELF_HOST -> SelfHostSetupScreen(onNavigateBack = goBack, showTopBar = false)
                SettingsSubPage.EMBERR_CLOUD -> if (isCloudAvailable) {
                    CloudAccountScreen(onNavigateBack = goBack, showTopBar = false)
                }
                SettingsSubPage.IMPORT -> ImportScreen(
                    onNavigateBack = goBack,
                    showTopBar = false
                )
                SettingsSubPage.ABOUT -> AboutScreen(
                    onNavigateBack = goBack,
                    onOpenSourceLicensesClick = { onDesktopSubPageChange(SettingsSubPage.OPEN_SOURCE_LICENSES) },
                    onThirdPartyServicesClick = { onDesktopSubPageChange(SettingsSubPage.THIRD_PARTY_SERVICES) },
                    showTopBar = false
                )
                SettingsSubPage.COLOR_THEME -> ColorThemeSettingsScreen(onNavigateBack = goBack, showTopBar = false)
                SettingsSubPage.OPEN_SOURCE_LICENSES -> OpenSourceLicensesScreen(onNavigateBack = goBack, showTopBar = false)
                SettingsSubPage.THIRD_PARTY_SERVICES -> ThirdPartyServicesScreen(onNavigateBack = goBack, showTopBar = false)
            }
        }

        TopBarAboveContentLayout(
            topBar = {
                val sectionTitle = shownSection
                    ?.takeIf { !showsSidebar && desktopSubPage == null }
                    ?.let { page -> stringResource(page.titleResource) }
                EmberrTopHeaderBar(
                    title = sectionTitle ?: stringResource(Res.string.settings_title),
                    hazeState = hazeState,
                    showsBackgroundOnDesktop = true,
                    topEdgeFadeAlpha = if (isDesktopPlatform && !isDesktopPageScrolled) 0f else 1f,
                    contentPadding = topHeaderBarPadding(bottom = 16.dp),
                    showBackButton = showBackButton,
                    backTooltip = stringResource(Res.string.common_back),
                    onBackClick = {
                        val openSubPage = desktopSubPage
                        when {
                            openSubPage != null -> onDesktopSubPageChange(openSubPage.parentPage)
                            isDesktopPlatform && !showsSidebar && desktopSection != null -> desktopSectionName = null
                            else -> onNavigateBack()
                        }
                    }
                )
            }
        ) { topBarHeightDp ->
            when {
                showsSidebar -> Row(modifier = surfaceModifier) {
                    Column(
                        modifier = Modifier
                            .width(SettingsSidebarWidth)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(
                                start = SettingsSidebarStartPadding,
                                end = SettingsSidebarEndPadding,
                                top = topBarHeightDp + 12.dp,
                                bottom = SettingsSidebarBottomPadding
                            )
                    ) {
                        EmberrSidebarSearchBar(
                            query = searchQuery,
                            onQueryChange = { query ->
                                searchQuery = query
                                isSearchOpen = query.isNotEmpty()
                            },
                            placeholder = stringResource(Res.string.settings_search_placeholder),
                            modifier = Modifier.emberrBorder(CircleShape)
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        if (isShowingSearchResults) {
                            SettingsSidebarSearchResults(results = searchResults, onResultClick = openSearchResult)
                        } else {
                            SettingsSidebarSections(selectedSection = shownSection, onSectionClick = openSection)
                            if (showsDonatePage()) {
                                Spacer(modifier = Modifier.height(SettingsSidebarGroupGap))
                                SettingsSidebarDonateRow(
                                    isSelected = shownSection == SettingsSection.DONATE,
                                    onClick = { openSection(SettingsSection.DONATE) }
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            Spacer(modifier = Modifier.height(40.dp))
                            HelpSidebarRows(
                                isAboutSelected = desktopSubPage != null && desktopSubPage.section == null,
                                onRowClick = { row ->
                                    closeSearch()
                                    openHomeRow(row)
                                }
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            SettingsSidebarFooter()
                        }
                    }

                    VerticalDivider(
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f).orHighContrastLine(),
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(top = topBarHeightDp + 12.dp, bottom = SettingsSidebarBottomPadding)
                    )

                    DesktopSettingsPagePane(
                        subPage = desktopSubPage,
                        onSubPageChange = onDesktopSubPageChange,
                        subPageContent = subPageContent,
                        pageScrollState = desktopPageScrollState,
                        contentTopPadding = topBarHeightDp + 12.dp,
                        isAlignedToStart = true,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    ) {
                        shownSection?.let { page ->
                            Text(
                                text = stringResource(page.titleResource),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = if (page.isHeadingCentered) TextAlign.Center else TextAlign.Start,
                                modifier = if (page.isHeadingCentered) {
                                    Modifier.fillMaxWidth().padding(bottom = SettingsPageHeadingBottomPadding)
                                } else {
                                    Modifier.padding(start = SettingsPageHeadingStartPadding, bottom = SettingsPageHeadingBottomPadding)
                                }
                            )
                            sectionContent(page)
                        }
                    }
                }

                isDesktopPlatform && !showsHomeList -> DesktopSettingsPagePane(
                    subPage = desktopSubPage,
                    onSubPageChange = onDesktopSubPageChange,
                    subPageContent = subPageContent,
                    pageScrollState = desktopPageScrollState,
                    contentTopPadding = topBarHeightDp,
                    modifier = surfaceModifier
                ) {
                    shownSection?.let { page -> sectionContent(page) }
                }

                shownSection != null -> MobileSettingsList(
                    listState = listState,
                    contentTopPadding = topBarHeightDp + 8.dp,
                    contentBottomPadding = 56.dp,
                    modifier = surfaceModifier
                ) {
                    sectionContent(shownSection)
                }

                else -> MobileSettingsList(
                    listState = listState,
                    contentTopPadding = topBarHeightDp + 8.dp,
                    contentBottomPadding = if (isDesktopPlatform) 56.dp else settingsSearchBarReservedHeight() + 24.dp,
                    modifier = surfaceModifier.nestedScroll(searchBarShrinkState.nestedScrollConnection)
                ) {
                    if (isDesktopPlatform) {
                        EmberrSidebarSearchBar(
                            query = searchQuery,
                            onQueryChange = { query ->
                                searchQuery = query
                                isSearchOpen = query.isNotEmpty()
                            },
                            placeholder = stringResource(Res.string.settings_search_placeholder),
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .emberrBorder(CircleShape)
                        )
                    }
                    if (isShowingSearchResults) {
                        SettingsSearchResultsCard(results = searchResults, onResultClick = openSearchResult)
                    } else {
                        SettingsSectionCards(onSectionClick = openSection)
                        if (showsDonatePage()) {
                            SettingsDonateCard(onClick = { openSection(SettingsSection.DONATE) })
                        }
                        HelpSettingsSection(onRowClick = openHomeRow)
                        SettingsFooter()
                    }
                }
            }

            if (showsHomeList && !isDesktopPlatform) {
                EmberrFloatingSearchBar(
                    isOpen = isSearchOpen,
                    query = searchQuery,
                    onQueryChange = { query -> searchQuery = query },
                    onOpen = { isSearchOpen = true },
                    onClose = closeSearch,
                    placeholder = stringResource(Res.string.settings_search_placeholder),
                    hazeState = hazeState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    isCompactWhenClosed = true,
                    isShrunk = searchBarShrinkState.isShrunk
                )
            }
        }
    }

    if (showTimePicker) {
        val timeParts = backupTime.split(":")
        val hour = timeParts.getOrNull(0)?.toIntOrNull() ?: 2
        val minute = timeParts.getOrNull(1)?.toIntOrNull() ?: 0
        val cal = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, hour)
            set(java.util.Calendar.MINUTE, minute)
        }

        com.emberr.presentation.shared.components.reminders.MinimalTimePickerDialog(
            expanded = showTimePicker,
            initialTimestamp = cal.timeInMillis,
            onDismiss = { showTimePicker = false },
            onConfirm = { h, m ->
                val formattedTime = "${h.toString().padStart(2, '0')}:${m.toString().padStart(2, '0')}"
                viewModel.saveBackupSchedule(backupFrequency, formattedTime, backupDay)
            }
        )
    }

    if (showDayPicker) {
        val days = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
        var selectedIndex by remember { mutableIntStateOf(days.indexOf(backupDay).coerceAtLeast(0)) }

        val wheelContent = @Composable {
            Column(
                modifier = Modifier.padding(if (isDesktopPlatform) PaddingValues(0.dp) else PhoneDayWheelPadding),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                com.emberr.presentation.shared.components.reminders.WheelPicker(
                    items = days.map(::backupDayLabel),
                    selectedIndex = selectedIndex,
                    onItemSelected = { dayIndex ->
                        val isNewDay = dayIndex != selectedIndex
                        selectedIndex = dayIndex
                        if (isDesktopPlatform && isNewDay) viewModel.saveBackupSchedule(backupFrequency, backupTime, days[dayIndex])
                    },
                    itemHeight = if (isDesktopPlatform) 40.dp else 44.dp
                )
            }
        }

        if (isDesktopPlatform) {
            com.emberr.presentation.shared.components.menus.EmberrDesktopMenu(
                expanded = showDayPicker,
                onDismissRequest = { showDayPicker = false }
            ) {
                Column(modifier = Modifier.width(DesktopDayPickerWidth).wrapContentHeight().padding(EmberrDesktopMenuFieldPadding)) {
                    wheelContent()
                }
            }
        } else {
            EmberrBottomSheet(
                expanded = showDayPicker,
                onDismiss = { showDayPicker = false },
                title = stringResource(Res.string.settings_select_backup_day)
            ) {
                wheelContent()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    EmberrButtonSecondary(text = stringResource(Res.string.common_cancel), onClick = { showDayPicker = false }, modifier = Modifier.weight(1f))
                    EmberrButtonPrimary(text = stringResource(Res.string.common_save), onClick = { viewModel.saveBackupSchedule(backupFrequency, backupTime, days[selectedIndex]); showDayPicker = false }, modifier = Modifier.weight(1f))
                }
            }
        }
    }

    if (showExportSpacesSheet) {
        ExportSpacesSheet(
            spaces = spaces,
            onExportClick = onExportReady,
            onExportMarkdownVaultClick = onExportMarkdownVaultReady,
            onDismiss = { showExportSpacesSheet = false }
        )
    }

    if (showLanguageRestartNotice) {
        RestartToApplyDialog(
            message = stringResource(Res.string.settings_language_restart_message),
            onDismiss = { showLanguageRestartNotice = false }
        )
    }

    if (showTopBarFadeStyleSheet) {
        EmberrBottomSheet(
            expanded = true,
            onDismiss = { showTopBarFadeStyleSheet = false },
            title = stringResource(Res.string.settings_top_bar_fade),
            subtitle = stringResource(Res.string.settings_top_bar_fade_subtitle),
            contentHorizontalPadding = 0.dp
        ) {
            val selectedFadeStyle = topBarFadeStyleFor(topBarFadeStyle)

            Column(modifier = Modifier.fillMaxWidth()) {
                TopBarFadeStyle.entries.filter { isDebugBuild || it != TopBarFadeStyle.FALLBACK }.forEach { option ->
                    EmberrBottomSheetOption(
                        label = option.label(topBarFadeProgressive),
                        isSelected = option == selectedFadeStyle,
                        onClick = {
                            viewModel.setTopBarFadeStyle(option.name)
                            showTopBarFadeStyleSheet = false
                        }
                    )
                }

                if (selectedFadeStyle != TopBarFadeStyle.NONE && !selectedFadeStyle.isAlwaysFlatOnThisPlatform) {
                    EmberrBottomSheetOption(
                        label = stringResource(Res.string.settings_top_bar_fade_progressive),
                        onClick = { viewModel.setTopBarFadeProgressive(!topBarFadeProgressive) },
                        trailing = { EmberrSwitch(isOn = topBarFadeProgressive) }
                    )
                }

                EmberrButtonPrimary(
                    text = stringResource(Res.string.common_close),
                    onClick = { showTopBarFadeStyleSheet = false },
                    modifier = Modifier.fillMaxWidth()
                        .padding(top = 12.dp, start = 20.dp, end = 20.dp)
                )
            }
        }
    }

    if (showDisableAiConfirmation) {
        EmberrAlertDialog(
            onDismissRequest = { showDisableAiConfirmation = false },
            title = stringResource(Res.string.settings_turn_off_ai_dialog_title)
        ) {
            Text(
                text = stringResource(Res.string.settings_turn_off_ai_dialog_message),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
            )
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                EmberrButtonSecondary(
                    text = stringResource(Res.string.common_cancel),
                    onClick = { showDisableAiConfirmation = false },
                    modifier = Modifier.weight(1f)
                )
                EmberrButtonPrimary(
                    text = stringResource(Res.string.settings_turn_off),
                    onClick = {
                        showDisableAiConfirmation = false
                        viewModel.setAiFeaturesDisabled(true)
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (showClearAllDataConfirmation && clearAllDataErasesCloudData) {
        EraseCloudDataDialog(
            isErasing = isErasingCloudData,
            errorMessage = cloudEraseErrorMessage,
            onDismiss = {
                showClearAllDataConfirmation = false
                viewModel.consumeCloudEraseErrorMessage()
            },
            onErase = viewModel::eraseCloudDataAndThisDevice
        )
    }

    if (showClearAllDataConfirmation && !clearAllDataErasesCloudData) {
        EmberrAlertDialog(
            onDismissRequest = { showClearAllDataConfirmation = false },
            title = stringResource(Res.string.settings_clear_all_data_dialog_title)
        ) {
            Text(
                text = stringResource(Res.string.settings_clear_all_data_dialog_message),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
            )
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                EmberrButtonSecondary(
                    text = stringResource(Res.string.common_cancel),
                    onClick = { showClearAllDataConfirmation = false },
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        showClearAllDataConfirmation = false
                        viewModel.clearAllData()
                    },
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = EmberrShadowElevation.None)
                ) {
                    Text(stringResource(Res.string.common_delete), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }

    if (showPairingDialog && activePairingData != null) {
        SyncPairingDialog(
            pairingData = activePairingData,
            onDismiss = {
                showPairingDialog = false
                syncViewModel.stopServerUnlessPaired()
            }
        )
    }

    if (showScannerDialog) {
        SyncScannerDialog(
            onDismiss = { showScannerDialog = false },
            onScanned = { pairingData ->
                showScannerDialog = false
                syncViewModel.applyScannedPairing(pairingData)
            }
        )
    }

    val switchTarget = syncMethodToSwitchTo
    if (switchTarget != null && activeSyncMethod != null) {
        val switchFailedMessage = stringResource(Res.string.settings_switch_sync_failed)
        val showSwitchFailed = { showNativeToast(switchFailedMessage) }
        SwitchSyncMethodDialog(
            currentMethod = activeSyncMethod,
            newMethod = switchTarget,
            onConfirm = {
                syncMethodToSwitchTo = null
                pickedSyncMethodName = switchTarget.name
                when (activeSyncMethod) {
                    SyncMethod.LAN_SYNC -> syncViewModel.unpair()
                    SyncMethod.SELF_HOST -> syncViewModel.disconnectSelfHost(onFailure = showSwitchFailed)
                    SyncMethod.EMBERR_CLOUD -> syncViewModel.signOutOfCloud(onFailure = showSwitchFailed)
                }
            },
            onDismiss = { syncMethodToSwitchTo = null }
        )
    }

    if (showUnpairConfirmation) {
        EmberrAlertDialog(
            onDismissRequest = { showUnpairConfirmation = false },
            title = stringResource(Res.string.settings_unpair_dialog_title)
        ) {
            Text(
                text = if (isDesktopPlatform) {
                    stringResource(Res.string.settings_unpair_dialog_message_desktop)
                } else {
                    stringResource(Res.string.settings_unpair_dialog_message_phone)
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
            )
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                EmberrButtonSecondary(
                    text = stringResource(Res.string.common_cancel),
                    onClick = { showUnpairConfirmation = false },
                    modifier = Modifier.weight(1f)
                )
                EmberrButtonPrimary(
                    text = stringResource(Res.string.settings_unpair),
                    onClick = {
                        showUnpairConfirmation = false
                        syncViewModel.unpair()
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MobileSettingsList(
    listState: LazyListState,
    contentTopPadding: Dp,
    contentBottomPadding: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(top = contentTopPadding, bottom = contentBottomPadding)
    ) {
        item { Column(modifier = Modifier.fillMaxWidth()) { content() } }
    }
}

@Composable
private fun DesktopSettingsPagePane(
    subPage: SettingsSubPage?,
    onSubPageChange: (SettingsSubPage?) -> Unit,
    subPageContent: @Composable (SettingsSubPage) -> Unit,
    pageScrollState: ScrollState,
    contentTopPadding: Dp,
    modifier: Modifier = Modifier,
    isAlignedToStart: Boolean = false,
    pageContent: @Composable () -> Unit
) {
    val pageSidePadding = if (isAlignedToStart) {
        PaddingValues(start = SettingsDesktopPageStartPadding, end = SettingsDesktopPageEndPadding)
    } else {
        PaddingValues()
    }

    AnimatedContent(
        targetState = subPage,
        transitionSpec = {
            fadeIn(tween(SUB_PAGE_FADE_MILLIS)) togetherWith fadeOut(tween(SUB_PAGE_FADE_MILLIS))
        },
        modifier = modifier
    ) { shownSubPage ->
        if (shownSubPage == null) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(pageScrollState)
                        .padding(pageSidePadding),
                    horizontalAlignment = if (isAlignedToStart) Alignment.Start else Alignment.CenterHorizontally
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = SettingsPaneMaxWidth)
                            .fillMaxWidth()
                            .padding(top = contentTopPadding, bottom = 48.dp)
                    ) {
                        pageContent()
                    }
                }

                EmberrVerticalScrollbar(
                    scrollState = pageScrollState,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .padding(top = contentTopPadding + 8.dp, bottom = 8.dp)
                )
            }
        } else {
            Box(
                modifier = Modifier.fillMaxSize().padding(top = contentTopPadding).padding(pageSidePadding),
                contentAlignment = if (isAlignedToStart) Alignment.TopStart else Alignment.TopCenter
            ) {
                Column(modifier = Modifier.widthIn(max = SettingsPaneMaxWidth).fillMaxSize()) {
                    SettingsSubPageBackButton(onClick = { onSubPageChange(shownSubPage.parentPage) })
                    Box(modifier = Modifier.weight(1f)) { subPageContent(shownSubPage) }
                }
            }
        }
    }
}

@Composable
private fun SettingsSubPageBackButton(onClick: () -> Unit) {
    Box(modifier = Modifier.padding(start = 16.dp, top = 20.dp)) {
        TopBarIconButton(
            icon = painterResource(Res.drawable.chevron_left),
            contentDescription = stringResource(Res.string.common_back),
            bgColor = Color.Transparent,
            tint = MaterialTheme.colorScheme.primary,
            size = TopHeaderBarButtonSize,
            tooltip = stringResource(Res.string.common_back),
            onClick = onClick
        )
    }
}

@Composable
private fun fontSizeLabelFor(preferenceName: String): String = stringResource(
    FontSizeOptions.firstOrNull { it.first == preferenceName }?.second
        ?: FontSizeOptions[2].second
)

private fun topBarFadeStyleFor(styleName: String): TopBarFadeStyle =
    runCatching { TopBarFadeStyle.valueOf(styleName) }.getOrDefault(TopBarFadeStyle.BLUR)
