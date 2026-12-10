package com.emberr.presentation.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.emberr.data.local.prefs.SyncConstants
import com.emberr.domain.backup.manual.BackupContentChoice
import com.emberr.domain.selfhost.sync.SelfHostSyncNetwork
import com.emberr.domain.sync.SyncPairingData
import com.emberr.domain.sync.SyncServerStatus
import com.emberr.domain.util.system.AppPermission
import com.emberr.domain.util.system.appVersionName
import com.emberr.domain.util.system.isDebugBuild
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.system.restartApplication
import com.emberr.domain.util.language.AppLanguage
import com.emberr.domain.util.language.appLanguageChangeNeedsRestart
import com.emberr.domain.util.language.chooseAppLanguage
import com.emberr.domain.util.language.chosenAppLanguage
import com.emberr.presentation.shared.editor.ActiveEditorRegistry
import kotlinx.coroutines.launch
import com.emberr.domain.util.system.rememberAppPermissionCoordinator
import com.emberr.presentation.settings.about.AboutScreen
import com.emberr.presentation.settings.about.OpenSourceLicensesScreen
import com.emberr.presentation.settings.about.ThirdPartyServicesScreen
import com.emberr.presentation.settings.importer.ImportScreen
import com.emberr.presentation.settings.cloud.CloudAccountScreen
import com.emberr.presentation.settings.cloud.PasswordField
import com.emberr.presentation.settings.selfhost.SelfHostSetupScreen
import com.emberr.presentation.shared.components.EmberrBottomSheet
import com.emberr.presentation.shared.components.EmberrAlertDialog
import com.emberr.presentation.shared.components.EmberrButtonPrimary
import com.emberr.presentation.shared.components.EmberrButtonSecondary
import com.emberr.presentation.shared.components.EmberrFloatingSearchBar
import com.emberr.presentation.shared.components.EmberrSidebarSearchBar
import com.emberr.presentation.shared.components.emberrBorder
import com.emberr.presentation.shared.components.EmberrShadowElevation
import com.emberr.presentation.shared.components.EmberrTextField
import com.emberr.presentation.shared.components.LocalSitsOnCard
import com.emberr.presentation.whatsnew.EmberrUpdateDialog
import com.emberr.presentation.shared.components.EmberrVerticalScrollbar
import com.emberr.presentation.shared.components.EmberrBottomSheetOption
import com.emberr.presentation.shared.components.EmberrSearchSheetBody
import com.emberr.presentation.shared.components.EmberrChoiceValueMenu
import com.emberr.presentation.shared.components.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.EmberrSwitch
import com.emberr.presentation.shared.components.IconTooltip
import com.emberr.presentation.shared.components.SmallRoundedCornerShape
import com.emberr.presentation.shared.components.emberrControlContainerColor
import com.emberr.presentation.shared.components.SelectedOptionBackground
import com.emberr.presentation.shared.components.EmberrTopHeaderBar
import com.emberr.presentation.shared.components.KmpBackHandler
import com.emberr.presentation.shared.components.TopBarIconButton
import com.emberr.presentation.shared.components.TopHeaderBarButtonSize
import com.emberr.presentation.shared.components.shrinkToFitOneLine
import com.emberr.presentation.shared.components.topHeaderBarPadding
import com.emberr.presentation.sync.SyncPairingDialog
import com.emberr.presentation.sync.SyncScannerDialog
import com.emberr.presentation.sync.SyncViewModel
import com.emberr.presentation.sync.text
import com.emberr.domain.util.system.showNativeToast
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import com.emberr.ui.theme.FontSizePreference
import com.emberr.ui.theme.FontStylePreference
import com.emberr.ui.theme.LARGEST_INTERFACE_SCALE_PERCENT
import com.emberr.ui.theme.SMALLEST_INTERFACE_SCALE_PERCENT
import com.emberr.ui.theme.interfaceScalePercentMovedBySteps
import com.emberr.ui.theme.colorThemePreferenceNamed
import com.emberr.ui.theme.fontFamilyFor
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import com.emberr.domain.util.time.TimeFormatPreference
import com.emberr.domain.util.time.FirstDayOfWeekPreference
import com.emberr.domain.util.time.formatTimeOfDay
import com.emberr.domain.util.time.weekdayName
import kotlinx.datetime.DayOfWeek
import com.emberr.domain.util.time.timeFormatPreferenceNamed
import com.emberr.domain.util.time.firstDayOfWeekPreferenceNamed
import com.emberr.presentation.home.overview.OverviewSection
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.check
import emberr.shared.generated.resources.cloud_account
import emberr.shared.generated.resources.cloud_sign_out
import emberr.shared.generated.resources.cloud_sign_out_of_this_device_message
import emberr.shared.generated.resources.common_back
import emberr.shared.generated.resources.common_cancel
import emberr.shared.generated.resources.common_close
import emberr.shared.generated.resources.common_delete
import emberr.shared.generated.resources.common_off
import emberr.shared.generated.resources.common_on
import emberr.shared.generated.resources.common_percent_value
import emberr.shared.generated.resources.common_save
import emberr.shared.generated.resources.common_version_label
import emberr.shared.generated.resources.selfhost_disconnect
import emberr.shared.generated.resources.selfhost_disconnect_message
import emberr.shared.generated.resources.settings_ai_features
import emberr.shared.generated.resources.settings_ai_removing_data
import emberr.shared.generated.resources.settings_auto_hide_title_bar
import emberr.shared.generated.resources.settings_auto_hide_title_bar_hint
import emberr.shared.generated.resources.settings_automatic_backups
import emberr.shared.generated.resources.settings_automatic_links
import emberr.shared.generated.resources.settings_automatic_links_footnote
import emberr.shared.generated.resources.settings_backup_day
import emberr.shared.generated.resources.settings_backup_frequency_daily
import emberr.shared.generated.resources.settings_backup_frequency_weekly
import emberr.shared.generated.resources.settings_backup_location
import emberr.shared.generated.resources.settings_backup_location_change
import emberr.shared.generated.resources.settings_backup_time
import emberr.shared.generated.resources.settings_clear_all_data
import emberr.shared.generated.resources.settings_clear_all_data_dialog_message
import emberr.shared.generated.resources.settings_clear_all_data_dialog_title
import emberr.shared.generated.resources.settings_cloud_log_in
import emberr.shared.generated.resources.settings_custom_title_bar
import emberr.shared.generated.resources.settings_daily_notes
import emberr.shared.generated.resources.settings_daily_notes_off_footnote
import emberr.shared.generated.resources.settings_daily_quote
import emberr.shared.generated.resources.settings_emberr_cloud
import emberr.shared.generated.resources.settings_erase
import emberr.shared.generated.resources.settings_erase_cloud_dialog_message
import emberr.shared.generated.resources.settings_erase_cloud_password
import emberr.shared.generated.resources.settings_erasing
import emberr.shared.generated.resources.settings_export_backup
import emberr.shared.generated.resources.settings_first_day_of_week
import emberr.shared.generated.resources.settings_font_size
import emberr.shared.generated.resources.settings_font_size_default
import emberr.shared.generated.resources.settings_font_size_extra_large
import emberr.shared.generated.resources.settings_font_size_extra_small
import emberr.shared.generated.resources.settings_font_size_large
import emberr.shared.generated.resources.settings_font_size_small
import emberr.shared.generated.resources.settings_font_style
import emberr.shared.generated.resources.settings_group_advanced
import emberr.shared.generated.resources.settings_group_network
import emberr.shared.generated.resources.settings_interface_scale_footnote
import emberr.shared.generated.resources.settings_language
import emberr.shared.generated.resources.settings_search_languages
import emberr.shared.generated.resources.settings_language_restart_message
import emberr.shared.generated.resources.settings_group_ai
import emberr.shared.generated.resources.settings_group_danger_zone
import emberr.shared.generated.resources.settings_group_date_time
import emberr.shared.generated.resources.settings_group_lan_sync
import emberr.shared.generated.resources.settings_group_overview
import emberr.shared.generated.resources.settings_group_reminders
import emberr.shared.generated.resources.settings_import
import emberr.shared.generated.resources.settings_interface_scale
import emberr.shared.generated.resources.settings_interface_scale_bigger
import emberr.shared.generated.resources.settings_interface_scale_reset
import emberr.shared.generated.resources.settings_interface_scale_smaller
import emberr.shared.generated.resources.settings_keyboard_toolbar
import emberr.shared.generated.resources.settings_lan_sync_paired_desktop
import emberr.shared.generated.resources.settings_mic_button
import emberr.shared.generated.resources.settings_open_home_first
import emberr.shared.generated.resources.settings_overview_sidebar_footnote
import emberr.shared.generated.resources.settings_pair_mobile_device
import emberr.shared.generated.resources.settings_pair_with_desktop
import emberr.shared.generated.resources.settings_search_placeholder
import emberr.shared.generated.resources.settings_self_host_server_settings
import emberr.shared.generated.resources.settings_self_host_set_up
import emberr.shared.generated.resources.settings_restart_later
import emberr.shared.generated.resources.settings_restart_now
import emberr.shared.generated.resources.settings_restart_to_apply_title
import emberr.shared.generated.resources.settings_select_backup_day
import emberr.shared.generated.resources.settings_self_host
import emberr.shared.generated.resources.settings_show_scrollbar
import emberr.shared.generated.resources.settings_subnote_opening
import emberr.shared.generated.resources.settings_switch_sync_failed
import emberr.shared.generated.resources.settings_switch_sync_title
import emberr.shared.generated.resources.settings_sync_network_both
import emberr.shared.generated.resources.settings_sync_network_data_only
import emberr.shared.generated.resources.settings_sync_network_hint
import emberr.shared.generated.resources.settings_sync_network_wifi_only
import emberr.shared.generated.resources.settings_sync_now
import emberr.shared.generated.resources.settings_sync_port
import emberr.shared.generated.resources.settings_sync_port_hint
import emberr.shared.generated.resources.settings_sync_with
import emberr.shared.generated.resources.settings_sync_with_footnote
import emberr.shared.generated.resources.settings_theme
import emberr.shared.generated.resources.settings_time_format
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
import emberr.shared.generated.resources.settings_unpair_from_desktop
import emberr.shared.generated.resources.settings_unpair_from_mobile_device
import emberr.shared.generated.resources.settings_unrestricted_background
import emberr.shared.generated.resources.settings_unrestricted_background_footnote
import emberr.shared.generated.resources.bell
import emberr.shared.generated.resources.chevron_left
import emberr.shared.generated.resources.chevron_right
import emberr.shared.generated.resources.message_lan_sync_could_not_start
import emberr.shared.generated.resources.message_lan_sync_port_in_use
import emberr.shared.generated.resources.minus
import emberr.shared.generated.resources.plus
import emberr.shared.generated.resources.triangle_alert
import com.emberr.presentation.shared.SubNoteOpenMode
import com.emberr.presentation.shared.TopBarFadeStyle
import com.emberr.presentation.shared.components.orHighContrastLine
import com.emberr.presentation.shared.components.highContrastBorder
import com.emberr.presentation.shared.LanguageChangeTransition
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import com.emberr.presentation.home.overview.label

