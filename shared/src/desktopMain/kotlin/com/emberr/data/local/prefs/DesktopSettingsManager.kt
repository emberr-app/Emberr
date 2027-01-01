// Saves app settings on Desktop in a preferences file and the secret store.
package com.emberr.data.local.prefs

import com.emberr.core.desktop.CustomWindowFrameDefault
import com.emberr.core.desktop.DesktopAppStorage
import com.emberr.core.security.secrets.DesktopSecretStore
import com.emberr.core.security.secrets.SecretNamespace
import com.emberr.data.local.room.entity.DEFAULT_SPACE_ID
import com.emberr.domain.sync.defaultSyncPortFor
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Keeps settings in a plain file and secret values in the password store. */
class DesktopSettingsManager(private val secretStore: DesktopSecretStore) : SettingsManager {
    // Standard unencrypted preferences for basic app state, stored alongside the
    // database and media so that removing the app folder resets the app completely.
    private val prefs = DesktopPreferenceStore(
        storageDirectory = DesktopAppStorage.emberrDirectory
    )

    private val _activeSpaceId = MutableStateFlow(prefs.get(SyncConstants.KEY_ACTIVE_SPACE_ID, DEFAULT_SPACE_ID))

    override val activeSpaceIdFlow: Flow<String> = _activeSpaceId

    override fun getActiveSpaceId(): String = _activeSpaceId.value

    override fun saveActiveSpaceId(spaceId: String) {
        prefs.put(SyncConstants.KEY_ACTIVE_SPACE_ID, spaceId)
        _activeSpaceId.value = spaceId
    }

    private val _sortType = MutableStateFlow(prefs.get(SyncConstants.KEY_SORT_TYPE, SyncConstants.DEFAULT_SORT_TYPE))
    private val _sortOrder = MutableStateFlow(prefs.get(SyncConstants.KEY_SORT_ORDER, SyncConstants.DEFAULT_SORT_ORDER))
    private val _desktopSidebarWidth = MutableStateFlow(prefs.getFloat("KEY_DESKTOP_SIDEBAR_WIDTH", 340f))

    override val sortTypeFlow: Flow<String> = _sortType
    override val sortOrderFlow: Flow<String> = _sortOrder

    override fun saveSortSettings(type: String, order: String) {
        prefs.put(SyncConstants.KEY_SORT_TYPE, type)
        prefs.put(SyncConstants.KEY_SORT_ORDER, order)
        _sortType.value = type
        _sortOrder.value = order
    }

    /** Reads the tabs of a space; the screen saved for all spaces together stands in until the first save. */
    override fun getOpenDesktopTabs(spaceId: String): String =
        prefs.getOrNull(SyncConstants.KEY_OPEN_DESKTOP_TABS_PREFIX + spaceId)
            ?: prefs.get(SyncConstants.KEY_LAST_OPENED_STATE, "")

    /** Saves the tabs of a space and drops the screen saved for all spaces, so no other space opens it. */
    override fun saveOpenDesktopTabs(spaceId: String, openTabs: String) {
        prefs.put(SyncConstants.KEY_OPEN_DESKTOP_TABS_PREFIX + spaceId, openTabs)
        if (prefs.getOrNull(SyncConstants.KEY_LAST_OPENED_STATE) != null) prefs.remove(SyncConstants.KEY_LAST_OPENED_STATE)
    }

    private val homeSectionExpandedStates = mutableMapOf<String, MutableStateFlow<Boolean>>()

    private fun homeSectionExpandedState(sectionKey: String): MutableStateFlow<Boolean> =
        synchronized(homeSectionExpandedStates) {
            homeSectionExpandedStates.getOrPut(sectionKey) {
                MutableStateFlow(
                    prefs.getBoolean(
                        SyncConstants.KEY_HOME_SECTION_EXPANDED_PREFIX + sectionKey,
                        SyncConstants.DEFAULT_HOME_SECTION_EXPANDED
                    )
                )
            }
        }

    override fun homeSectionExpandedFlow(sectionKey: String): Flow<Boolean> = homeSectionExpandedState(sectionKey)

    override fun isHomeSectionExpanded(sectionKey: String): Boolean = homeSectionExpandedState(sectionKey).value

    override fun saveHomeSectionExpanded(sectionKey: String, expanded: Boolean) {
        prefs.putBoolean(SyncConstants.KEY_HOME_SECTION_EXPANDED_PREFIX + sectionKey, expanded)
        homeSectionExpandedState(sectionKey).value = expanded
    }

    override fun getExpandedFolderIdsJson(): String =
        prefs.get(
            SyncConstants.KEY_EXPANDED_FOLDER_IDS_JSON,
            SyncConstants.DEFAULT_EXPANDED_FOLDER_IDS_JSON
        )

    override fun saveExpandedFolderIdsJson(json: String) {
        prefs.put(SyncConstants.KEY_EXPANDED_FOLDER_IDS_JSON, json)
    }

    override fun getTableLayoutJson(blockId: String): String? =
        prefs.getOrNull(SyncConstants.KEY_TABLE_LAYOUT_PREFIX + blockId)

    override fun saveTableLayoutJson(blockId: String, json: String) {
        prefs.put(SyncConstants.KEY_TABLE_LAYOUT_PREFIX + blockId, json)
    }

    override fun getCoverImagePosition(noteId: String, coverImagePath: String): Float? =
        prefs.getOrNull(SyncConstants.coverImagePositionKey(noteId, coverImagePath))?.toFloatOrNull()

    override fun saveCoverImagePosition(noteId: String, coverImagePath: String, position: Float) {
        prefs.putFloat(SyncConstants.coverImagePositionKey(noteId, coverImagePath), position)
    }

    /** Reads how far sideways a cover image is moved, or null when it never was. */
    override fun getCoverImageHorizontalPosition(noteId: String, coverImagePath: String): Float? =
        prefs.getOrNull(SyncConstants.coverImageHorizontalPositionKey(noteId, coverImagePath))?.toFloatOrNull()

    /** Saves how far sideways a cover image is moved. */
    override fun saveCoverImageHorizontalPosition(noteId: String, coverImagePath: String, position: Float) {
        prefs.putFloat(SyncConstants.coverImageHorizontalPositionKey(noteId, coverImagePath), position)
    }

    override fun getCanvasViewPositionJson(canvasNoteId: String): String? =
        prefs.getOrNull(SyncConstants.KEY_CANVAS_VIEW_POSITION_PREFIX + canvasNoteId)

    override fun saveCanvasViewPositionJson(canvasNoteId: String, json: String) {
        prefs.put(SyncConstants.KEY_CANVAS_VIEW_POSITION_PREFIX + canvasNoteId, json)
    }

