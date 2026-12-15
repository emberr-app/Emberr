// Desktop navigation: which panes are open on the right, and whether the Settings dialog is showing.
package com.emberr.presentation.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.domain.util.system.isDebugBuild
import com.emberr.presentation.settings.home.SettingsSubPage
import kotlinx.datetime.LocalDate

@Stable
internal class DesktopNavigationState(
    val splitState: DesktopSplitState,
    private val settingsManager: SettingsManager,
    private val selectDailyDate: (LocalDate) -> Unit,
    isDailyNotesEnabled: Boolean,
    selectedDailyDate: LocalDate
) {
    var isDailyNotesEnabled by mutableStateOf(isDailyNotesEnabled)
    var selectedDailyDate by mutableStateOf(selectedDailyDate)
    var isPeeking by mutableStateOf(false)
    var isSettingsOpen by mutableStateOf(false)
        private set
    var settingsSubPage by mutableStateOf<SettingsSubPage?>(null)
        private set
    private var focusedPane: DetailPane? by splitState::focusedPane
    private var paneUnderWhatsNew by mutableStateOf<DetailPane?>(null)
    private var hasRestored = false

    private val paneAfterClosing: DetailPane
        get() = if (isDailyNotesEnabled) DetailPane.Daily(selectedDailyDate) else DetailPane.Empty

    fun showPane(pane: DetailPane) {
        focusedPane = pane
    }

    fun openInSplitViewAction(pane: DetailPane, isPartOfSelection: Boolean = false): (() -> Unit)? {
        if (isPartOfSelection || !splitState.canAddPane(pane)) return null
        return {
            if (pane is DetailPane.Daily) selectDailyDate(pane.date)
            splitState.addPane(pane, shouldFocusNewPane = false)
            isPeeking = false
        }
    }

    fun openDaily(date: LocalDate) {
        selectDailyDate(date)
        focusedPane = DetailPane.Daily(date)
        isPeeking = false
    }

    fun openNote(noteId: String) {
        val notePane = DetailPane.Note(noteId)
        if (splitState.isSplit && splitState.canAddPane(notePane)) splitState.addPane(notePane, shouldFocusNewPane = true)
        else focusedPane = notePane
        isPeeking = false
    }

    fun openSubNote(noteId: String) {
        splitState.exitSplitAndShow(DetailPane.Note(noteId))
        isPeeking = false
    }

    fun closeFocusedPane() {
        if (splitState.isSplit) splitState.closePane(splitState.focusedIndex)
        else focusedPane = paneAfterClosing
    }

    fun closePane(pane: DetailPane) {
        val paneIndex = splitState.panes.indexOf(pane)
        when {
            paneIndex < 0 -> Unit
            splitState.isSplit -> splitState.closePane(paneIndex)
            else -> focusedPane = paneAfterClosing
        }
    }

    /** Opens the Settings dialog on its home page or on the given sub-page. */
    fun openSettings(subPage: SettingsSubPage? = null) {
        showSettingsSubPage(subPage)
        isSettingsOpen = true
        isPeeking = false
    }

    /** Switches the open Settings dialog to a sub-page, or to its home page when null; Emberr Cloud only exists in debug builds. */
    fun showSettingsSubPage(subPage: SettingsSubPage?) {
        val isHiddenCloudPage = subPage == SettingsSubPage.EMBERR_CLOUD && !isDebugBuild
        settingsSubPage = if (isHiddenCloudPage) null else subPage
    }

    /** Hides the Settings dialog. */
    fun closeSettings() {
        isSettingsOpen = false
    }

    /** Closes the Settings dialog and shows What's New in place of the focused pane. */
    fun openWhatsNew() {
        isSettingsOpen = false
        if (focusedPane != DetailPane.WhatsNew) {
            paneUnderWhatsNew = focusedPane
            focusedPane = DetailPane.WhatsNew
        }
    }

    fun closeWhatsNew() {
        val paneToShowAgain = paneUnderWhatsNew
        paneUnderWhatsNew = null
        if (paneToShowAgain != null && focusedPane == DetailPane.WhatsNew) focusedPane = paneToShowAgain
        else closePane(DetailPane.WhatsNew)
    }

    /** Steps the Settings dialog back to the parent of the open sub-page. */
    fun goBackFromSettingsSubPage() {
        val openSubPage = settingsSubPage ?: return
        settingsSubPage = openSubPage.parentPage
    }

    /** Escape steps back one Settings sub-page, then closes the Settings dialog. */
    fun goBackOrCloseSettings() {
        if (settingsSubPage != null) goBackFromSettingsSubPage() else closeSettings()
    }

    fun saveOpenedState() {
        splitState.encodeOpenedState()?.let { openedState -> settingsManager.saveLastOpenedDesktopState(openedState) }
    }

    fun restoreOnce(savedState: String, today: LocalDate, restorablePane: (DetailPane) -> DetailPane) {
        if (hasRestored) return
        val savedSplit = decodeSavedSplitLayout(savedState, today)
        val restorableSplitPanes = savedSplit?.panes.orEmpty().filter { pane -> restorablePane(pane) == pane }
        if (savedSplit != null && restorableSplitPanes.size >= 2) {
            splitState.restoreSplit(savedSplit.keepingOnly(restorableSplitPanes))
        } else {
            val decoded = when {
                savedSplit != null -> restorableSplitPanes.firstOrNull() ?: savedSplit.focusedPane
                savedState.isBlank() -> DetailPane.Daily(today)
                else -> decodeDetailPane(savedState, today)
            }
            focusedPane = restorablePane(decoded)
        }
        splitState.panes
            .filterIsInstance<DetailPane.Daily>()
            .firstOrNull()
            ?.let { dailyPane -> selectDailyDate(dailyPane.date) }
        hasRestored = true
    }
}