private const val PRIVACY_POLICY_URL = "https://emberr.app/privacy"
private const val FAQ_URL = "https://emberr.app/#faq"
private const val REPORT_ISSUE_URL = "https://github.com/emberr-app/Emberr/issues"
private const val LANGUAGE_NAMES_ROLLED_PAST = 8
private const val LANGUAGE_NAMES_SHOWN_BELOW = 2
private val SettingsCardCornerRadius = 18.dp
private val SettingsCardShape = RoundedCornerShape(SettingsCardCornerRadius)
private val SegmentedOptionsPadding = 6.dp
private val SettingsRowMinHeight = 60.dp
private val SettingsRowSidePadding = 16.dp
private val SettingsPaneMaxWidth = 760.dp
private val SettingsSidebarWidth = 300.dp
private val SettingsSidebarStartPadding = 28.dp
private val SettingsSidebarEndPadding = 20.dp
private val SettingsDesktopPageStartPadding = 56.dp
private val SettingsDesktopPageEndPadding = 48.dp
private val SettingsSidebarLayoutMinWidth = 840.dp
private val LanguageMenuMaxHeight = 520.dp
private const val SUB_PAGE_FADE_MILLIS = 150

internal fun desktopSettingsSidePadding(availableWidth: Dp): Dp =
    if (isDesktopPlatform) ((availableWidth - SettingsPaneMaxWidth) / 2).coerceAtLeast(0.dp) else 0.dp

private val BackupFrequencyLabels = mapOf(
    "Daily" to Res.string.settings_backup_frequency_daily,
    "Weekly" to Res.string.settings_backup_frequency_weekly
)
private val SyncNetworkLabels = listOf(
    SelfHostSyncNetwork.WIFI_AND_MOBILE_DATA to Res.string.settings_sync_network_both,
    SelfHostSyncNetwork.WIFI_ONLY to Res.string.settings_sync_network_wifi_only,
    SelfHostSyncNetwork.MOBILE_DATA_ONLY to Res.string.settings_sync_network_data_only
)
private enum class SyncMethod(val titleResource: StringResource) {
    LAN_SYNC(Res.string.settings_group_lan_sync),
    SELF_HOST(Res.string.settings_self_host),
    EMBERR_CLOUD(Res.string.settings_emberr_cloud)
}

private val shownSyncMethods = SyncMethod.entries.filter { method -> isDebugBuild || method != SyncMethod.EMBERR_CLOUD }