    override fun getCanvasIdsWithSavedViewPosition(): Set<String> =
        prefs.keys()
            .filter { it.startsWith(SyncConstants.KEY_CANVAS_VIEW_POSITION_PREFIX) }
            .mapTo(HashSet()) { it.removePrefix(SyncConstants.KEY_CANVAS_VIEW_POSITION_PREFIX) }

    override fun removeCanvasViewPosition(canvasNoteId: String) {
        prefs.remove(SyncConstants.KEY_CANVAS_VIEW_POSITION_PREFIX + canvasNoteId)
    }

    override fun isCanvasDotGridVisible(canvasNoteId: String): Boolean =
        prefs.getBoolean(SyncConstants.KEY_CANVAS_DOT_GRID_VISIBLE_PREFIX + canvasNoteId, true)

    override fun saveCanvasDotGridVisible(canvasNoteId: String, isVisible: Boolean) {
        prefs.putBoolean(SyncConstants.KEY_CANVAS_DOT_GRID_VISIBLE_PREFIX + canvasNoteId, isVisible)
    }

    override fun getCanvasToolSettingsJson(toolName: String): String? =
        prefs.getOrNull(SyncConstants.KEY_CANVAS_TOOL_SETTINGS_PREFIX + toolName)

    override fun saveCanvasToolSettingsJson(toolName: String, json: String) {
        prefs.put(SyncConstants.KEY_CANVAS_TOOL_SETTINGS_PREFIX + toolName, json)
    }

    override fun getPasswordGeneratorOptionsJson(): String? =
        prefs.getOrNull(SyncConstants.KEY_PASSWORD_GENERATOR_OPTIONS)

    override fun savePasswordGeneratorOptionsJson(json: String) {
        prefs.put(SyncConstants.KEY_PASSWORD_GENERATOR_OPTIONS, json)
    }

    /** Reads the saved Tasks screen grouping name. */
    override fun getTasksGroupingName(): String? =
        prefs.getOrNull(SyncConstants.KEY_TASKS_GROUPING)

    /** Saves the Tasks screen grouping name. */
    override fun saveTasksGroupingName(name: String) {
        prefs.put(SyncConstants.KEY_TASKS_GROUPING, name)
    }

    override fun getLastPushedTimestamp(): Long {
        return prefs.getLong(SyncConstants.KEY_SYNC_PUSHED_TIMESTAMP, 0L)
    }

    override fun saveLastPushedTimestamp(timestamp: Long) {
        prefs.putLong(SyncConstants.KEY_SYNC_PUSHED_TIMESTAMP, timestamp)
    }

    override fun getLastFetchedTimestamp(): Long {
        return prefs.getLong(SyncConstants.KEY_SYNC_FETCHED_TIMESTAMP, 0L)
    }

    override fun saveLastFetchedTimestamp(timestamp: Long) {
        prefs.putLong(SyncConstants.KEY_SYNC_FETCHED_TIMESTAMP, timestamp)
    }

    @Synchronized
    override fun getOrCreateLanSyncDesktopId(): String {
        prefs.get(SyncConstants.KEY_LAN_SYNC_DESKTOP_ID, "").takeIf { it.isNotBlank() }?.let { return it }
        val newDesktopId = UUID.randomUUID().toString()
        prefs.put(SyncConstants.KEY_LAN_SYNC_DESKTOP_ID, newDesktopId)
        return newDesktopId
    }

    override fun getLastSyncedDesktopId(): String = prefs.get(SyncConstants.KEY_LAST_SYNCED_DESKTOP_ID, "")

    override fun saveLastSyncedDesktopId(desktopId: String) = prefs.put(SyncConstants.KEY_LAST_SYNCED_DESKTOP_ID, desktopId)

    override fun getLanLastSyncTimestamp(): Long = prefs.getLong(SyncConstants.KEY_LAN_LAST_SYNC_TIMESTAMP, 0L)

    override fun saveLanLastSyncTimestamp(timestamp: Long) = prefs.putLong(SyncConstants.KEY_LAN_LAST_SYNC_TIMESTAMP, timestamp)

    override fun getSelfHostLastSyncTimestamp(): Long {
        return prefs.getLong(SyncConstants.KEY_SELF_HOST_SYNC_TIMESTAMP, 0L)
    }

    override fun saveSelfHostLastSyncTimestamp(timestamp: Long) {
        prefs.putLong(SyncConstants.KEY_SELF_HOST_SYNC_TIMESTAMP, timestamp)
    }

    override fun getSelfHostSupportsETags(): Boolean? {
        return when (prefs.getOrNull(SyncConstants.KEY_SELF_HOST_SUPPORTS_ETAGS)) {
            "true" -> true
            "false" -> false
            else -> null
        }
    }

    override fun saveSelfHostSupportsETags(supports: Boolean?) {
        if (supports == null) {
            prefs.remove(SyncConstants.KEY_SELF_HOST_SUPPORTS_ETAGS)
        } else {
            prefs.put(SyncConstants.KEY_SELF_HOST_SUPPORTS_ETAGS, supports.toString())
        }
    }

    override fun getSelfHostManifestEtag(): String? {
        return prefs.getOrNull(SyncConstants.KEY_SELF_HOST_MANIFEST_ETAG)
    }

    override fun saveSelfHostManifestEtag(etag: String?) {
        if (etag == null) {
            prefs.remove(SyncConstants.KEY_SELF_HOST_MANIFEST_ETAG)
        } else {
            prefs.put(SyncConstants.KEY_SELF_HOST_MANIFEST_ETAG, etag)
        }
    }

    override fun getSelfHostSyncNetwork(): String = prefs.get(SyncConstants.KEY_SELF_HOST_SYNC_NETWORK, "")

    override fun saveSelfHostSyncNetwork(choice: String) = prefs.put(SyncConstants.KEY_SELF_HOST_SYNC_NETWORK, choice)

    override fun getCloudServerAddress(): String =
        prefs.get(SyncConstants.KEY_CLOUD_SERVER_ADDRESS, SyncConstants.DEFAULT_DESKTOP_CLOUD_SERVER_ADDRESS)

    override fun saveCloudServerAddress(address: String) = prefs.put(SyncConstants.KEY_CLOUD_SERVER_ADDRESS, address)

    /** Reads the Emberr Cloud unlock from the preferences file. */
    override fun isCloudUnlocked(): Boolean = prefs.getBoolean(SyncConstants.KEY_CLOUD_UNLOCKED, false)

    /** Writes the Emberr Cloud unlock to the preferences file. */
    override fun saveCloudUnlocked() = prefs.putBoolean(SyncConstants.KEY_CLOUD_UNLOCKED, true)

