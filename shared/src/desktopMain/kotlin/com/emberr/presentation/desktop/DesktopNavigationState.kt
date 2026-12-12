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

    fun openWhatsNew() {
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

    fun goBackFromSettingsSubPage() {
        val openSubPage = focusedPane.settingsSubPage() ?: return
        focusedPane = openSubPage.parentPage.toDetailPane()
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

    LaunchedEffect(Unit) {
        DesktopEscapeKeyBus.presses.collect {
            if (splitState.focusedPane == DetailPane.WhatsNew) navigation.closeWhatsNew()
            else navigation.goBackFromSettingsSubPage()
        }
    }

    return navigation
}