private val FontSizeOptions = listOf(
    FontSizePreference.EXTRA_SMALL.name to Res.string.settings_font_size_extra_small,
    FontSizePreference.SMALL.name to Res.string.settings_font_size_small,
    FontSizePreference.DEFAULT.name to Res.string.settings_font_size_default,
    FontSizePreference.LARGE.name to Res.string.settings_font_size_large,
    FontSizePreference.EXTRA_LARGE.name to Res.string.settings_font_size_extra_large
)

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
    val clearAllDataErasesCloudData = isDebugBuild && isSignedInToCloud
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
    val hiddenOverviewSections by viewModel.hiddenOverviewSections.collectAsState()
    val customWindowFrameEnabled by viewModel.customWindowFrameEnabled.collectAsState()
    val autoHideTitleBar by viewModel.autoHideTitleBar.collectAsState()

    val aiFeaturesDisabled by viewModel.aiFeaturesDisabled.collectAsState()
    val isPurgingAiData by viewModel.isPurgingAiData.collectAsState()
    val aiPurgeResultMessage by viewModel.aiPurgeResultMessage.collectAsState()
    var showDisableAiConfirmation by remember { mutableStateOf(false) }
    var showClearAllDataConfirmation by remember { mutableStateOf(false) }
    val spaces by viewModel.spaces.collectAsState()
    var showExportSpacesSheet by remember { mutableStateOf(false) }

    LaunchedEffect(aiPurgeResultMessage) {
        aiPurgeResultMessage?.let { message ->
            showNativeToast(message)
            viewModel.consumeAiPurgeResultMessage()
        }
    }

    LaunchedEffect(isPaired) {
        if (isPaired) showPairingDialog = false
    }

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
    val searchResults = settingsSearchResults(searchQuery)
    val isShowingSearchResults = isSearchOpen && searchQuery.isNotBlank()
    val closeSearch = {
        isSearchOpen = false
        searchQuery = ""
    }
    val uriHandler = LocalUriHandler.current
    var isWhatsNewOpen by remember { mutableStateOf(false) }
    val openHomeRow: (SettingsHomeRow) -> Unit = { row ->
        when (row) {
            SettingsHomeRow.FAQ -> uriHandler.openUri(FAQ_URL)
            SettingsHomeRow.SEND_FEEDBACK -> uriHandler.openUri(REPORT_ISSUE_URL)
            SettingsHomeRow.WHATS_NEW -> isWhatsNewOpen = true
            SettingsHomeRow.PRIVACY_POLICY -> uriHandler.openUri(PRIVACY_POLICY_URL)
            SettingsHomeRow.ABOUT_EMBERR -> onNavigateToAbout()
        }
    }
    val density = LocalDensity.current
    var topBarHeightPx by remember { mutableFloatStateOf(0f) }
    val topBarHeightDp = with(density) { topBarHeightPx.toDp() }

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

                AppearanceSettingsSection(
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
                    onShowScrollbarChange = { viewModel.setShowScrollbar(it) },
                    onCustomWindowFrameChange = { viewModel.setCustomWindowFrameEnabled(it) },
                    onAutoHideTitleBarChange = { viewModel.setAutoHideTitleBar(it) }
                )
            }

            SettingsSection.SYNC -> SyncSettingsSection(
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
        val desktopTopEdgeFadeAlpha by remember(desktopPageScrollState, showsHomeList, desktopSubPage) {
            derivedStateOf {
                val isScrolled = if (showsHomeList) listState.canScrollBackward else desktopPageScrollState.value > 0
                if (desktopSubPage == null && isScrolled) 1f else 0f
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
                SettingsSubPage.EMBERR_CLOUD -> if (isDebugBuild) {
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
                            bottom = 24.dp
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
                            modifier = Modifier.padding(start = 6.dp, bottom = 20.dp)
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
                contentBottomPadding = settingsSearchBarReservedHeight() + 24.dp,
                modifier = surfaceModifier
            ) {
                if (isShowingSearchResults) {
                    SettingsSearchResultsCard(results = searchResults, onResultClick = openSearchResult)
                } else {
                    SettingsSectionCards(onSectionClick = openSection)
                    HelpSettingsSection(onRowClick = openHomeRow)
                    SettingsFooter()
                }
            }
        }

        if (showsHomeList) {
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
                isCompactWhenClosed = !isDesktopPlatform
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .zIndex(10f)
                .onGloballyPositioned { coordinates -> topBarHeightPx = coordinates.size.height.toFloat() }
        ) {
            val sectionTitle = shownSection
                ?.takeIf { !showsSidebar && desktopSubPage == null }
                ?.let { page -> stringResource(page.titleResource) }
            EmberrTopHeaderBar(
                title = sectionTitle ?: stringResource(Res.string.settings_title),
                hazeState = hazeState,
                topEdgeFadeAlpha = if (isDesktopPlatform) desktopTopEdgeFadeAlpha else 1f,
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
    }

    if (showTimePicker) {
        val timeParts = backupTime.split(":")
        val hour = timeParts.getOrNull(0)?.toIntOrNull() ?: 2
        val minute = timeParts.getOrNull(1)?.toIntOrNull() ?: 0
        val cal = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, hour)
            set(java.util.Calendar.MINUTE, minute)
        }

        com.emberr.presentation.shared.components.MinimalTimePickerDialog(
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
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                com.emberr.presentation.shared.components.WheelPicker(
                    items = days.map(::backupDayLabel),
                    selectedIndex = selectedIndex,
                    onItemSelected = { selectedIndex = it },
                    itemHeight = if (isDesktopPlatform) 40.dp else 44.dp
                )
            }
        }

        if (isDesktopPlatform) {
            com.emberr.presentation.shared.components.EmberrDesktopMenu(
                expanded = showDayPicker,
                onDismissRequest = { showDayPicker = false }
            ) {
                Column(modifier = Modifier.width(280.dp).wrapContentHeight()) {
                    wheelContent()
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f).orHighContrastLine()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        EmberrButtonSecondary(text = stringResource(Res.string.common_cancel), onClick = { showDayPicker = false }, modifier = Modifier.weight(1f))
                        EmberrButtonPrimary(text = stringResource(Res.string.common_save), onClick = { viewModel.saveBackupSchedule(backupFrequency, backupTime, days[selectedIndex]); showDayPicker = false }, modifier = Modifier.weight(1f))
                    }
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

    if (isWhatsNewOpen) {
        EmberrUpdateDialog(onDismissRequest = { isWhatsNewOpen = false })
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

private fun backupDayLabel(savedDay: String): String =
    DayOfWeek.entries.firstOrNull { it.name.equals(savedDay, ignoreCase = true) }?.let(::weekdayName) ?: savedDay

@Composable
private fun RemindersSettingsSection() {
    SettingsGroup(
        title = stringResource(Res.string.settings_group_reminders),
        footnote = stringResource(Res.string.settings_unrestricted_background_footnote)
    ) {
        val permissionCoordinator = rememberAppPermissionCoordinator()
        val isUnrestricted = permissionCoordinator.isGranted(AppPermission.UnrestrictedBackground)

        SettingsActionRow(
            title = stringResource(Res.string.settings_unrestricted_background),
            trailingLabel = if (isUnrestricted) stringResource(Res.string.common_on) else stringResource(Res.string.common_off),
            onClick = { permissionCoordinator.request(AppPermission.UnrestrictedBackground) }
        )
    }
}

@Composable
private fun DataSettingsSection(
    autoBackupEnabled: Boolean,
    backupFrequency: String,
    backupTime: String,
    backupDay: String,
    onExportClick: () -> Unit,
    onImportNotesClick: () -> Unit,
    onAutoBackupChange: (Boolean) -> Unit,
    onBackupFrequencySelected: (String) -> Unit,
    onPickBackupDay: () -> Unit,
    onPickBackupTime: () -> Unit,
    onChooseBackupFolder: () -> Unit
) {
    SettingsGroup(title = null) {
        SettingsActionRow(
            title = stringResource(Res.string.settings_import),
            onClick = onImportNotesClick
        )
        SettingsDivider()
        SettingsActionRow(
            title = stringResource(Res.string.settings_export_backup),
            onClick = onExportClick
        )

        if (!isDesktopPlatform) {
            SettingsDivider()
            SettingsToggleRow(
                title = stringResource(Res.string.settings_automatic_backups),
                isChecked = autoBackupEnabled,
                onCheckedChange = onAutoBackupChange
            )

            AnimatedVisibility(
                visible = autoBackupEnabled,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsSegmentedOptions(
                        options = BackupFrequencyLabels.keys.toList(),
                        selectedOption = backupFrequency,
                        optionLabel = { frequency -> stringResource(BackupFrequencyLabels.getValue(frequency)) },
                        onOptionSelected = onBackupFrequencySelected,
                        modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
                    )

                    if (backupFrequency == "Weekly") {
                        SettingsDivider()
                        SettingsActionRow(
                            title = stringResource(Res.string.settings_backup_day),
                            trailingLabel = backupDayLabel(backupDay),
                            onClick = onPickBackupDay
                        )
                    }

                    SettingsDivider()
                    SettingsActionRow(
                        title = stringResource(Res.string.settings_backup_time),
                        trailingLabel = backupTimeLabel(backupTime, LocalUsesTwentyFourHourClock.current),
                        onClick = onPickBackupTime
                    )

                    SettingsDivider()
                    SettingsActionRow(
                        title = stringResource(Res.string.settings_backup_location),
                        trailingLabel = stringResource(Res.string.settings_backup_location_change),
                        onClick = onChooseBackupFolder
                    )
                }
            }
        }
    }
}

@Composable
private fun SyncSettingsSection(
    shownSyncMethod: SyncMethod,
    onSyncMethodPicked: (SyncMethod) -> Unit,
    isPaired: Boolean,
    isSelfHostConnected: Boolean,
    isSignedInToCloud: Boolean,
    syncNetwork: SelfHostSyncNetwork,
    onSyncNetworkSelected: (SelfHostSyncNetwork) -> Unit,
    syncStatus: String,
    lastSyncSummary: String,
    serverUnavailableReason: String?,
    syncPortInput: String,
    onSyncPortChange: (String) -> Unit,
    onOpenSelfHostSetup: () -> Unit,
    onOpenEmberrCloud: () -> Unit,
    onSyncNow: () -> Unit,
    onPairMobileDevice: () -> Unit,
    onPairWithDesktop: () -> Unit,
    onUnpair: () -> Unit
) {
    SettingsGroup(
        title = stringResource(Res.string.settings_sync_with),
        footnote = stringResource(Res.string.settings_sync_with_footnote)
    ) {
        shownSyncMethods.forEachIndexed { index, method ->
            if (index > 0) SettingsDivider()
            SyncMethodRow(
                title = stringResource(method.titleResource),
                isSelected = method == shownSyncMethod,
                onClick = { onSyncMethodPicked(method) }
            )
        }
    }

    when (shownSyncMethod) {
        SyncMethod.LAN_SYNC -> LanSyncSettings(
            isPaired = isPaired,
            syncStatus = syncStatus,
            lastSyncSummary = lastSyncSummary,
            serverUnavailableReason = serverUnavailableReason,
            syncPortInput = syncPortInput,
            onSyncPortChange = onSyncPortChange,
            onSyncNow = onSyncNow,
            onPairMobileDevice = onPairMobileDevice,
            onPairWithDesktop = onPairWithDesktop,
            onUnpair = onUnpair
        )

        SyncMethod.SELF_HOST -> SyncServiceSettings(
            actionTitle = if (isSelfHostConnected) {
                stringResource(Res.string.settings_self_host_server_settings)
            } else {
                stringResource(Res.string.settings_self_host_set_up)
            },
            onActionClick = onOpenSelfHostSetup,
            syncNetwork = syncNetwork,
            onSyncNetworkSelected = onSyncNetworkSelected
        )

        SyncMethod.EMBERR_CLOUD -> SyncServiceSettings(
            actionTitle = if (isSignedInToCloud) {
                stringResource(Res.string.cloud_account)
            } else {
                stringResource(Res.string.settings_cloud_log_in)
            },
            onActionClick = onOpenEmberrCloud,
            syncNetwork = syncNetwork,
            onSyncNetworkSelected = onSyncNetworkSelected
        )
    }
}

@Composable
private fun SyncServiceSettings(
    actionTitle: String,
    onActionClick: () -> Unit,
    syncNetwork: SelfHostSyncNetwork,
    onSyncNetworkSelected: (SelfHostSyncNetwork) -> Unit
) {
    SettingsGroup(title = null) {
        SettingsActionRow(title = actionTitle, onClick = onActionClick)
    }
    SyncNetworkSettings(syncNetwork = syncNetwork, onSyncNetworkSelected = onSyncNetworkSelected)
}

@Composable
private fun SwitchSyncMethodDialog(
    currentMethod: SyncMethod,
    newMethod: SyncMethod,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    EmberrAlertDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.settings_switch_sync_title, stringResource(newMethod.titleResource))
    ) {
        Text(
            text = when (currentMethod) {
                SyncMethod.LAN_SYNC -> if (isDesktopPlatform) {
                    stringResource(Res.string.settings_unpair_dialog_message_desktop)
                } else {
                    stringResource(Res.string.settings_unpair_dialog_message_phone)
                }
                SyncMethod.SELF_HOST -> stringResource(Res.string.selfhost_disconnect_message)
                SyncMethod.EMBERR_CLOUD -> stringResource(Res.string.cloud_sign_out_of_this_device_message)
            },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
        )
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            EmberrButtonSecondary(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )
            EmberrButtonPrimary(
                text = when (currentMethod) {
                    SyncMethod.LAN_SYNC -> stringResource(Res.string.settings_unpair)
                    SyncMethod.SELF_HOST -> stringResource(Res.string.selfhost_disconnect)
                    SyncMethod.EMBERR_CLOUD -> stringResource(Res.string.cloud_sign_out)
                },
                onClick = onConfirm,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SyncMethodRow(title: String, isSelected: Boolean, onClick: () -> Unit) {
    SettingsRowLayout(
        modifier = Modifier.selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
    ) {
        SettingsRowTitle(title = title, subtitle = null, modifier = Modifier.weight(1f))
        if (isSelected) {
            Icon(
                painterResource(Res.drawable.check),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SyncNetworkSettings(
    syncNetwork: SelfHostSyncNetwork,
    onSyncNetworkSelected: (SelfHostSyncNetwork) -> Unit
) {
    if (isDesktopPlatform) return

    SettingsGroup(
        title = stringResource(Res.string.settings_group_network),
        cardColor = Color.Transparent,
        footnote = stringResource(Res.string.settings_sync_network_hint)
    ) {
        SettingsSegmentedOptions(
            options = SyncNetworkLabels.map { it.first },
            selectedOption = syncNetwork,
            optionLabel = { network -> stringResource(SyncNetworkLabels.first { it.first == network }.second) },
            onOptionSelected = onSyncNetworkSelected,
            containerColor = MaterialTheme.colorScheme.surface,
            cornerRadius = SettingsCardCornerRadius,
            modifier = Modifier.height(SettingsRowMinHeight)
        )
    }
}

@Composable
private fun LanSyncSettings(
    isPaired: Boolean,
    syncStatus: String,
    lastSyncSummary: String,
    serverUnavailableReason: String?,
    syncPortInput: String,
    onSyncPortChange: (String) -> Unit,
    onSyncNow: () -> Unit,
    onPairMobileDevice: () -> Unit,
    onPairWithDesktop: () -> Unit,
    onUnpair: () -> Unit
) {
    when {
        isPaired && isDesktopPlatform -> SettingsGroup(title = null) {
            if (serverUnavailableReason != null) {
                SettingsWarningNotice(message = serverUnavailableReason)
            }
            Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 14.dp)) {
                Text(
                    text = stringResource(Res.string.settings_lan_sync_paired_desktop),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                )
                Text(
                    text = lastSyncSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            SettingsDivider()
            SettingsActionRow(
                title = stringResource(Res.string.settings_unpair_from_mobile_device),
                isDestructive = true,
                onClick = onUnpair
            )
        }

        isPaired -> {
            SettingsGroup(title = null, footnote = lastSyncSummary) {
                SettingsActionRow(
                    title = stringResource(Res.string.settings_sync_now),
                    trailingLabel = syncStatus,
                    onClick = onSyncNow
                )
            }
            SettingsGroup(title = null) {
                SettingsActionRow(
                    title = stringResource(Res.string.settings_unpair_from_desktop),
                    isDestructive = true,
                    onClick = onUnpair
                )
            }
        }

        isDesktopPlatform -> {
            SettingsGroup(title = null) {
                if (serverUnavailableReason != null) {
                    SettingsWarningNotice(message = serverUnavailableReason)
                }
                SettingsActionRow(
                    title = stringResource(Res.string.settings_pair_mobile_device),
                    onClick = onPairMobileDevice
                )
            }
            SettingsGroup(
                title = stringResource(Res.string.settings_group_advanced),
                footnote = stringResource(Res.string.settings_sync_port_hint)
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Text(
                        text = stringResource(Res.string.settings_sync_port),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                    Spacer(Modifier.height(8.dp))
                    EmberrTextField(
                        value = syncPortInput,
                        onValueChange = onSyncPortChange,
                        placeholder = "8080",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        else -> SettingsGroup(title = null) {
            SettingsActionRow(
                title = stringResource(Res.string.settings_pair_with_desktop),
                onClick = onPairWithDesktop
            )
        }
    }
}

@Composable
private fun GeneralSettingsSection(
    languageLabel: String,
    languageChoices: List<SettingsChoice>,
    timeFormatLabel: String,
    timeFormatChoices: List<SettingsChoice>,
    firstDayOfWeekLabel: String,
    firstDayOfWeekChoices: List<SettingsChoice>
) {
    SettingsGroup(title = null) {
        SettingsChoiceRow(
            title = stringResource(Res.string.settings_language),
            value = languageLabel,
            choices = languageChoices,
            searchPlaceholder = stringResource(Res.string.settings_search_languages),
            desktopMenuMaxHeight = LanguageMenuMaxHeight
        )
    }
    SettingsGroup(title = stringResource(Res.string.settings_group_date_time)) {
        SettingsChoiceRow(
            title = stringResource(Res.string.settings_time_format),
            value = timeFormatLabel,
            choices = timeFormatChoices
        )
        SettingsDivider()
        SettingsChoiceRow(
            title = stringResource(Res.string.settings_first_day_of_week),
            value = firstDayOfWeekLabel,
            choices = firstDayOfWeekChoices
        )
    }
}

@Composable
private fun AppearanceSettingsSection(
    colorThemeLabel: String,
    fontSizeLabel: String,
    interfaceScalePercent: Int,
    fontStyleLabel: String,
    topBarFadeStyleLabel: String,
    fontSizeChoices: List<SettingsChoice>,
    fontStyleChoices: List<SettingsChoice>,
    topBarFadeStyleChoices: List<SettingsChoice>,
    topBarFadeProgressiveToggle: SettingsMenuToggle?,
    onColorThemeClick: () -> Unit,
    onInterfaceScaleChange: (Int) -> Unit,
    onTopBarFadeStyleClick: () -> Unit
) {
    SettingsGroup(
        title = null,
        footnote = stringResource(Res.string.settings_interface_scale_footnote)
    ) {
        SettingsActionRow(
            title = stringResource(Res.string.settings_theme),
            trailingLabel = colorThemeLabel,
            onClick = onColorThemeClick
        )
        SettingsDivider()
        if (isDesktopPlatform) {
            SettingsChoiceRow(
                title = stringResource(Res.string.settings_top_bar_fade),
                value = topBarFadeStyleLabel,
                choices = topBarFadeStyleChoices,
                menuToggle = topBarFadeProgressiveToggle
            )
        } else {
            SettingsActionRow(
                title = stringResource(Res.string.settings_top_bar_fade),
                trailingLabel = topBarFadeStyleLabel,
                onClick = onTopBarFadeStyleClick
            )
        }
        SettingsDivider()
        InterfaceScaleStepperRow(
            savedPercent = interfaceScalePercent,
            onPercentChosen = onInterfaceScaleChange
        )
        SettingsDivider()
        SettingsChoiceRow(
            title = stringResource(Res.string.settings_font_size),
            value = fontSizeLabel,
            choices = fontSizeChoices
        )
        SettingsDivider()
        SettingsChoiceRow(
            title = stringResource(Res.string.settings_font_style),
            value = fontStyleLabel,
            choices = fontStyleChoices
        )
    }
}

@Composable
private fun HomeLayoutSettingsSection(
    dailyNotesEnabled: Boolean,
    dailyQuoteVisible: Boolean,
    startOnHome: Boolean,
    micButtonVisible: Boolean,
    hiddenOverviewSections: Set<String>,
    onDailyNotesEnabledChange: (Boolean) -> Unit,
    onDailyQuoteVisibleChange: (Boolean) -> Unit,
    onStartOnHomeChange: (Boolean) -> Unit,
    onMicButtonVisibleChange: (Boolean) -> Unit,
    onOverviewSectionVisibleChange: (OverviewSection, Boolean) -> Unit
) {
    SettingsGroup(
        title = null,
        footnote = if (dailyNotesEnabled) null else stringResource(Res.string.settings_daily_notes_off_footnote)
    ) {
        SettingsToggleRow(
            title = stringResource(Res.string.settings_daily_notes),
            isChecked = dailyNotesEnabled,
            onCheckedChange = onDailyNotesEnabledChange
        )
        if (dailyNotesEnabled) {
            SettingsDivider()
            SettingsToggleRow(
                title = stringResource(Res.string.settings_daily_quote),
                isChecked = dailyQuoteVisible,
                onCheckedChange = onDailyQuoteVisibleChange
            )
        }
        if (!isDesktopPlatform && dailyNotesEnabled) {
            SettingsDivider()
            SettingsToggleRow(
                title = stringResource(Res.string.settings_open_home_first),
                isChecked = startOnHome,
                onCheckedChange = onStartOnHomeChange
            )
        }
        if (!isDesktopPlatform) {
            SettingsDivider()
            SettingsToggleRow(
                title = stringResource(Res.string.settings_mic_button),
                isChecked = micButtonVisible,
                onCheckedChange = onMicButtonVisibleChange
            )
        }
    }
    SettingsGroup(
        title = stringResource(Res.string.settings_group_overview),
        footnote = if (isDesktopPlatform) stringResource(Res.string.settings_overview_sidebar_footnote) else null
    ) {
        OverviewSection.entries.forEachIndexed { index, overviewSection ->
            if (index > 0) SettingsDivider()
            SettingsToggleRow(
                title = overviewSection.label(),
                isChecked = overviewSection.storageKey !in hiddenOverviewSections,
                onCheckedChange = { isVisible -> onOverviewSectionVisibleChange(overviewSection, isVisible) }
            )
        }
    }
}

@Composable
private fun WindowSettingsSection(
    subNoteOpenModeLabel: String,
    subNoteOpenModeChoices: List<SettingsChoice>,
    showScrollbar: Boolean,
    customWindowFrameEnabled: Boolean,
    autoHideTitleBar: Boolean,
    onShowScrollbarChange: (Boolean) -> Unit,
    onCustomWindowFrameChange: (Boolean) -> Unit,
    onAutoHideTitleBarChange: (Boolean) -> Unit
) {
    SettingsGroup(title = null) {
        SettingsChoiceRow(
            title = stringResource(Res.string.settings_subnote_opening),
            value = subNoteOpenModeLabel,
            choices = subNoteOpenModeChoices
        )
        SettingsDivider()
        SettingsToggleRow(
            title = stringResource(Res.string.settings_show_scrollbar),
            isChecked = showScrollbar,
            onCheckedChange = onShowScrollbarChange
        )
    }

    val customWindowFrameWhenOpened by rememberSaveable { mutableStateOf(customWindowFrameEnabled) }
    SettingsGroup(
        title = null,
        footnote = if (customWindowFrameEnabled) stringResource(Res.string.settings_auto_hide_title_bar_hint) else null
    ) {
        SettingsToggleRow(
            title = stringResource(Res.string.settings_custom_title_bar),
            isChecked = customWindowFrameEnabled,
            trailingAction = if (customWindowFrameEnabled != customWindowFrameWhenOpened) {
                { RestartNowChip() }
            } else {
                null
            },
            onCheckedChange = onCustomWindowFrameChange
        )
        if (customWindowFrameEnabled) {
            SettingsDivider()
            SettingsToggleRow(
                title = stringResource(Res.string.settings_auto_hide_title_bar),
                isChecked = autoHideTitleBar,
                onCheckedChange = onAutoHideTitleBarChange
            )
        }
    }
}

@Composable
private fun RestartNowChip() {
    val coroutineScope = rememberCoroutineScope()

    Text(
        text = stringResource(Res.string.settings_restart_now),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        autoSize = shrinkToFitOneLine(MaterialTheme.typography.labelSmall),
        modifier = Modifier
            .clip(SmallRoundedCornerShape)
            .background(emberrControlContainerColor())
            .clickable {
                coroutineScope.launch {
                    ActiveEditorRegistry.flushAllPending()
                    restartApplication()
                }
            }
            .padding(horizontal = 10.dp, vertical = 5.dp)
    )
}

@Composable
private fun RestartToApplyDialog(message: String, onDismiss: () -> Unit) {
    val coroutineScope = rememberCoroutineScope()

    EmberrAlertDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.settings_restart_to_apply_title)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
        )
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            EmberrButtonSecondary(
                text = stringResource(Res.string.settings_restart_later),
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )
            EmberrButtonPrimary(
                text = stringResource(Res.string.settings_restart_now),
                onClick = {
                    coroutineScope.launch {
                        ActiveEditorRegistry.flushAllPending()
                        restartApplication()
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun AiSettingsSection(
    aiFeaturesDisabled: Boolean,
    isPurgingAiData: Boolean,
    onDisableRequested: () -> Unit,
    onEnableRequested: () -> Unit
) {
    SettingsGroup(title = stringResource(Res.string.settings_group_ai)) {
        SettingsToggleRow(
            title = stringResource(Res.string.settings_ai_features),
            isChecked = !aiFeaturesDisabled,
            subtitle = if (isPurgingAiData) stringResource(Res.string.settings_ai_removing_data) else null,
            onCheckedChange = { isTurningOn ->
                if (!isPurgingAiData) {
                    if (isTurningOn) onEnableRequested() else onDisableRequested()
                }
            }
        )
    }
}

@Composable
private fun EditorSettingsSection(
    automaticLinksEnabled: Boolean,
    onAutomaticLinksEnabledChange: (Boolean) -> Unit,
    onKeyboardToolbarClick: () -> Unit
) {
    SettingsGroup(
        title = null,
        footnote = stringResource(Res.string.settings_automatic_links_footnote)
    ) {
        SettingsToggleRow(
            title = stringResource(Res.string.settings_automatic_links),
            isChecked = automaticLinksEnabled,
            onCheckedChange = onAutomaticLinksEnabledChange
        )
    }

    if (!isDesktopPlatform) {
        SettingsGroup(title = null) {
            SettingsActionRow(
                title = stringResource(Res.string.settings_keyboard_toolbar),
                onClick = onKeyboardToolbarClick
            )
        }
    }
}

@Composable
private fun HelpSettingsSection(onRowClick: (SettingsHomeRow) -> Unit) {
    SettingsGroup(title = null) {
        SettingsHomeRow.entries.forEachIndexed { index, row ->
            if (index > 0) SettingsDivider()
            SettingsActionRow(
                icon = painterResource(row.icon),
                title = stringResource(row.titleResource),
                trailingLabel = if (row == SettingsHomeRow.ABOUT_EMBERR) {
                    appVersionName?.let { stringResource(Res.string.common_version_label, it) }
                } else {
                    null
                },
                onClick = { onRowClick(row) }
            )
        }
    }
}

@Composable
private fun HelpSidebarRows(isAboutSelected: Boolean, onRowClick: (SettingsHomeRow) -> Unit) {
    SettingsHomeRow.entries.forEach { row ->
        SettingsSidebarLinkRow(
            title = stringResource(row.titleResource),
            isSelected = row == SettingsHomeRow.ABOUT_EMBERR && isAboutSelected,
            onClick = { onRowClick(row) }
        )
    }
}

@Composable
private fun DangerZoneSettingsSection(onClearAllData: () -> Unit) {
    SettingsGroup(title = stringResource(Res.string.settings_group_danger_zone)) {
        SettingsActionRow(
            title = stringResource(Res.string.settings_clear_all_data),
            isDestructive = true,
            onClick = onClearAllData
        )
    }
}

@Composable
private fun EraseCloudDataDialog(
    isErasing: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onErase: (password: String) -> Unit
) {
    var password by remember { mutableStateOf("") }

    EmberrAlertDialog(
        onDismissRequest = { if (!isErasing) onDismiss() },
        title = stringResource(Res.string.settings_clear_all_data_dialog_title)
    ) {
        Text(
            text = stringResource(Res.string.settings_erase_cloud_dialog_message),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
        )
        Spacer(Modifier.height(16.dp))
        PasswordField(
            password = password,
            onPasswordChanged = { password = it },
            placeholder = stringResource(Res.string.settings_erase_cloud_password),
            onSubmit = { onErase(password) }
        )
        if (errorMessage != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error
            )
        }
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            EmberrButtonSecondary(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                enabled = !isErasing
            )
            Button(
                onClick = { onErase(password) },
                enabled = !isErasing && password.isNotEmpty(),
                modifier = Modifier.weight(1f).height(46.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = EmberrShadowElevation.None)
            ) {
                Text(
                    text = if (isErasing) stringResource(Res.string.settings_erasing) else stringResource(Res.string.settings_erase),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
internal fun SettingsDivider() {
    HorizontalDivider(
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f).orHighContrastLine()
    )
}

@Composable
fun SettingsGroup(
    title: String?,
    cardColor: Color = MaterialTheme.colorScheme.surface,
    topPadding: Dp = 22.dp,
    footnote: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = topPadding)
    ) {
        if (title != null) {
            SettingsGroupTitle(title = title)
        }

        CompositionLocalProvider(LocalSitsOnCard provides true) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(SettingsCardShape)
                    .background(cardColor)
                    .highContrastBorder(SettingsCardShape),
                content = content
            )
        }

        if (footnote != null) {
            Text(
                text = footnote,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)
            )
        }
    }
}

@Composable
internal fun SettingsGroupTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
        modifier = Modifier.padding(start = 6.dp, bottom = 10.dp)
    )
}

@Composable
internal fun SettingsRowIcon(icon: Painter, isDestructive: Boolean = false) {
    val accentColor = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary

    Icon(
        icon,
        contentDescription = null,
        tint = accentColor.copy(alpha = if (isDestructive) 1f else 0.8f),
        modifier = Modifier.size(20.dp)
    )
}

@Composable
internal fun SettingsValuePill(label: String, isDestructive: Boolean = false) {
    val labelColor = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface

    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = labelColor.copy(alpha = if (isDestructive) 0.9f else 0.55f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.widthIn(max = 180.dp)
    )
}

@Composable
internal fun SettingsFootnote(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 2.dp, bottom = 14.dp)
    )
}

@Composable
private fun SettingsWarningNotice(message: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 14.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.error.copy(alpha = 0.08f))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painterResource(Res.drawable.triangle_alert),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.error
        )
    }
}

@Composable
internal fun <T> SettingsSegmentedOptions(
    options: List<T>,
    selectedOption: T,
    optionLabel: @Composable (T) -> String,
    onOptionSelected: (T) -> Unit,
    containerColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
    cornerRadius: Dp = 14.dp,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(cornerRadius))
            .background(containerColor)
            .padding(SegmentedOptionsPadding),
        horizontalArrangement = Arrangement.spacedBy(SegmentedOptionsPadding)
    ) {
        options.forEach { option ->
            val isSelected = option == selectedOption

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(cornerRadius - SegmentedOptionsPadding))
                    .background(if (isSelected) SelectedOptionBackground else Color.Transparent)
                    .clickable { onOptionSelected(option) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = optionLabel(option),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    }
                )
            }
        }
    }
}