    /** Reads the email to show at startup from the preferences file. */
    override fun getCloudShownEmail(): String? = prefs.getOrNull(SyncConstants.KEY_CLOUD_SHOWN_EMAIL)

    /** Writes the email to show at startup to the preferences file; null removes it. */
    override fun saveCloudShownEmail(email: String?) {
        if (email == null) {
            prefs.remove(SyncConstants.KEY_CLOUD_SHOWN_EMAIL)
        } else {
            prefs.put(SyncConstants.KEY_CLOUD_SHOWN_EMAIL, email)
        }
    }

    /** Reads the record of credential key ids from the preferences file. */
    override fun getCloudCredentialKeyIdsRecord(): String? = prefs.getOrNull(SyncConstants.KEY_CLOUD_CREDENTIAL_KEY_IDS)

    /** Writes the record of credential key ids to the preferences file. */
    override fun saveCloudCredentialKeyIdsRecord(record: String) = prefs.put(SyncConstants.KEY_CLOUD_CREDENTIAL_KEY_IDS, record)

    private fun saveSecureString(account: String, secret: String) {
        secretStore.writeSecret(SecretNamespace.AppSettings, account, secret)
    }

    private fun getSecureString(account: String): String =
        secretStore.readSecret(SecretNamespace.AppSettings, account).orEmpty()

    override fun getSyncAuthToken(): String = getSecureString(SyncConstants.KEY_SYNC_AUTH_TOKEN)
    override fun saveSyncAuthToken(token: String) = saveSecureString(SyncConstants.KEY_SYNC_AUTH_TOKEN, token)

    override fun getSyncEncryptionKey(): String = getSecureString(SyncConstants.KEY_SYNC_ENCRYPTION_KEY)
    override fun saveSyncEncryptionKey(key: String) = saveSecureString(SyncConstants.KEY_SYNC_ENCRYPTION_KEY, key)

    override fun getSyncIpAddress(): String = prefs.get(SyncConstants.KEY_SYNC_IP_ADDRESS, "")
    override fun saveSyncIpAddress(ip: String) = prefs.put(SyncConstants.KEY_SYNC_IP_ADDRESS, ip)

    override fun getSyncPort(): Int = prefs.getInt(SyncConstants.KEY_SYNC_PORT, defaultSyncPortFor(DesktopAppStorage.isDebugBuild))
    override fun saveSyncPort(port: Int) = prefs.putInt(SyncConstants.KEY_SYNC_PORT, port)

    override fun isSyncPairingConfirmed(): Boolean = prefs.getBoolean(SyncConstants.KEY_SYNC_PAIRING_CONFIRMED, false)
    override fun saveSyncPairingConfirmed(confirmed: Boolean) =
        prefs.putBoolean(SyncConstants.KEY_SYNC_PAIRING_CONFIRMED, confirmed)

    override fun clearSyncPairing() {
        secretStore.removeSecret(SecretNamespace.AppSettings, SyncConstants.KEY_SYNC_AUTH_TOKEN)
        secretStore.removeSecret(SecretNamespace.AppSettings, SyncConstants.KEY_SYNC_ENCRYPTION_KEY)
        prefs.put(SyncConstants.KEY_SYNC_IP_ADDRESS, "")
        prefs.putInt(SyncConstants.KEY_SYNC_PORT, defaultSyncPortFor(DesktopAppStorage.isDebugBuild))
        prefs.putBoolean(SyncConstants.KEY_SYNC_PAIRING_CONFIRMED, false)
    }

    // Automatic Backups
    private val _autoBackupEnabled = MutableStateFlow(prefs.getBoolean("KEY_AUTO_BACKUP", false))
    private val _backupFrequency = MutableStateFlow(prefs.get("KEY_BACKUP_FREQ", "Daily"))
    private val _backupDirectoryUri = MutableStateFlow(prefs.get("KEY_BACKUP_DIR", "").takeIf { it.isNotBlank() })
    private val _backupTime = MutableStateFlow(prefs.get("KEY_BACKUP_TIME", "02:00"))
    private val _backupDay = MutableStateFlow(prefs.get("KEY_BACKUP_DAY", "Sunday"))

    override val autoBackupEnabledFlow: Flow<Boolean> = _autoBackupEnabled
    override val backupFrequencyFlow: Flow<String> = _backupFrequency
    override val backupDirectoryUriFlow: Flow<String?> = _backupDirectoryUri
    override val backupTimeFlow: Flow<String> = _backupTime
    override val backupDayFlow: Flow<String> = _backupDay

    override fun saveAutoBackupEnabled(enabled: Boolean) {
        prefs.putBoolean("KEY_AUTO_BACKUP", enabled)
        _autoBackupEnabled.value = enabled
    }

    override fun saveBackupFrequency(frequency: String) {
        prefs.put("KEY_BACKUP_FREQ", frequency)
        _backupFrequency.value = frequency
    }

    override fun saveBackupDirectory(uriString: String) {
        prefs.put("KEY_BACKUP_DIR", uriString)
        _backupDirectoryUri.value = uriString
    }

    override fun saveBackupTime(time: String) {
        prefs.put("KEY_BACKUP_TIME", time)
        _backupTime.value = time
    }

    override fun saveBackupDay(day: String) {
        prefs.put("KEY_BACKUP_DAY", day)
        _backupDay.value = day
    }

    // panel resizing
    override val desktopSidebarWidthFlow: Flow<Float> = _desktopSidebarWidth
    override fun saveDesktopSidebarWidth(width: Float) {
        prefs.putFloat("KEY_DESKTOP_SIDEBAR_WIDTH", width)
        _desktopSidebarWidth.value = width
    }

    private val _textFileWidth = MutableStateFlow(prefs.getOrNull(SyncConstants.KEY_TEXT_FILE_WIDTH)?.toFloatOrNull())
    override val textFileWidthFlow: Flow<Float?> = _textFileWidth

    /** Returns the width read at launch or saved since. */
    override fun getTextFileWidth(): Float? = _textFileWidth.value

    /** Writes the width to the settings file and shows it in every open text file. */
    override fun saveTextFileWidth(width: Float) {
        prefs.putFloat(SyncConstants.KEY_TEXT_FILE_WIDTH, width)
        _textFileWidth.value = width
    }

    override fun isDesktopSidebarVisible(): Boolean = prefs.getBoolean("KEY_DESKTOP_SIDEBAR_VISIBLE", true)
    override fun saveDesktopSidebarVisible(visible: Boolean) {
        prefs.putBoolean("KEY_DESKTOP_SIDEBAR_VISIBLE", visible)
    }
    override fun isCalendarSidePanelVisible(): Boolean = prefs.getBoolean("KEY_CALENDAR_SIDE_PANEL_VISIBLE", true)
    override fun saveCalendarSidePanelVisible(visible: Boolean) {
        prefs.putBoolean("KEY_CALENDAR_SIDE_PANEL_VISIBLE", visible)
    }

