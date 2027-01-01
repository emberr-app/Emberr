// The app settings that each platform saves on the device.
package com.emberr.data.local.prefs

import kotlinx.coroutines.flow.Flow

/** Reads and saves the user's preferences, with one implementation per platform. */
interface SettingsManager {
    val activeSpaceIdFlow: Flow<String>
    fun getActiveSpaceId(): String
    fun saveActiveSpaceId(spaceId: String)

    val sortTypeFlow: Flow<String>
    val sortOrderFlow: Flow<String>

    fun saveSortSettings(type: String, order: String)

    /** Returns the desktop tabs last open in a space, or an empty text when it has none saved. */
    fun getOpenDesktopTabs(spaceId: String): String

    /** Saves the desktop tabs open in a space. */
    fun saveOpenDesktopTabs(spaceId: String, openTabs: String)

    fun homeSectionExpandedFlow(sectionKey: String): Flow<Boolean>
    fun isHomeSectionExpanded(sectionKey: String): Boolean
    fun saveHomeSectionExpanded(sectionKey: String, expanded: Boolean)

    fun getExpandedFolderIdsJson(): String
    fun saveExpandedFolderIdsJson(json: String)

    fun getTableLayoutJson(blockId: String): String?
    fun saveTableLayoutJson(blockId: String, json: String)

    fun getCoverImagePosition(noteId: String, coverImagePath: String): Float?
    fun saveCoverImagePosition(noteId: String, coverImagePath: String, position: Float)
    /** Returns how far left (0) or right (1) a cover image is moved, or null when it was never moved sideways. */
    fun getCoverImageHorizontalPosition(noteId: String, coverImagePath: String): Float?
    /** Saves how far left (0) or right (1) a cover image is moved. */
    fun saveCoverImageHorizontalPosition(noteId: String, coverImagePath: String, position: Float)

    fun getCanvasViewPositionJson(canvasNoteId: String): String?
    fun saveCanvasViewPositionJson(canvasNoteId: String, json: String)
    fun getCanvasIdsWithSavedViewPosition(): Set<String>
    fun removeCanvasViewPosition(canvasNoteId: String)
    fun isCanvasDotGridVisible(canvasNoteId: String): Boolean
    fun saveCanvasDotGridVisible(canvasNoteId: String, isVisible: Boolean)
    fun getCanvasToolSettingsJson(toolName: String): String?
    fun saveCanvasToolSettingsJson(toolName: String, json: String)

    fun getPasswordGeneratorOptionsJson(): String?
    fun savePasswordGeneratorOptionsJson(json: String)

    /** The saved name of the Tasks screen's grouping, or null when none was chosen yet. */
    fun getTasksGroupingName(): String?
    /** Saves the name of the grouping chosen on the Tasks screen. */
    fun saveTasksGroupingName(name: String)

    fun getLastPushedTimestamp(): Long
    fun saveLastPushedTimestamp(timestamp: Long)
    fun getLastFetchedTimestamp(): Long
    fun saveLastFetchedTimestamp(timestamp: Long)
    fun getOrCreateLanSyncDesktopId(): String
    fun getLastSyncedDesktopId(): String
    fun saveLastSyncedDesktopId(desktopId: String)
    fun getLanLastSyncTimestamp(): Long
    fun saveLanLastSyncTimestamp(timestamp: Long)

    fun getSelfHostLastSyncTimestamp(): Long
    fun saveSelfHostLastSyncTimestamp(timestamp: Long)

    fun getSelfHostSupportsETags(): Boolean?
    fun saveSelfHostSupportsETags(supports: Boolean?)

    fun getSelfHostManifestEtag(): String?
    fun saveSelfHostManifestEtag(etag: String?)

    fun getSelfHostSyncNetwork(): String
    fun saveSelfHostSyncNetwork(choice: String)

    /** The address saved for debug builds; requests use cloudServerAddressToUse instead. */
    fun getCloudServerAddress(): String
    /** Saves the address typed into the address box of debug builds. */
    fun saveCloudServerAddress(address: String)

    /** True once a beta tester unlocked Emberr Cloud here; it stays on this device and is never synced. */
    fun isCloudUnlocked(): Boolean
    /** Remembers that Emberr Cloud is unlocked on this device. */
    fun saveCloudUnlocked()

    /** The signed-in email to show at startup, before the saved sign-in is read; null while signed out. */
    fun getCloudShownEmail(): String?
    /** Replaces the email to show at startup, or removes it when null. */
    fun saveCloudShownEmail(email: String?)

    /** The record of which credential key ids Emberr Cloud has; it never holds key values. */
    fun getCloudCredentialKeyIdsRecord(): String?
    /** Replaces the record of which credential key ids Emberr Cloud has. */
    fun saveCloudCredentialKeyIdsRecord(record: String)

    fun getSyncAuthToken(): String
    fun saveSyncAuthToken(token: String)

    fun getSyncIpAddress(): String
    fun saveSyncIpAddress(ip: String)

    fun getSyncPort(): Int
    fun saveSyncPort(port: Int)