@Composable
fun SettingsActionRow(
    icon: Painter? = null,
    title: String,
    trailingLabel: String? = null,
    subtitle: String? = null,
    isDestructive: Boolean = false,
    isEnabled: Boolean = true,
    onClick: () -> Unit
) {
    val titleColor = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface

    val contentAlpha = if (isEnabled) 1f else 0.38f

    SettingsRowLayout(modifier = Modifier.clickable(enabled = isEnabled) { onClick() }) {
        if (icon != null) {
            Box(modifier = Modifier.alpha(contentAlpha)) {
                SettingsRowIcon(icon = icon, isDestructive = isDestructive)
            }

            Spacer(modifier = Modifier.width(16.dp))
        }

        SettingsRowTitle(
            title = title,
            subtitle = subtitle,
            titleColor = titleColor,
            titleFontWeight = if (isDestructive) FontWeight.Medium else FontWeight.Normal,
            titleAlpha = contentAlpha,
            modifier = Modifier.weight(1f)
        )

        Row(
            modifier = Modifier.alpha(contentAlpha),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (trailingLabel != null) {
                SettingsValuePill(label = trailingLabel, isDestructive = isDestructive)
                Spacer(modifier = Modifier.width(8.dp))
            }

            if (!isDestructive) {
                Icon(
                    painterResource(Res.drawable.chevron_right),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun InterfaceScaleStepperRow(
    savedPercent: Int,
    onPercentChosen: (Int) -> Unit
) {
    SettingsRowLayout(modifier = Modifier) {
        SettingsRowTitle(
            title = stringResource(Res.string.settings_interface_scale),
            subtitle = null,
            modifier = Modifier.weight(1f)
        )
        Row(
            modifier = Modifier.clip(SmallRoundedCornerShape).background(emberrControlContainerColor()),
            verticalAlignment = Alignment.CenterVertically
        ) {
            InterfaceScaleStepButton(
                icon = painterResource(Res.drawable.minus),
                description = stringResource(Res.string.settings_interface_scale_smaller),
                isEnabled = savedPercent > SMALLEST_INTERFACE_SCALE_PERCENT,
                onClick = { onPercentChosen(interfaceScalePercentMovedBySteps(savedPercent, -1)) }
            )
            IconTooltip(text = stringResource(Res.string.settings_interface_scale_reset)) {
                Text(
                    text = stringResource(Res.string.common_percent_value, savedPercent),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .widthIn(min = if (isDesktopPlatform) 52.dp else 44.dp)
                        .clickable(
                            interactionSource = null,
                            indication = null,
                            onClickLabel = stringResource(Res.string.settings_interface_scale_reset),
                            role = Role.Button
                        ) {
                            if (savedPercent != SyncConstants.DEFAULT_INTERFACE_SCALE_PERCENT) {
                                onPercentChosen(SyncConstants.DEFAULT_INTERFACE_SCALE_PERCENT)
                            }
                        }
                )
            }
            InterfaceScaleStepButton(
                icon = painterResource(Res.drawable.plus),
                description = stringResource(Res.string.settings_interface_scale_bigger),
                isEnabled = savedPercent < LARGEST_INTERFACE_SCALE_PERCENT,
                onClick = { onPercentChosen(interfaceScalePercentMovedBySteps(savedPercent, 1)) }
            )
        }
    }
}

@Composable
private fun InterfaceScaleStepButton(
    icon: Painter,
    description: String,
    isEnabled: Boolean,
    onClick: () -> Unit
) {
    IconTooltip(text = description) {
        Box(
            modifier = Modifier
                .size(if (isDesktopPlatform) 28.dp else 34.dp)
                .clickable(enabled = isEnabled, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = icon,
                contentDescription = description,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isEnabled) 0.8f else 0.25f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun SettingsRowLayout(
    modifier: Modifier,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .settingsRowSize(),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
private fun SettingsRowTitle(
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    titleFontWeight: FontWeight = FontWeight.Normal,
    titleAlpha: Float = 1f
) {
    Column(modifier = modifier) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = titleFontWeight,
            color = titleColor,
            modifier = Modifier.alpha(titleAlpha)
        )

        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

internal class SettingsChoice(
    val label: String,
    val isSelected: Boolean,
    val labelFontFamily: FontFamily? = null,
    val subtitle: String? = null,
    val onSelect: () -> Unit
)

internal class SettingsMenuToggle(
    val label: String,
    val isOn: Boolean,
    val onToggle: () -> Unit
)

@Composable
internal fun SettingsChoiceRow(
    icon: Painter? = null,
    title: String,
    value: String,
    choices: List<SettingsChoice>,
    menuToggle: SettingsMenuToggle? = null,
    subtitle: String? = null,
    searchPlaceholder: String? = null,
    desktopMenuMaxHeight: Dp = Dp.Unspecified
) {
    var isMenuOpen by remember { mutableStateOf(false) }

    if (isDesktopPlatform) {
        SettingsRowLayout(modifier = Modifier) {
            if (icon != null) {
                SettingsRowIcon(icon = icon)

                Spacer(modifier = Modifier.width(16.dp))
            }

            SettingsRowTitle(title = title, subtitle = subtitle, modifier = Modifier.weight(1f))

            Spacer(modifier = Modifier.width(12.dp))

            EmberrChoiceValueMenu(
                value = value,
                isMenuOpen = isMenuOpen,
                onMenuOpenChange = { isOpen -> isMenuOpen = isOpen },
                menuMaxHeight = desktopMenuMaxHeight
            ) { closeMenuAnd ->
                choices.forEach { choice ->
                    EmberrDesktopMenuOption(
                        label = choice.label,
                        isSelected = choice.isSelected,
                        labelFontFamily = choice.labelFontFamily,
                        subtitle = choice.subtitle,
                        onClick = { closeMenuAnd(choice.onSelect) }
                    )
                }

                if (menuToggle != null) {
                    EmberrDesktopMenuOption(
                        label = menuToggle.label,
                        onClick = menuToggle.onToggle,
                        trailing = { EmberrSwitch(isOn = menuToggle.isOn) }
                    )
                }
            }
        }
    } else {
        SettingsActionRow(
            icon = icon,
            title = title,
            trailingLabel = value,
            subtitle = subtitle,
            onClick = { isMenuOpen = true }
        )

        val sheetOption: @Composable (SettingsChoice) -> Unit = { choice ->
            EmberrBottomSheetOption(
                label = choice.label,
                isSelected = choice.isSelected,
                labelFontFamily = choice.labelFontFamily,
                subtitle = choice.subtitle,
                onClick = {
                    choice.onSelect()
                    isMenuOpen = false
                }
            )
        }

        if (searchPlaceholder != null) {
            EmberrBottomSheet(
                expanded = isMenuOpen,
                onDismiss = { isMenuOpen = false },
                title = title,
                contentHorizontalPadding = 0.dp,
                scrollsContent = false
            ) {
                var searchText by remember { mutableStateOf("") }
                val matchingChoices = choices.filter { choice ->
                    choice.label.contains(searchText.trim(), ignoreCase = true) ||
                        choice.subtitle?.contains(searchText.trim(), ignoreCase = true) == true
                }
                EmberrSearchSheetBody(
                    searchText = searchText,
                    onSearchTextChange = { searchText = it },
                    placeholder = searchPlaceholder
                ) {
                    matchingChoices.forEach { choice -> sheetOption(choice) }
                }
            }
        } else {
            EmberrBottomSheet(
                expanded = isMenuOpen,
                onDismiss = { isMenuOpen = false },
                title = title,
                contentHorizontalPadding = 0.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    choices.forEach { choice -> sheetOption(choice) }

                    if (menuToggle != null) {
                        EmberrBottomSheetOption(
                            label = menuToggle.label,
                            onClick = menuToggle.onToggle,
                            trailing = { EmberrSwitch(isOn = menuToggle.isOn) }
                        )
                    }

                    EmberrButtonPrimary(
                        text = stringResource(Res.string.common_close),
                        onClick = { isMenuOpen = false },
                        modifier = Modifier.fillMaxWidth()
                            .padding(top = 12.dp, start = 20.dp, end = 20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsToggleRow(
    icon: Painter? = null,
    title: String,
    isChecked: Boolean,
    subtitle: String? = null,
    trailingAction: (@Composable () -> Unit)? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    SettingsRowLayout(modifier = Modifier.clickable { onCheckedChange(!isChecked) }) {
        if (icon != null) {
            SettingsRowIcon(icon = icon)

            Spacer(modifier = Modifier.width(16.dp))
        }

        SettingsRowTitle(title = title, subtitle = subtitle, modifier = Modifier.weight(1f))

        Spacer(modifier = Modifier.width(12.dp))

        if (trailingAction != null) {
            trailingAction()

            Spacer(modifier = Modifier.width(10.dp))
        }

        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
            Switch(
                checked = isChecked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.surface,
                    checkedTrackColor = MaterialTheme.colorScheme.secondary,
                    checkedBorderColor = Color.Transparent,
                    uncheckedThumbColor = MaterialTheme.colorScheme.outline,
                    uncheckedTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
                    uncheckedBorderColor = Color.Transparent
                )
            )
        }
    }
}

internal fun Modifier.settingsRowSize(verticalPadding: Dp = 12.dp): Modifier =
    heightIn(min = SettingsRowMinHeight).padding(horizontal = SettingsRowSidePadding, vertical = verticalPadding)

@Composable
private fun fontSizeLabelFor(preferenceName: String): String = stringResource(
    FontSizeOptions.firstOrNull { it.first == preferenceName }?.second
        ?: FontSizeOptions[2].second
)

private fun topBarFadeStyleFor(styleName: String): TopBarFadeStyle =
    runCatching { TopBarFadeStyle.valueOf(styleName) }.getOrDefault(TopBarFadeStyle.BLUR)

private fun backupTimeLabel(backupTime: String, usesTwentyFourHourClock: Boolean): String {
    val hour = backupTime.substringBefore(":").toIntOrNull()
    val minute = backupTime.substringAfter(":").toIntOrNull()
    if (hour == null || minute == null) return backupTime
    return formatTimeOfDay(hour, minute, usesTwentyFourHourClock)
}