    private val _calendarViewMode = MutableStateFlow(
        prefs.get(SyncConstants.KEY_CALENDAR_VIEW_MODE, SyncConstants.DEFAULT_CALENDAR_VIEW_MODE)
    )
    override val calendarViewModeFlow: Flow<String> = _calendarViewMode

    override fun saveCalendarViewMode(mode: String) {
        prefs.put(SyncConstants.KEY_CALENDAR_VIEW_MODE, mode)
        _calendarViewMode.value = mode
    }

    private val _themePreference = MutableStateFlow(
        prefs.get(SyncConstants.KEY_THEME_PREFERENCE, SyncConstants.DEFAULT_THEME_PREFERENCE)
    )
    override val themePreferenceFlow: Flow<String> = _themePreference

    override fun saveThemePreference(preference: String) {
        prefs.put(SyncConstants.KEY_THEME_PREFERENCE, preference)
        _themePreference.value = preference
    }

    private val _colorThemePreference = MutableStateFlow(
        prefs.get(SyncConstants.KEY_COLOR_THEME_PREFERENCE, SyncConstants.DEFAULT_COLOR_THEME_PREFERENCE)
    )
    override val colorThemePreferenceFlow: Flow<String> = _colorThemePreference

    override fun getColorThemePreference(): String = _colorThemePreference.value

    override fun saveColorThemePreference(preference: String) {
        prefs.put(SyncConstants.KEY_COLOR_THEME_PREFERENCE, preference)
        _colorThemePreference.value = preference
    }

    private val _themedTextAndIcons = MutableStateFlow(
        prefs.getBoolean(SyncConstants.KEY_THEMED_TEXT_AND_ICONS, SyncConstants.DEFAULT_THEMED_TEXT_AND_ICONS)
    )
    override val themedTextAndIconsFlow: Flow<Boolean> = _themedTextAndIcons

    override fun isThemedTextAndIconsEnabled(): Boolean = _themedTextAndIcons.value

    override fun saveThemedTextAndIcons(enabled: Boolean) {
        prefs.putBoolean(SyncConstants.KEY_THEMED_TEXT_AND_ICONS, enabled)
        _themedTextAndIcons.value = enabled
    }

    private val _colorThemeStrength = MutableStateFlow(
        prefs.getInt(SyncConstants.KEY_COLOR_THEME_STRENGTH, SyncConstants.DEFAULT_COLOR_THEME_STRENGTH)
    )
    override val colorThemeStrengthFlow: Flow<Int> = _colorThemeStrength

    override fun getColorThemeStrength(): Int = _colorThemeStrength.value

    override fun saveColorThemeStrength(strengthPercent: Int) {
        prefs.putInt(SyncConstants.KEY_COLOR_THEME_STRENGTH, strengthPercent)
        _colorThemeStrength.value = strengthPercent
    }

    private val _paperTextureEnabled = MutableStateFlow(
        prefs.getBoolean(SyncConstants.KEY_PAPER_TEXTURE_ENABLED, SyncConstants.DEFAULT_PAPER_TEXTURE_ENABLED)
    )
    override val paperTextureEnabledFlow: Flow<Boolean> = _paperTextureEnabled

    override fun isPaperTextureEnabled(): Boolean = _paperTextureEnabled.value

    override fun savePaperTextureEnabled(enabled: Boolean) {
        prefs.putBoolean(SyncConstants.KEY_PAPER_TEXTURE_ENABLED, enabled)
        _paperTextureEnabled.value = enabled
    }

    private val _paperTextureStrength = MutableStateFlow(
        prefs.getInt(SyncConstants.KEY_PAPER_TEXTURE_STRENGTH, SyncConstants.DEFAULT_PAPER_TEXTURE_STRENGTH)
    )
    override val paperTextureStrengthFlow: Flow<Int> = _paperTextureStrength

    override fun getPaperTextureStrength(): Int = _paperTextureStrength.value

    override fun savePaperTextureStrength(strengthPercent: Int) {
        prefs.putInt(SyncConstants.KEY_PAPER_TEXTURE_STRENGTH, strengthPercent)
        _paperTextureStrength.value = strengthPercent
    }

    private val _paperTextureAreas = MutableStateFlow(
        prefs.get(SyncConstants.KEY_PAPER_TEXTURE_AREAS, SyncConstants.DEFAULT_PAPER_TEXTURE_AREAS)
    )
    override val paperTextureAreasFlow: Flow<String> = _paperTextureAreas

    override fun getPaperTextureAreas(): String = _paperTextureAreas.value

    override fun savePaperTextureAreas(areas: String) {
        prefs.put(SyncConstants.KEY_PAPER_TEXTURE_AREAS, areas)
        _paperTextureAreas.value = areas
    }

    private val _fontSizePreference = MutableStateFlow(
        prefs.get(SyncConstants.KEY_FONT_SIZE_PREFERENCE, SyncConstants.DEFAULT_FONT_SIZE_PREFERENCE)
    )
    override val fontSizePreferenceFlow: Flow<String> = _fontSizePreference

    override fun saveFontSizePreference(preference: String) {
        prefs.put(SyncConstants.KEY_FONT_SIZE_PREFERENCE, preference)
        _fontSizePreference.value = preference
    }

    private val _interfaceScalePercent = MutableStateFlow(
        prefs.getInt(SyncConstants.KEY_INTERFACE_SCALE_PERCENT, SyncConstants.DEFAULT_INTERFACE_SCALE_PERCENT)
    )
    override val interfaceScalePercentFlow: Flow<Int> = _interfaceScalePercent
    override fun getInterfaceScalePercent(): Int = _interfaceScalePercent.value

    override fun saveInterfaceScalePercent(percent: Int) {
        prefs.putInt(SyncConstants.KEY_INTERFACE_SCALE_PERCENT, percent)
        _interfaceScalePercent.value = percent
    }

    private val _fontStylePreference = MutableStateFlow(
        prefs.get(SyncConstants.KEY_FONT_STYLE_PREFERENCE, SyncConstants.DEFAULT_FONT_STYLE_PREFERENCE)
    )
    override val fontStylePreferenceFlow: Flow<String> = _fontStylePreference

    override fun saveFontStylePreference(preference: String) {
        prefs.put(SyncConstants.KEY_FONT_STYLE_PREFERENCE, preference)
        _fontStylePreference.value = preference
    }