    fun getSyncEncryptionKey(): String
    fun saveSyncEncryptionKey(key: String)

    fun isSyncPairingConfirmed(): Boolean
    fun saveSyncPairingConfirmed(confirmed: Boolean)

    fun clearSyncPairing()

    // Automatic Backups
    val autoBackupEnabledFlow: Flow<Boolean>
    val backupFrequencyFlow: Flow<String>
    val backupDirectoryUriFlow: Flow<String?>

    fun saveAutoBackupEnabled(enabled: Boolean)
    fun saveBackupFrequency(frequency: String)
    fun saveBackupDirectory(uriString: String)
    val backupTimeFlow: Flow<String>
    val backupDayFlow: Flow<String>
    fun saveBackupTime(time: String)
    fun saveBackupDay(day: String)

    // desktop panel resize
    val desktopSidebarWidthFlow: Flow<Float>
    fun saveDesktopSidebarWidth(width: Float)

    /** The page width of all text files, or null while they use the note width. */
    val textFileWidthFlow: Flow<Float?>

    /** Returns the page width of all text files, or null while they use the note width. */
    fun getTextFileWidth(): Float?

    /** Saves the page width of all text files. */
    fun saveTextFileWidth(width: Float)
    fun isDesktopSidebarVisible(): Boolean
    fun saveDesktopSidebarVisible(visible: Boolean)
    fun isCalendarSidePanelVisible(): Boolean
    fun saveCalendarSidePanelVisible(visible: Boolean)

    // Remembers which calendar view (day/3-day/week/month) was last selected.
    val calendarViewModeFlow: Flow<String>
    fun saveCalendarViewMode(mode: String)

    // Appearance
    val themePreferenceFlow: Flow<String>
    fun saveThemePreference(preference: String)

    val colorThemePreferenceFlow: Flow<String>
    fun getColorThemePreference(): String
    fun saveColorThemePreference(preference: String)

    val themedTextAndIconsFlow: Flow<Boolean>
    fun isThemedTextAndIconsEnabled(): Boolean
    fun saveThemedTextAndIcons(enabled: Boolean)

    val colorThemeStrengthFlow: Flow<Int>
    fun getColorThemeStrength(): Int
    fun saveColorThemeStrength(strengthPercent: Int)

    val paperTextureEnabledFlow: Flow<Boolean>
    fun isPaperTextureEnabled(): Boolean
    fun savePaperTextureEnabled(enabled: Boolean)

    val paperTextureStrengthFlow: Flow<Int>
    fun getPaperTextureStrength(): Int
    fun savePaperTextureStrength(strengthPercent: Int)

    val paperTextureAreasFlow: Flow<String>
    fun getPaperTextureAreas(): String
    fun savePaperTextureAreas(areas: String)

    val fontSizePreferenceFlow: Flow<String>
    fun saveFontSizePreference(preference: String)

    val interfaceScalePercentFlow: Flow<Int>
    fun getInterfaceScalePercent(): Int
    fun saveInterfaceScalePercent(percent: Int)

    val fontStylePreferenceFlow: Flow<String>
    fun saveFontStylePreference(preference: String)

    val timeFormatPreferenceFlow: Flow<String>
    fun getTimeFormatPreference(): String
    fun saveTimeFormatPreference(preference: String)

    fun getAppLanguageTag(): String
    fun saveAppLanguageTag(languageTag: String)

    val firstDayOfWeekPreferenceFlow: Flow<String>
    fun getFirstDayOfWeekPreference(): String
    fun saveFirstDayOfWeekPreference(preference: String)

    val locationSuggestionsEnabledFlow: Flow<Boolean>
    fun isLocationSuggestionsEnabled(): Boolean
    fun saveLocationSuggestionsEnabled(enabled: Boolean)

    val topBarFadeStyleFlow: Flow<String>
    fun getTopBarFadeStyle(): String
    fun saveTopBarFadeStyle(style: String)

    val topBarFadeProgressiveFlow: Flow<Boolean>
    fun isTopBarFadeProgressive(): Boolean
    fun saveTopBarFadeProgressive(enabled: Boolean)

    val subNoteOpenModeFlow: Flow<String>
    fun saveSubNoteOpenMode(mode: String)

    val desktopNoteWidthFlow: Flow<Float>
    fun getDesktopNoteWidth(): Float
    fun saveDesktopNoteWidth(width: Float)

    /** The widths that single notes keep for themselves on Desktop, by note id. */
    val ownNoteWidthsFlow: Flow<Map<String, Float>>
    /** The widths that single notes keep for themselves right now, by note id. */
    fun getOwnNoteWidths(): Map<String, Float>
    /** Saves a width that only this note uses. */
    fun saveOwnNoteWidth(noteId: String, width: Float)
    /** Removes one note's own width, for a note that was deleted for good. */
    fun removeOwnNoteWidth(noteId: String)
    /** Removes every note's own width so all notes use the shared note width. */
    fun clearOwnNoteWidths()

    val showScrollbarFlow: Flow<Boolean>
    fun isShowScrollbarEnabled(): Boolean
    fun saveShowScrollbar(enabled: Boolean)

