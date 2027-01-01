// Holds the values the settings screen shows and saves the changes the user makes there.
package com.emberr.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.room.entity.SpaceEntity
import com.emberr.domain.backup.automatic.BackupRescheduler
import com.emberr.domain.ai.AiPurgeReport
import com.emberr.domain.ai.DisableAiFeaturesUseCase
import com.emberr.domain.cloud.CloudAvailability
import com.emberr.domain.cloud.api.CloudApiErrorCode
import com.emberr.domain.cloud.api.CloudApiException
import com.emberr.domain.cloud.api.CloudServerUnreachableException
import com.emberr.domain.cloud.sync.CloudEraseResult
import com.emberr.domain.cloud.sync.CloudSyncScheduler
import com.emberr.domain.plugins.Plugin
import com.emberr.domain.plugins.PluginDataReset
import com.emberr.domain.plugins.PluginSettingsRepository
import com.emberr.domain.selfhost.sync.SelfHostConnectionState
import com.emberr.domain.selfhost.sync.SelfHostSyncNetwork
import com.emberr.domain.selfhost.sync.SelfHostSyncScheduler
import com.emberr.domain.space.SpaceRepository
import com.emberr.domain.sync.SyncNetworkRule
import com.emberr.domain.util.format.formatByteSize
import com.emberr.domain.util.system.eraseAllAppData
import com.emberr.domain.util.system.isDebugBuild
import com.emberr.domain.util.system.showNativeToast
import com.emberr.presentation.home.overview.OverviewSection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.settings_ai_purge_failed
import emberr.shared.generated.resources.settings_ai_purge_files_left
import emberr.shared.generated.resources.settings_ai_purge_freed
import emberr.shared.generated.resources.settings_ai_purge_nothing_to_remove
import emberr.shared.generated.resources.settings_clear_data_failed
import emberr.shared.generated.resources.settings_erase_cloud_address_unreachable
import emberr.shared.generated.resources.settings_erase_cloud_device_not_cleared
import emberr.shared.generated.resources.settings_erase_cloud_incorrect_password
import emberr.shared.generated.resources.settings_erase_cloud_signed_out
import emberr.shared.generated.resources.settings_erase_cloud_something_went_wrong
import emberr.shared.generated.resources.settings_erase_cloud_too_many_tries
import emberr.shared.generated.resources.settings_erase_cloud_unreachable
import emberr.shared.generated.resources.settings_plugin_reset_failed
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.StringResource
import com.emberr.presentation.settings.appearance.showInterfaceScaleToast