    private val _timeFormatPreference = MutableStateFlow(
        prefs.get(SyncConstants.KEY_TIME_FORMAT_PREFERENCE, SyncConstants.DEFAULT_TIME_FORMAT_PREFERENCE)
    )
    override val timeFormatPreferenceFlow: Flow<String> = _timeFormatPreference

    override fun getTimeFormatPreference(): String = _timeFormatPreference.value

    override fun saveTimeFormatPreference(preference: String) {
        prefs.put(SyncConstants.KEY_TIME_FORMAT_PREFERENCE, preference)
        _timeFormatPreference.value = preference
    }

    override fun getAppLanguageTag(): String = prefs.get(SyncConstants.KEY_APP_LANGUAGE_TAG, "")

    override fun saveAppLanguageTag(languageTag: String) {
        prefs.put(SyncConstants.KEY_APP_LANGUAGE_TAG, languageTag)
    }

    private val _firstDayOfWeekPreference = MutableStateFlow(
        prefs.get(SyncConstants.KEY_FIRST_DAY_OF_WEEK_PREFERENCE, SyncConstants.DEFAULT_FIRST_DAY_OF_WEEK_PREFERENCE)
    )
    override val firstDayOfWeekPreferenceFlow: Flow<String> = _firstDayOfWeekPreference

    override fun getFirstDayOfWeekPreference(): String = _firstDayOfWeekPreference.value

    override fun saveFirstDayOfWeekPreference(preference: String) {
        prefs.put(SyncConstants.KEY_FIRST_DAY_OF_WEEK_PREFERENCE, preference)
        _firstDayOfWeekPreference.value = preference
    }

    private val _locationSuggestionsEnabled = MutableStateFlow(
        prefs.getBoolean(SyncConstants.KEY_LOCATION_SUGGESTIONS_ENABLED, SyncConstants.DEFAULT_LOCATION_SUGGESTIONS_ENABLED)
    )
    override val locationSuggestionsEnabledFlow: Flow<Boolean> = _locationSuggestionsEnabled

    override fun isLocationSuggestionsEnabled(): Boolean = _locationSuggestionsEnabled.value

    override fun saveLocationSuggestionsEnabled(enabled: Boolean) {
        prefs.putBoolean(SyncConstants.KEY_LOCATION_SUGGESTIONS_ENABLED, enabled)
        _locationSuggestionsEnabled.value = enabled
    }

    private val _topBarFadeStyle = MutableStateFlow(
        prefs.get(SyncConstants.KEY_TOP_BAR_FADE_STYLE, SyncConstants.DEFAULT_TOP_BAR_FADE_STYLE)
    )
    override val topBarFadeStyleFlow: Flow<String> = _topBarFadeStyle

    override fun getTopBarFadeStyle(): String = _topBarFadeStyle.value

    override fun saveTopBarFadeStyle(style: String) {
        prefs.put(SyncConstants.KEY_TOP_BAR_FADE_STYLE, style)
        _topBarFadeStyle.value = style
    }

    private val _topBarFadeProgressive = MutableStateFlow(
        prefs.getBoolean(SyncConstants.KEY_TOP_BAR_FADE_PROGRESSIVE, SyncConstants.DEFAULT_TOP_BAR_FADE_PROGRESSIVE)
    )
    override val topBarFadeProgressiveFlow: Flow<Boolean> = _topBarFadeProgressive

    override fun isTopBarFadeProgressive(): Boolean = _topBarFadeProgressive.value

    override fun saveTopBarFadeProgressive(enabled: Boolean) {
        prefs.putBoolean(SyncConstants.KEY_TOP_BAR_FADE_PROGRESSIVE, enabled)
        _topBarFadeProgressive.value = enabled
    }

    private val _subNoteOpenMode = MutableStateFlow(
        prefs.get(SyncConstants.KEY_SUBNOTE_OPEN_MODE, SyncConstants.DEFAULT_SUBNOTE_OPEN_MODE)
    )
    override val subNoteOpenModeFlow: Flow<String> = _subNoteOpenMode

    override fun saveSubNoteOpenMode(mode: String) {
        prefs.put(SyncConstants.KEY_SUBNOTE_OPEN_MODE, mode)
        _subNoteOpenMode.value = mode
    }

    private val _desktopNoteWidth = MutableStateFlow(
        prefs.getFloat(SyncConstants.KEY_DESKTOP_NOTE_WIDTH, SyncConstants.DEFAULT_DESKTOP_NOTE_WIDTH)
    )
    override val desktopNoteWidthFlow: Flow<Float> = _desktopNoteWidth
    override fun getDesktopNoteWidth(): Float = _desktopNoteWidth.value

    override fun saveDesktopNoteWidth(width: Float) {
        prefs.putFloat(SyncConstants.KEY_DESKTOP_NOTE_WIDTH, width)
        _desktopNoteWidth.value = width
    }

    private val _ownNoteWidths = MutableStateFlow(readOwnNoteWidths())
    override val ownNoteWidthsFlow: Flow<Map<String, Float>> = _ownNoteWidths
    /** The own widths read at launch plus every change since, without reading the file again. */
    override fun getOwnNoteWidths(): Map<String, Float> = _ownNoteWidths.value

    /** Writes the note's width to the settings file and adds it to the list screens watch. */
    override fun saveOwnNoteWidth(noteId: String, width: Float) {
        prefs.putFloat(SyncConstants.KEY_OWN_NOTE_WIDTH_PREFIX + noteId, width)
        _ownNoteWidths.update { ownNoteWidths -> ownNoteWidths + (noteId to width) }
    }

    /** Deletes the note's width from the settings file and from the list screens watch. */
    override fun removeOwnNoteWidth(noteId: String) {
        prefs.remove(SyncConstants.KEY_OWN_NOTE_WIDTH_PREFIX + noteId)
        _ownNoteWidths.update { ownNoteWidths -> ownNoteWidths - noteId }
    }

    /** Deletes every note's own width in one write to the settings file. */
    override fun clearOwnNoteWidths() {
        prefs.removeKeysStartingWith(SyncConstants.KEY_OWN_NOTE_WIDTH_PREFIX)
        _ownNoteWidths.value = emptyMap()
    }

    /** Reads every note's own width from the settings file, skipping values that aren't numbers. */
    private fun readOwnNoteWidths(): Map<String, Float> {
        val ownNoteWidths = mutableMapOf<String, Float>()
        for (key in prefs.keys()) {
            if (!key.startsWith(SyncConstants.KEY_OWN_NOTE_WIDTH_PREFIX)) continue
            val savedText = prefs.getOrNull(key) ?: continue
            val width = savedText.toFloatOrNull() ?: continue
            ownNoteWidths[key.removePrefix(SyncConstants.KEY_OWN_NOTE_WIDTH_PREFIX)] = width
        }
        return ownNoteWidths
    }