    val dailyNotesEnabledFlow: Flow<Boolean>
    fun isDailyNotesEnabled(): Boolean
    fun saveDailyNotesEnabled(enabled: Boolean)

    val startOnHomeFlow: Flow<Boolean>
    fun isStartOnHomeEnabled(): Boolean
    fun saveStartOnHome(enabled: Boolean)

    val micButtonVisibleFlow: Flow<Boolean>
    fun isMicButtonVisible(): Boolean
    fun saveMicButtonVisible(visible: Boolean)

    val dailyQuoteVisibleFlow: Flow<Boolean>
    fun isDailyQuoteVisible(): Boolean
    fun saveDailyQuoteVisible(visible: Boolean)

    val automaticLinksEnabledFlow: Flow<Boolean>
    fun isAutomaticLinksEnabled(): Boolean
    fun saveAutomaticLinksEnabled(enabled: Boolean)

    val hiddenOverviewSectionsFlow: Flow<Set<String>>
    fun getHiddenOverviewSections(): Set<String>
    fun saveHiddenOverviewSections(storageKeys: Set<String>)

    val hiddenCalendarCategoriesFlow: Flow<Set<String>>
    fun getHiddenCalendarCategories(): Set<String>
    fun saveHiddenCalendarCategories(visibilityKeys: Set<String>)

    fun isBirthdayRemindersEnabled(): Boolean

    fun getBirthdayReminderMinuteOfDay(): Int

    fun getScheduledBirthdayReminderIds(): Set<String>
    fun saveScheduledBirthdayReminderIds(reminderIds: Set<String>)

    val keyboardToolbarItemsFlow: Flow<String>
    fun getKeyboardToolbarItems(): String
    fun saveKeyboardToolbarItems(savedValue: String)

    val customWindowFrameEnabledFlow: Flow<Boolean>
    fun isCustomWindowFrameEnabled(): Boolean
    fun saveCustomWindowFrameEnabled(enabled: Boolean)

    val autoHideTitleBarFlow: Flow<Boolean>
    fun isAutoHideTitleBarEnabled(): Boolean
    fun saveAutoHideTitleBar(enabled: Boolean)

    val panelBorderEnabledFlow: Flow<Boolean>
    fun isPanelBorderEnabled(): Boolean
    fun savePanelBorderEnabled(enabled: Boolean)

    val panelBorderWidthFlow: Flow<Float>
    fun getPanelBorderWidth(): Float
    fun savePanelBorderWidth(width: Float)

    val automaticUpdateCheckEnabledFlow: Flow<Boolean>
    fun isAutomaticUpdateCheckEnabled(): Boolean
    fun saveAutomaticUpdateCheckEnabled(enabled: Boolean)

    fun isAppLockEnabled(): Boolean
    fun saveAppLockEnabled(enabled: Boolean)
    fun getAppLockDelay(): String
    fun saveAppLockDelay(delayName: String)
    fun isScreenSecurityEnabled(): Boolean
    fun saveScreenSecurityEnabled(enabled: Boolean)

    // AI generation
    val aiGenerationModeFlow: Flow<String>
    fun saveAiGenerationMode(mode: String)

    val selectedExternalAiProviderFlow: Flow<String>
    fun saveSelectedExternalAiProvider(provider: String)

    val knowledgeModeFlow: Flow<String>
    fun saveKnowledgeMode(mode: String)

    val maxOutputTokensFlow: Flow<Int>
    fun saveMaxOutputTokens(tokens: Int)

    val localContextLengthFlow: Flow<Int>
    fun saveLocalContextLength(tokens: Int)

    fun getInstalledLocalModelsJson(): String
    fun saveInstalledLocalModelsJson(json: String)

    fun getSelectedLocalModelFileName(): String
    fun saveSelectedLocalModelFileName(fileName: String)

    val aiFeaturesDisabledFlow: Flow<Boolean>
    fun isAiFeaturesDisabled(): Boolean
    fun saveAiFeaturesDisabled(disabled: Boolean)

    val bookmarkCategoryOrderJsonFlow: Flow<String>
    fun getBookmarkCategoryOrderJson(): String
    fun saveBookmarkCategoryOrderJson(json: String)

    val favoriteNoteOrderJsonFlow: Flow<String>
    fun getFavoriteNoteOrderJson(): String
    fun saveFavoriteNoteOrderJson(json: String)

    val hasCompletedOnboardingFlow: Flow<Boolean>
    fun isOnboardingCompleted(): Boolean
    fun saveOnboardingCompleted(completed: Boolean)

    fun getLastUpdatePeekVersion(): String
    fun saveLastUpdatePeekVersion(version: String)

    fun isMediaReferenceListBuilt(): Boolean
    fun saveMediaReferenceListBuilt(built: Boolean)

    fun isSampleNotesSeeded(): Boolean
    fun saveSampleNotesSeeded(seeded: Boolean)

    fun getSeededTemplateNoteIds(): Set<String>
    fun saveSeededTemplateNoteIds(noteIds: Set<String>)
}