@Composable
internal fun rememberDesktopNavigationState(
    settingsManager: SettingsManager,
    isDailyNotesEnabled: Boolean,
    selectedDailyDate: LocalDate,
    isSidebarVisible: Boolean,
    onSelectDailyDate: (LocalDate) -> Unit
): DesktopNavigationState {
    val splitState = rememberDesktopSplitState()
    val currentOnSelectDailyDate by rememberUpdatedState(onSelectDailyDate)
    val navigation = remember(splitState, settingsManager) {
        DesktopNavigationState(
            splitState = splitState,
            settingsManager = settingsManager,
            selectDailyDate = { date -> currentOnSelectDailyDate(date) },
            isDailyNotesEnabled = isDailyNotesEnabled,
            selectedDailyDate = selectedDailyDate
        )
    }
    SideEffect {
        navigation.isDailyNotesEnabled = isDailyNotesEnabled
        navigation.selectedDailyDate = selectedDailyDate
    }

    LaunchedEffect(splitState.panes, splitState.focusedIndex) {
        navigation.saveOpenedState()
    }

    LaunchedEffect(isDailyNotesEnabled) {
        if (isDailyNotesEnabled) return@LaunchedEffect
        if (splitState.focusedPane is DetailPane.Daily) splitState.focusedPane = DetailPane.Empty
        splitState.closeUnfocusedPanesWhere { pane -> pane is DetailPane.Daily }
    }

    LaunchedEffect(isSidebarVisible) {
        if (isSidebarVisible) navigation.isPeeking = false
    }

    // Routes Escape to the Settings dialog first, then to What's New.
    LaunchedEffect(Unit) {
        DesktopEscapeKeyBus.presses.collect {
            when {
                navigation.isSettingsOpen -> navigation.goBackOrCloseSettings()
                splitState.focusedPane == DetailPane.WhatsNew -> navigation.closeWhatsNew()
            }
        }
    }

    return navigation
}