    private val _showScrollbar = MutableStateFlow(
        prefs.getBoolean(SyncConstants.KEY_SHOW_SCROLLBAR, SyncConstants.DEFAULT_SHOW_SCROLLBAR)
    )
    override val showScrollbarFlow: Flow<Boolean> = _showScrollbar

    override fun isShowScrollbarEnabled(): Boolean = _showScrollbar.value

    override fun saveShowScrollbar(enabled: Boolean) {
        prefs.putBoolean(SyncConstants.KEY_SHOW_SCROLLBAR, enabled)
        _showScrollbar.value = enabled
    }

    private val _dailyNotesEnabled = MutableStateFlow(
        prefs.getBoolean(SyncConstants.KEY_DAILY_NOTES_ENABLED, SyncConstants.DEFAULT_DAILY_NOTES_ENABLED)
    )
    override val dailyNotesEnabledFlow: Flow<Boolean> = _dailyNotesEnabled

    override fun isDailyNotesEnabled(): Boolean = _dailyNotesEnabled.value

    override fun saveDailyNotesEnabled(enabled: Boolean) {
        prefs.putBoolean(SyncConstants.KEY_DAILY_NOTES_ENABLED, enabled)
        _dailyNotesEnabled.value = enabled
    }

    private val _startOnHome = MutableStateFlow(
        prefs.getBoolean(SyncConstants.KEY_START_ON_HOME, SyncConstants.DEFAULT_START_ON_HOME)
    )
    override val startOnHomeFlow: Flow<Boolean> = _startOnHome

    override fun isStartOnHomeEnabled(): Boolean = _startOnHome.value

    override fun saveStartOnHome(enabled: Boolean) {
        prefs.putBoolean(SyncConstants.KEY_START_ON_HOME, enabled)
        _startOnHome.value = enabled
    }

    private val _micButtonVisible = MutableStateFlow(
        prefs.getBoolean(SyncConstants.KEY_MIC_BUTTON_VISIBLE, SyncConstants.DEFAULT_MIC_BUTTON_VISIBLE)
    )
    override val micButtonVisibleFlow: Flow<Boolean> = _micButtonVisible

    override fun isMicButtonVisible(): Boolean = _micButtonVisible.value

    override fun saveMicButtonVisible(visible: Boolean) {
        prefs.putBoolean(SyncConstants.KEY_MIC_BUTTON_VISIBLE, visible)
        _micButtonVisible.value = visible
    }

    private val _dailyQuoteVisible = MutableStateFlow(
        prefs.getBoolean(SyncConstants.KEY_DAILY_QUOTE_VISIBLE, SyncConstants.DEFAULT_DAILY_QUOTE_VISIBLE)
    )
    override val dailyQuoteVisibleFlow: Flow<Boolean> = _dailyQuoteVisible

    override fun isDailyQuoteVisible(): Boolean = _dailyQuoteVisible.value

    override fun saveDailyQuoteVisible(visible: Boolean) {
        prefs.putBoolean(SyncConstants.KEY_DAILY_QUOTE_VISIBLE, visible)
        _dailyQuoteVisible.value = visible
    }

    private val _automaticLinksEnabled = MutableStateFlow(
        prefs.getBoolean(SyncConstants.KEY_AUTOMATIC_LINKS_ENABLED, SyncConstants.DEFAULT_AUTOMATIC_LINKS_ENABLED)
    )
    override val automaticLinksEnabledFlow: Flow<Boolean> = _automaticLinksEnabled

    override fun isAutomaticLinksEnabled(): Boolean = _automaticLinksEnabled.value

    override fun saveAutomaticLinksEnabled(enabled: Boolean) {
        prefs.putBoolean(SyncConstants.KEY_AUTOMATIC_LINKS_ENABLED, enabled)
        _automaticLinksEnabled.value = enabled
    }

    private val _hiddenOverviewSections = MutableStateFlow(
        prefs.get(SyncConstants.KEY_HIDDEN_OVERVIEW_SECTIONS, "")
            .split(",")
            .filter { storageKey -> storageKey.isNotBlank() }
            .toSet()
    )
    override val hiddenOverviewSectionsFlow: Flow<Set<String>> = _hiddenOverviewSections

    override fun getHiddenOverviewSections(): Set<String> = _hiddenOverviewSections.value

    override fun saveHiddenOverviewSections(storageKeys: Set<String>) {
        prefs.put(SyncConstants.KEY_HIDDEN_OVERVIEW_SECTIONS, storageKeys.joinToString(","))
        _hiddenOverviewSections.value = storageKeys
    }

    private val _hiddenCalendarCategories = MutableStateFlow(
        prefs.get(SyncConstants.KEY_HIDDEN_CALENDAR_CATEGORIES, "")
            .split(",")
            .filter { visibilityKey -> visibilityKey.isNotBlank() }
            .toSet()
    )
    override val hiddenCalendarCategoriesFlow: Flow<Set<String>> = _hiddenCalendarCategories

    override fun getHiddenCalendarCategories(): Set<String> = _hiddenCalendarCategories.value

    override fun saveHiddenCalendarCategories(visibilityKeys: Set<String>) {
        prefs.put(SyncConstants.KEY_HIDDEN_CALENDAR_CATEGORIES, visibilityKeys.joinToString(","))
        _hiddenCalendarCategories.value = visibilityKeys
    }

    override fun isBirthdayRemindersEnabled(): Boolean =
        prefs.getBoolean(SyncConstants.KEY_BIRTHDAY_REMINDERS_ENABLED, SyncConstants.DEFAULT_BIRTHDAY_REMINDERS_ENABLED)

    override fun getBirthdayReminderMinuteOfDay(): Int =
        prefs.getInt(SyncConstants.KEY_BIRTHDAY_REMINDER_MINUTE_OF_DAY, SyncConstants.DEFAULT_BIRTHDAY_REMINDER_MINUTE_OF_DAY)

    override fun getScheduledBirthdayReminderIds(): Set<String> =
        prefs.get(SyncConstants.KEY_SCHEDULED_BIRTHDAY_REMINDER_IDS, "")
            .split(",")
            .filter { reminderId -> reminderId.isNotBlank() }
            .toSet()

    override fun saveScheduledBirthdayReminderIds(reminderIds: Set<String>) {
        prefs.put(SyncConstants.KEY_SCHEDULED_BIRTHDAY_REMINDER_IDS, reminderIds.joinToString(","))
    }