/** Turns the saved settings into screen state and carries out the actions on the settings pages. */
class SettingsViewModel(
    private val settingsManager: SettingsManager,
    private val backupRescheduler: BackupRescheduler,
    private val disableAiFeaturesUseCase: DisableAiFeaturesUseCase,
    private val appScope: CoroutineScope,
    spaceRepository: SpaceRepository,
    private val cloudEraser: suspend (password: String) -> CloudEraseResult,
    private val syncNetworkRule: SyncNetworkRule,
    private val selfHostConnectionState: SelfHostConnectionState,
    private val selfHostSyncScheduler: SelfHostSyncScheduler,
    private val cloudSyncScheduler: Lazy<CloudSyncScheduler>,
    private val cloudAvailability: CloudAvailability,
    private val pluginSettingsRepository: PluginSettingsRepository,
    private val pluginDataReset: PluginDataReset
) : ViewModel() {

    val spaces: StateFlow<List<SpaceEntity>> = spaceRepository.observeSpaces().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val autoBackupEnabled: StateFlow<Boolean> = settingsManager.autoBackupEnabledFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false
    )

    val backupFrequency: StateFlow<String> = settingsManager.backupFrequencyFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = "Daily"
    )

    val backupDirectoryUri: StateFlow<String?> = settingsManager.backupDirectoryUriFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    val isAccountAvailable: StateFlow<Boolean> = cloudAvailability.isAvailable

    val syncNetwork: StateFlow<SelfHostSyncNetwork> = syncNetworkRule.chosenNetworkState

    /** Saves which network sync may use and reschedules the background sync with it. */
    fun setSyncNetwork(syncNetwork: SelfHostSyncNetwork) {
        syncNetworkRule.chooseNetwork(syncNetwork)
        if (selfHostConnectionState.isConnected.value) selfHostSyncScheduler.scheduleBackgroundSync()
        if (cloudAvailability.isAvailable.value) cloudSyncScheduler.value.rescheduleBackgroundSync()
    }

    /** Turns automatic backups on or off. */
    fun setAutoBackupEnabled(enabled: Boolean) {
        settingsManager.saveAutoBackupEnabled(enabled)
    }

    /** Saves the folder that backups go to. */
    fun setBackupDirectory(uriString: String) {
        settingsManager.saveBackupDirectory(uriString)
    }

    val backupTime: StateFlow<String> = settingsManager.backupTimeFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = "02:00"
    )

    val backupDay: StateFlow<String> = settingsManager.backupDayFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = "Sunday"
    )

    /** Saves how often and when backups run, and reschedules the next one. */
    fun saveBackupSchedule(frequency: String, time: String, day: String) {
        settingsManager.saveBackupFrequency(frequency)
        settingsManager.saveBackupTime(time)
        settingsManager.saveBackupDay(day)
        backupRescheduler.rescheduleNow(frequency, time, day)
    }

    val themePreference: StateFlow<String> = settingsManager.themePreferenceFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = com.emberr.data.local.prefs.SyncConstants.DEFAULT_THEME_PREFERENCE
    )

    /** Saves the light, dark or system theme. */
    fun setThemePreference(preference: String) {
        settingsManager.saveThemePreference(preference)
    }

    val colorThemePreference: StateFlow<String> = settingsManager.colorThemePreferenceFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = settingsManager.getColorThemePreference()
    )

    /** Saves the picked color theme. */
    fun setColorThemePreference(preference: String) {
        settingsManager.saveColorThemePreference(preference)
    }

    val themedTextAndIcons: StateFlow<Boolean> = settingsManager.themedTextAndIconsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = settingsManager.isThemedTextAndIconsEnabled()
    )

    /** Turns the theme color of text and icons on or off. */
    fun setThemedTextAndIcons(enabled: Boolean) {
        settingsManager.saveThemedTextAndIcons(enabled)
    }

    val colorThemeStrength: StateFlow<Int> = settingsManager.colorThemeStrengthFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = settingsManager.getColorThemeStrength()
    )

    /** Saves how strong the color theme is, in percent. */
    fun setColorThemeStrength(strengthPercent: Int) {
        settingsManager.saveColorThemeStrength(strengthPercent)
    }

    val paperTextureEnabled: StateFlow<Boolean> = settingsManager.paperTextureEnabledFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = settingsManager.isPaperTextureEnabled()
    )

    /** Turns the paper texture on or off. */
    fun setPaperTextureEnabled(enabled: Boolean) {
        settingsManager.savePaperTextureEnabled(enabled)
    }

    val paperTextureStrength: StateFlow<Int> = settingsManager.paperTextureStrengthFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = settingsManager.getPaperTextureStrength()
    )

    /** Saves how visible the paper texture is, in percent. */
    fun setPaperTextureStrength(strengthPercent: Int) {
        settingsManager.savePaperTextureStrength(strengthPercent)
    }

    val paperTextureAreas: StateFlow<String> = settingsManager.paperTextureAreasFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = settingsManager.getPaperTextureAreas()
    )

    /** Saves where the paper texture shows. */
    fun setPaperTextureAreas(areas: String) {
        settingsManager.savePaperTextureAreas(areas)
    }

    val fontSizePreference: StateFlow<String> = settingsManager.fontSizePreferenceFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = com.emberr.data.local.prefs.SyncConstants.DEFAULT_FONT_SIZE_PREFERENCE
    )

    /** Saves the picked font size. */
    fun setFontSizePreference(preference: String) {
        settingsManager.saveFontSizePreference(preference)
    }

    val interfaceScalePercent: StateFlow<Int> = settingsManager.interfaceScalePercentFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = settingsManager.getInterfaceScalePercent()
    )

    /** Saves the size of the whole interface and shows it in a toast. */
    fun setInterfaceScalePercent(percent: Int) {
        settingsManager.saveInterfaceScalePercent(percent)
        showInterfaceScaleToast(percent)
    }

    val fontStylePreference: StateFlow<String> = settingsManager.fontStylePreferenceFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = com.emberr.data.local.prefs.SyncConstants.DEFAULT_FONT_STYLE_PREFERENCE
    )

    /** Saves the picked font. */
    fun setFontStylePreference(preference: String) {
        settingsManager.saveFontStylePreference(preference)
    }

    val timeFormatPreference: StateFlow<String> = settingsManager.timeFormatPreferenceFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = settingsManager.getTimeFormatPreference()
    )

    /** Saves whether times show in 12 or 24 hours. */
    fun setTimeFormatPreference(preference: String) {
        settingsManager.saveTimeFormatPreference(preference)
    }

    val firstDayOfWeekPreference: StateFlow<String> = settingsManager.firstDayOfWeekPreferenceFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = settingsManager.getFirstDayOfWeekPreference()
    )

    /** Saves the day that calendar weeks start on. */
    fun setFirstDayOfWeekPreference(preference: String) {
        settingsManager.saveFirstDayOfWeekPreference(preference)
    }

    val topBarFadeStyle: StateFlow<String> = settingsManager.topBarFadeStyleFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = settingsManager.getTopBarFadeStyle()
    )

    /** Saves how content fades under the top bar. */
    fun setTopBarFadeStyle(style: String) {
        settingsManager.saveTopBarFadeStyle(style)
    }

    val topBarFadeProgressive: StateFlow<Boolean> = settingsManager.topBarFadeProgressiveFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = settingsManager.isTopBarFadeProgressive()
    )

    /** Turns the gradual fade under the top bar on or off. */
    fun setTopBarFadeProgressive(enabled: Boolean) {
        settingsManager.saveTopBarFadeProgressive(enabled)
    }

    val subNoteOpenMode: StateFlow<String> = settingsManager.subNoteOpenModeFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = com.emberr.data.local.prefs.SyncConstants.DEFAULT_SUBNOTE_OPEN_MODE
    )

    /** Saves how a note inside a note opens. */
    fun setSubNoteOpenMode(mode: String) {
        settingsManager.saveSubNoteOpenMode(mode)
    }

    val showScrollbar: StateFlow<Boolean> = settingsManager.showScrollbarFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = settingsManager.isShowScrollbarEnabled()
    )

    /** Shows or hides the scrollbar. */
    fun setShowScrollbar(enabled: Boolean) {
        settingsManager.saveShowScrollbar(enabled)
    }

    val dailyNotesEnabled: StateFlow<Boolean> = settingsManager.dailyNotesEnabledFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = settingsManager.isDailyNotesEnabled()
    )

    /** Turns daily notes on or off. */
    fun setDailyNotesEnabled(enabled: Boolean) {
        settingsManager.saveDailyNotesEnabled(enabled)
    }

    val startOnHome: StateFlow<Boolean> = settingsManager.startOnHomeFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = settingsManager.isStartOnHomeEnabled()
    )

    /** Picks whether the app opens on Home instead of the daily note. */
    fun setStartOnHome(enabled: Boolean) {
        settingsManager.saveStartOnHome(enabled)
    }

    val micButtonVisible: StateFlow<Boolean> = settingsManager.micButtonVisibleFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = settingsManager.isMicButtonVisible()
    )

    /** Shows or hides the microphone button. */
    fun setMicButtonVisible(visible: Boolean) {
        settingsManager.saveMicButtonVisible(visible)
    }

    val dailyQuoteVisible: StateFlow<Boolean> = settingsManager.dailyQuoteVisibleFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = settingsManager.isDailyQuoteVisible()
    )

    /** Shows or hides the daily quote. */
    fun setDailyQuoteVisible(visible: Boolean) {
        settingsManager.saveDailyQuoteVisible(visible)
    }

    val automaticLinksEnabled: StateFlow<Boolean> = settingsManager.automaticLinksEnabledFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = settingsManager.isAutomaticLinksEnabled()
    )

    /** Turns automatic links on or off. */
    fun setAutomaticLinksEnabled(enabled: Boolean) {
        settingsManager.saveAutomaticLinksEnabled(enabled)
    }

    val enabledPlugins: StateFlow<Set<Plugin>> = pluginSettingsRepository.enabledPlugins

    /** Turns a plugin on or off; the switch syncs to the user's other devices. */
    fun setPluginEnabled(plugin: Plugin, isEnabled: Boolean) {
        launchPluginChangeOnAppScope(failureMessage = null) { pluginSettingsRepository.saveEnabled(plugin, isEnabled) }
    }

    /** Clears what one plugin saved on every device; its switch stays as it is, and a toast says so when the reset fails. */
    fun resetPlugin(plugin: Plugin) {
        launchPluginChangeOnAppScope(failureMessage = Res.string.settings_plugin_reset_failed) { pluginDataReset.reset(plugin) }
    }

    /** Runs a plugin change that outlives the Settings screen, and shows failureMessage as a toast if the change fails. */
    private fun launchPluginChangeOnAppScope(failureMessage: StringResource?, change: suspend () -> Unit) {
        // Runs the change on the app scope, so leaving Settings right away doesn't stop it halfway.
        appScope.launch {
            try {
                change()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (e: Exception) {
                e.printStackTrace()
                if (failureMessage != null) {
                    val message = getString(failureMessage)
                    withContext(Dispatchers.Main) { showNativeToast(message) }
                }
            }
        }
    }

    val hiddenOverviewSections: StateFlow<Set<String>> = settingsManager.hiddenOverviewSectionsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = settingsManager.getHiddenOverviewSections()
    )

    /** Shows or hides one section of the overview on Home. */
    fun setOverviewSectionVisible(section: OverviewSection, isVisible: Boolean) {
        val hiddenStorageKeys = settingsManager.getHiddenOverviewSections()
        settingsManager.saveHiddenOverviewSections(
            if (isVisible) hiddenStorageKeys - section.storageKey else hiddenStorageKeys + section.storageKey
        )
    }

    val customWindowFrameEnabled: StateFlow<Boolean> =
        settingsManager.customWindowFrameEnabledFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = settingsManager.isCustomWindowFrameEnabled()
        )

    /** Turns the app's own window frame on or off. */
    fun setCustomWindowFrameEnabled(enabled: Boolean) {
        settingsManager.saveCustomWindowFrameEnabled(enabled)
    }

    val autoHideTitleBar: StateFlow<Boolean> = settingsManager.autoHideTitleBarFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = settingsManager.isAutoHideTitleBarEnabled()
    )

    /** Turns hiding the title bar by itself on or off. */
    fun setAutoHideTitleBar(enabled: Boolean) {
        settingsManager.saveAutoHideTitleBar(enabled)
    }

    val panelBorderEnabled: StateFlow<Boolean> = settingsManager.panelBorderEnabledFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = settingsManager.isPanelBorderEnabled()
    )

    /** Shows or hides the border around the panels. */
    fun setPanelBorderEnabled(enabled: Boolean) {
        settingsManager.savePanelBorderEnabled(enabled)
    }

    val panelBorderWidth: StateFlow<Float> = settingsManager.panelBorderWidthFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = settingsManager.getPanelBorderWidth()
    )

    /** Saves how thick the panel border is. */
    fun setPanelBorderWidth(width: Float) {
        settingsManager.savePanelBorderWidth(width)
    }

    val aiFeaturesDisabled: StateFlow<Boolean> = settingsManager.aiFeaturesDisabledFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = settingsManager.isAiFeaturesDisabled()
    )

    private val _isPurgingAiData = MutableStateFlow(false)
    val isPurgingAiData: StateFlow<Boolean> = _isPurgingAiData.asStateFlow()

    private val _aiPurgeResultMessage = MutableStateFlow<String?>(null)
    val aiPurgeResultMessage: StateFlow<String?> = _aiPurgeResultMessage.asStateFlow()

    /** Forgets the message about removed AI data once it was shown. */
    fun consumeAiPurgeResultMessage() {
        _aiPurgeResultMessage.value = null
    }

    /** Turns AI features on, or off together with the data they saved. */
    fun setAiFeaturesDisabled(disabled: Boolean) {
        if (!disabled) {
            disableAiFeaturesUseCase.enableAiFeatures()
            return
        }
        if (_isPurgingAiData.value) return

        _isPurgingAiData.value = true
        // Removes the AI data, even when the user leaves settings meanwhile.
        appScope.launch {
            try {
                val report = disableAiFeaturesUseCase.execute()
                _aiPurgeResultMessage.value = describePurgeResult(report)
            } catch (e: Exception) {
                _aiPurgeResultMessage.value = getString(Res.string.settings_ai_purge_failed, e.message.toString())
            } finally {
                _isPurgingAiData.value = false
            }
        }
    }

    /** Erases everything on this device and says so when it fails. */
    fun clearAllData() {
        // Erases the app data and reports a failure.
        viewModelScope.launch {
            if (!eraseAllAppData()) {
                showNativeToast(getString(Res.string.settings_clear_data_failed))
            }
        }
    }

    private val _isErasingCloudData = MutableStateFlow(false)
    val isErasingCloudData: StateFlow<Boolean> = _isErasingCloudData.asStateFlow()

    private val _cloudEraseErrorMessage = MutableStateFlow<String?>(null)
    val cloudEraseErrorMessage: StateFlow<String?> = _cloudEraseErrorMessage.asStateFlow()

    /** Forgets the message about a failed erase once it was shown. */
    fun consumeCloudEraseErrorMessage() {
        _cloudEraseErrorMessage.value = null
    }

    /** Erases the synced data and this device after checking the password. */
    fun eraseCloudDataAndThisDevice(password: String) {
        if (_isErasingCloudData.value || password.isEmpty()) return
        _isErasingCloudData.value = true
        _cloudEraseErrorMessage.value = null
        // Erases the cloud data and this device, even when the user leaves settings meanwhile.
        appScope.launch {
            val result = try {
                cloudEraser(password)
            } catch (error: Exception) {
                CloudEraseResult.NothingErased(error)
            }
            _cloudEraseErrorMessage.value = cloudEraseErrorMessage(result)
            if (result != CloudEraseResult.Erased) _isErasingCloudData.value = false
        }
    }

    /** Explains why erasing the cloud data failed; the server address shows only in debug builds. */
    private suspend fun cloudEraseErrorMessage(result: CloudEraseResult): String? = when (result) {
        CloudEraseResult.Erased -> null
        CloudEraseResult.ThisDeviceNotCleared ->
            getString(Res.string.settings_erase_cloud_device_not_cleared)
        is CloudEraseResult.NothingErased -> when (val error = result.error) {
            is CloudApiException -> when (error.code) {
                CloudApiErrorCode.INVALID_PASSWORD -> getString(Res.string.settings_erase_cloud_incorrect_password)
                CloudApiErrorCode.TOO_MANY_REQUESTS -> getString(Res.string.settings_erase_cloud_too_many_tries)
                CloudApiErrorCode.INVALID_TOKEN -> getString(Res.string.settings_erase_cloud_signed_out)
                else -> getString(Res.string.settings_erase_cloud_something_went_wrong)
            }
            is CloudServerUnreachableException -> if (isDebugBuild) {
                getString(Res.string.settings_erase_cloud_address_unreachable, settingsManager.getCloudServerAddress())
            } else {
                getString(Res.string.settings_erase_cloud_unreachable)
            }
            else -> getString(Res.string.settings_erase_cloud_something_went_wrong)
        }
    }

    /** Says how much space removing the AI data freed or which files are left. */
    private suspend fun describePurgeResult(report: AiPurgeReport): String {
        val blockedPaths = report.undeletablePaths + report.survivingPaths
        return when {
            blockedPaths.isNotEmpty() ->
                getPluralString(
                    Res.plurals.settings_ai_purge_files_left,
                    blockedPaths.size,
                    formatByteSize(report.bytesFreed),
                    blockedPaths.size,
                    blockedPaths.joinToString(", ") { it.substringAfterLast('/') }
                )
            report.bytesFreed > 0L -> getString(Res.string.settings_ai_purge_freed, formatByteSize(report.bytesFreed))
            else -> getString(Res.string.settings_ai_purge_nothing_to_remove)
        }
    }
}