    private val _keyboardToolbarItems = MutableStateFlow(
        prefs.get(SyncConstants.KEY_KEYBOARD_TOOLBAR_ITEMS, SyncConstants.DEFAULT_KEYBOARD_TOOLBAR_ITEMS)
    )
    override val keyboardToolbarItemsFlow: Flow<String> = _keyboardToolbarItems

    override fun getKeyboardToolbarItems(): String = _keyboardToolbarItems.value

    override fun saveKeyboardToolbarItems(savedValue: String) {
        prefs.put(SyncConstants.KEY_KEYBOARD_TOOLBAR_ITEMS, savedValue)
        _keyboardToolbarItems.value = savedValue
    }

    private val _customWindowFrameEnabled = MutableStateFlow(
        prefs.getBoolean(
            SyncConstants.KEY_CUSTOM_WINDOW_FRAME,
            CustomWindowFrameDefault.isOnForThisDesktop()
        )
    )
    override val customWindowFrameEnabledFlow: Flow<Boolean> = _customWindowFrameEnabled

    override fun isCustomWindowFrameEnabled(): Boolean = _customWindowFrameEnabled.value

    override fun saveCustomWindowFrameEnabled(enabled: Boolean) {
        prefs.putBoolean(SyncConstants.KEY_CUSTOM_WINDOW_FRAME, enabled)
        _customWindowFrameEnabled.value = enabled
    }

    private val _autoHideTitleBar = MutableStateFlow(
        prefs.getBoolean(
            SyncConstants.KEY_AUTO_HIDE_TITLE_BAR,
            SyncConstants.DEFAULT_AUTO_HIDE_TITLE_BAR
        )
    )
    override val autoHideTitleBarFlow: Flow<Boolean> = _autoHideTitleBar

    override fun isAutoHideTitleBarEnabled(): Boolean = _autoHideTitleBar.value

    override fun saveAutoHideTitleBar(enabled: Boolean) {
        prefs.putBoolean(SyncConstants.KEY_AUTO_HIDE_TITLE_BAR, enabled)
        _autoHideTitleBar.value = enabled
    }

    private val _panelBorderEnabled = MutableStateFlow(
        prefs.getBoolean(SyncConstants.KEY_PANEL_BORDER, SyncConstants.DEFAULT_PANEL_BORDER)
    )
    override val panelBorderEnabledFlow: Flow<Boolean> = _panelBorderEnabled

    override fun isPanelBorderEnabled(): Boolean = _panelBorderEnabled.value

    override fun savePanelBorderEnabled(enabled: Boolean) {
        prefs.putBoolean(SyncConstants.KEY_PANEL_BORDER, enabled)
        _panelBorderEnabled.value = enabled
    }

    private val _panelBorderWidth = MutableStateFlow(
        prefs.getFloat(SyncConstants.KEY_PANEL_BORDER_WIDTH, SyncConstants.DEFAULT_PANEL_BORDER_WIDTH)
    )
    override val panelBorderWidthFlow: Flow<Float> = _panelBorderWidth

    override fun getPanelBorderWidth(): Float = _panelBorderWidth.value

    override fun savePanelBorderWidth(width: Float) {
        prefs.putFloat(SyncConstants.KEY_PANEL_BORDER_WIDTH, width)
        _panelBorderWidth.value = width
    }

    private val _automaticUpdateCheckEnabled = MutableStateFlow(
        prefs.getBoolean(
            SyncConstants.KEY_AUTOMATIC_UPDATE_CHECK,
            SyncConstants.DEFAULT_AUTOMATIC_UPDATE_CHECK
        )
    )
    override val automaticUpdateCheckEnabledFlow: Flow<Boolean> = _automaticUpdateCheckEnabled

    override fun isAutomaticUpdateCheckEnabled(): Boolean = _automaticUpdateCheckEnabled.value

    override fun saveAutomaticUpdateCheckEnabled(enabled: Boolean) {
        prefs.putBoolean(SyncConstants.KEY_AUTOMATIC_UPDATE_CHECK, enabled)
        _automaticUpdateCheckEnabled.value = enabled
    }

    override fun isAppLockEnabled(): Boolean =
        prefs.getBoolean(SyncConstants.KEY_APP_LOCK_ENABLED, SyncConstants.DEFAULT_APP_LOCK_ENABLED)

    override fun saveAppLockEnabled(enabled: Boolean) {
        prefs.putBoolean(SyncConstants.KEY_APP_LOCK_ENABLED, enabled)
    }

    override fun getAppLockDelay(): String =
        prefs.get(SyncConstants.KEY_APP_LOCK_DELAY, SyncConstants.DEFAULT_APP_LOCK_DELAY)

    override fun saveAppLockDelay(delayName: String) {
        prefs.put(SyncConstants.KEY_APP_LOCK_DELAY, delayName)
    }

    override fun isScreenSecurityEnabled(): Boolean =
        prefs.getBoolean(SyncConstants.KEY_SCREEN_SECURITY_ENABLED, SyncConstants.DEFAULT_SCREEN_SECURITY_ENABLED)

    override fun saveScreenSecurityEnabled(enabled: Boolean) {
        prefs.putBoolean(SyncConstants.KEY_SCREEN_SECURITY_ENABLED, enabled)
    }

    private val _aiGenerationMode = MutableStateFlow(
        prefs.get(SyncConstants.KEY_AI_GENERATION_MODE, SyncConstants.DEFAULT_AI_GENERATION_MODE)
    )
    override val aiGenerationModeFlow: Flow<String> = _aiGenerationMode

    override fun saveAiGenerationMode(mode: String) {
        prefs.put(SyncConstants.KEY_AI_GENERATION_MODE, mode)
        _aiGenerationMode.value = mode
    }

    private val _selectedExternalAiProvider = MutableStateFlow(
        prefs.get(SyncConstants.KEY_SELECTED_EXTERNAL_AI_PROVIDER, SyncConstants.DEFAULT_SELECTED_EXTERNAL_AI_PROVIDER)
    )
    override val selectedExternalAiProviderFlow: Flow<String> = _selectedExternalAiProvider

    override fun saveSelectedExternalAiProvider(provider: String) {
        prefs.put(SyncConstants.KEY_SELECTED_EXTERNAL_AI_PROVIDER, provider)
        _selectedExternalAiProvider.value = provider
    }

    private val _knowledgeMode = MutableStateFlow(
        prefs.get(SyncConstants.KEY_KNOWLEDGE_MODE, SyncConstants.DEFAULT_KNOWLEDGE_MODE)
    )
    override val knowledgeModeFlow: Flow<String> = _knowledgeMode

    override fun saveKnowledgeMode(mode: String) {
        prefs.put(SyncConstants.KEY_KNOWLEDGE_MODE, mode)
        _knowledgeMode.value = mode
    }

    private val _maxOutputTokens = MutableStateFlow(
        prefs.getInt(SyncConstants.KEY_MAX_OUTPUT_TOKENS, SyncConstants.DEFAULT_MAX_OUTPUT_TOKENS)
    )
    override val maxOutputTokensFlow: Flow<Int> = _maxOutputTokens

    override fun saveMaxOutputTokens(tokens: Int) {
        prefs.putInt(SyncConstants.KEY_MAX_OUTPUT_TOKENS, tokens)
        _maxOutputTokens.value = tokens
    }

    private val _localContextLength = MutableStateFlow(
        prefs.getInt(SyncConstants.KEY_LOCAL_CONTEXT_LENGTH, SyncConstants.DEFAULT_LOCAL_CONTEXT_LENGTH)
    )
    override val localContextLengthFlow: Flow<Int> = _localContextLength

    override fun saveLocalContextLength(tokens: Int) {
        prefs.putInt(SyncConstants.KEY_LOCAL_CONTEXT_LENGTH, tokens)
        _localContextLength.value = tokens
    }

    override fun getInstalledLocalModelsJson(): String =
        prefs.get(SyncConstants.KEY_INSTALLED_LOCAL_MODELS_JSON, SyncConstants.DEFAULT_INSTALLED_LOCAL_MODELS_JSON)

    override fun saveInstalledLocalModelsJson(json: String) {
        prefs.put(SyncConstants.KEY_INSTALLED_LOCAL_MODELS_JSON, json)
    }

    override fun getSelectedLocalModelFileName(): String =
        prefs.get(SyncConstants.KEY_SELECTED_LOCAL_MODEL_FILE_NAME, "")

    override fun saveSelectedLocalModelFileName(fileName: String) {
        prefs.put(SyncConstants.KEY_SELECTED_LOCAL_MODEL_FILE_NAME, fileName)
    }

    private val _aiFeaturesDisabled = MutableStateFlow(
        prefs.getBoolean(SyncConstants.KEY_AI_FEATURES_DISABLED, SyncConstants.DEFAULT_AI_FEATURES_DISABLED)
    )
    override val aiFeaturesDisabledFlow: Flow<Boolean> = _aiFeaturesDisabled

    override fun isAiFeaturesDisabled(): Boolean = _aiFeaturesDisabled.value

    override fun saveAiFeaturesDisabled(disabled: Boolean) {
        prefs.putBoolean(SyncConstants.KEY_AI_FEATURES_DISABLED, disabled)
        _aiFeaturesDisabled.value = disabled
    }

    private val _bookmarkCategoryOrderJson = MutableStateFlow(
        prefs.get(
            SyncConstants.KEY_BOOKMARK_CATEGORY_ORDER_JSON,
            SyncConstants.DEFAULT_BOOKMARK_CATEGORY_ORDER_JSON
        )
    )
    override val bookmarkCategoryOrderJsonFlow: Flow<String> = _bookmarkCategoryOrderJson

    override fun getBookmarkCategoryOrderJson(): String = _bookmarkCategoryOrderJson.value

    override fun saveBookmarkCategoryOrderJson(json: String) {
        prefs.put(SyncConstants.KEY_BOOKMARK_CATEGORY_ORDER_JSON, json)
        _bookmarkCategoryOrderJson.value = json
    }

    private val _favoriteNoteOrderJson = MutableStateFlow(
        prefs.get(
            SyncConstants.KEY_FAVORITE_NOTE_ORDER_JSON,
            SyncConstants.DEFAULT_FAVORITE_NOTE_ORDER_JSON
        )
    )
    override val favoriteNoteOrderJsonFlow: Flow<String> = _favoriteNoteOrderJson

    override fun getFavoriteNoteOrderJson(): String = _favoriteNoteOrderJson.value

    override fun saveFavoriteNoteOrderJson(json: String) {
        prefs.put(SyncConstants.KEY_FAVORITE_NOTE_ORDER_JSON, json)
        _favoriteNoteOrderJson.value = json
    }

    private val _hasCompletedOnboarding = MutableStateFlow(
        prefs.getBoolean(SyncConstants.KEY_ONBOARDING_COMPLETED, SyncConstants.DEFAULT_ONBOARDING_COMPLETED)
    )
    override val hasCompletedOnboardingFlow: Flow<Boolean> = _hasCompletedOnboarding

    override fun isOnboardingCompleted(): Boolean = _hasCompletedOnboarding.value

    override fun saveOnboardingCompleted(completed: Boolean) {
        prefs.putBoolean(SyncConstants.KEY_ONBOARDING_COMPLETED, completed)
        _hasCompletedOnboarding.value = completed
    }

    override fun getLastUpdatePeekVersion(): String =
        prefs.get(SyncConstants.KEY_LAST_UPDATE_PEEK_VERSION, "")

    override fun saveLastUpdatePeekVersion(version: String) {
        prefs.put(SyncConstants.KEY_LAST_UPDATE_PEEK_VERSION, version)
    }

    private var hasBuiltMediaReferenceList = prefs.getBoolean(
        SyncConstants.KEY_MEDIA_REFERENCE_LIST_BUILT,
        SyncConstants.DEFAULT_MEDIA_REFERENCE_LIST_BUILT
    )

    override fun isMediaReferenceListBuilt(): Boolean = hasBuiltMediaReferenceList

    override fun saveMediaReferenceListBuilt(built: Boolean) {
        prefs.putBoolean(SyncConstants.KEY_MEDIA_REFERENCE_LIST_BUILT, built)
        hasBuiltMediaReferenceList = built
    }

    private var hasSeededSampleNotes = prefs.getBoolean(
        SyncConstants.KEY_SAMPLE_NOTES_SEEDED,
        SyncConstants.DEFAULT_SAMPLE_NOTES_SEEDED
    )

    override fun isSampleNotesSeeded(): Boolean = hasSeededSampleNotes

    override fun saveSampleNotesSeeded(seeded: Boolean) {
        prefs.putBoolean(SyncConstants.KEY_SAMPLE_NOTES_SEEDED, seeded)
        hasSeededSampleNotes = seeded
    }

    override fun getSeededTemplateNoteIds(): Set<String> =
        prefs.get(SyncConstants.KEY_SEEDED_TEMPLATE_NOTE_IDS, "")
            .split(",")
            .filter { noteId -> noteId.isNotBlank() }
            .toSet()

    override fun saveSeededTemplateNoteIds(noteIds: Set<String>) {
        prefs.put(SyncConstants.KEY_SEEDED_TEMPLATE_NOTE_IDS, noteIds.joinToString(","))
    }
}