// Desktop navigation: which tabs and panes are open on the right, and how screens open in them, with or without tabs.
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
import androidx.compose.ui.geometry.Offset
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.domain.util.eventbus.AiEventBus
import com.emberr.presentation.desktop.tabs.DesktopTab
import com.emberr.presentation.desktop.tabs.DesktopTabDragState
import com.emberr.presentation.desktop.tabs.DesktopTabsState
import com.emberr.presentation.desktop.tabs.SavedTabs
import com.emberr.presentation.desktop.tabs.TabShortcut
import com.emberr.presentation.desktop.tabs.encodeOpenTabs
import com.emberr.presentation.settings.home.SettingsSubPage
import kotlinx.datetime.LocalDate

/** A screen that opens once the tabs of its space are loaded. */
private class WaitingPane(val pane: DetailPane, val spaceId: String)

/** Opens, switches and closes the tabs and panes, and holds the Settings dialog above them. */
@Stable
internal class DesktopNavigationState(
    private val settingsManager: SettingsManager,
    private val selectDailyDate: (LocalDate) -> Unit,
    areTabsOn: Boolean,
    isDailyNotesEnabled: Boolean,
    today: LocalDate,
    activeSpaceId: String
) {
    /** Whether the Tabs plugin is on; when it is off, the active tab is the page and the other tabs stay hidden. */
    var areTabsOn by mutableStateOf(areTabsOn)
    var isDailyNotesEnabled by mutableStateOf(isDailyNotesEnabled)
    var today by mutableStateOf(today)

    /** The space the sidebar shows; the tabs follow a moment later, once they are loaded. */
    var activeSpaceId by mutableStateOf(activeSpaceId)
    var isPeeking by mutableStateOf(false)
    val settingsDialog = DesktopSettingsDialogState()

    /** The space the open tabs belong to, or null until the first tabs are loaded. */
    var spaceIdOfTabs by mutableStateOf<String?>(null)
        private set
    val hasLoadedTabs: Boolean get() = spaceIdOfTabs != null

    /** True while the open tabs still belong to the space that was left. */
    private val isSwitchingSpace: Boolean get() = hasLoadedTabs && spaceIdOfTabs != activeSpaceId

    /** True when the tabs of the space on screen are loaded, so a screen can open in them. */
    val areTabsReady: Boolean get() = hasLoadedTabs && !isSwitchingSpace
    private var waitingPane: WaitingPane? = null

    private val tabsState = DesktopTabsState()
    private var tabUnderWhatsNew: DesktopTab? = null
    private var paneUnderWhatsNew: DetailPane? = null

    val tabs: List<DesktopTab> get() = tabsState.tabs
    val activeTab: DesktopTab get() = tabsState.activeTab

    /** The paths of the text files in the open tabs. */
    val textFilePathsInTabs: Set<String>
        get() = tabs.flatMap { tab -> tab.splitState.panes }.textFilePaths()
    val canReopenClosedTab: Boolean get() = tabsState.canReopenClosedTab

    /** The panes of the tab on screen. */
    val splitState: DesktopSplitState get() = activeTab.splitState

    /** Goes to the tab that already shows this screen, or opens it in its own tab. */
    private fun showInOwnTab(pane: DetailPane) {
        val tabWithPane = tabsState.tabShowing(pane)
        when {
            tabWithPane != null -> {
                tabWithPane.splitState.focusedPane = pane
                tabsState.activate(tabWithPane)
            }
            activeTab.isEmpty -> splitState.focusedPane = pane
            else -> tabsState.openTab(pane)
        }
    }

    /** Replaces the focused pane with this screen, or puts a note beside the others in a split that has room. */
    private fun showInPage(pane: DetailPane) {
        val fitsInSplit = pane is DetailPane.Note && splitState.isSplit && splitState.canAddPane(pane)
        if (fitsInSplit) splitState.addPane(pane, shouldFocusNewPane = true) else splitState.focusedPane = pane
    }

    /** Returns the action that adds a screen beside the open ones, or null when it can't be added. */
    fun openInSplitViewAction(pane: DetailPane, isPartOfSelection: Boolean = false): (() -> Unit)? {
        if (isPartOfSelection || isSwitchingSpace || !splitState.canAddPane(pane)) return null
        return {
            if (pane is DetailPane.Daily) selectDailyDate(pane.date)
            splitState.addPane(pane, shouldFocusNewPane = false)
            isPeeking = false
        }
    }

    /** Opens a screen in its own tab, or in the page when tabs are off; while the space is switching, it opens once the tabs of the entered space are loaded. */
    fun openPane(pane: DetailPane) {
        isPeeking = false
        if (isSwitchingSpace) {
            waitingPane = WaitingPane(pane, activeSpaceId)
        } else {
            openInLoadedTabs(pane)
        }
    }

    /** Opens a screen as soon as the tabs of this space are loaded, for a space that is about to be entered. */
    fun openPaneAfterEntering(spaceId: String, pane: DetailPane) {
        isPeeking = false
        waitingPane = WaitingPane(pane, spaceId)
    }

    /** Shows a day of the daily page. */
    fun openDaily(date: LocalDate) = openPane(DetailPane.Daily(date))

    /** Shows a note. */
    fun openNote(noteId: String) = openPane(DetailPane.Note(noteId))

    /** Shows a screen in its own tab or in the page, and moves the daily page to the day of a daily one. */
    private fun openInLoadedTabs(pane: DetailPane) {
        if (pane is DetailPane.Daily) selectDailyDate(pane.date)
        if (areTabsOn) showInOwnTab(pane) else showInPage(pane)
    }

    /** Opens the screen that waited for the tabs of this space. */
    private fun openWaitingPane() {
        val waiting = waitingPane ?: return
        if (waiting.spaceId != spaceIdOfTabs) return
        waitingPane = null
        openInLoadedTabs(waiting.pane)
    }

    /** Brings a tab to the screen. */
    fun selectTab(tab: DesktopTab) = tabsState.activate(tab)

    /** Closes a tab; closing the last one opens today, or an empty tab when daily notes are off. */
    fun closeTab(tab: DesktopTab) {
        val isLastTab = tabs.size == 1
        if (isLastTab && isDailyNotesEnabled) selectDailyDate(today)
        tabsState.closeTab(tab, paneWhenNoTabIsLeft = startPane())
    }

    /** Closes every tab except this one, and shows it. */
    fun closeOtherTabs(tab: DesktopTab) {
        selectTab(tab)
        tabs.filter { openTab -> openTab != tab }.forEach(::closeTab)
    }

    /** Closes every tab, which leaves only today, or an empty tab when daily notes are off. */
    fun closeAllTabs() {
        tabs.forEach(::closeTab)
    }

    /** Closes the tabs before this one, and shows it when the tab on screen was among them. */
    fun closeTabsToTheLeftOf(tab: DesktopTab) {
        val tabsToClose = tabs.take(tabs.indexOf(tab))
        if (activeTab in tabsToClose) selectTab(tab)
        tabsToClose.forEach(::closeTab)
    }

    /** Closes the tabs after this one, and shows it when the tab on screen was among them. */
    fun closeTabsToTheRightOf(tab: DesktopTab) {
        val tabsToClose = tabs.drop(tabs.indexOf(tab) + 1)
        if (activeTab in tabsToClose) selectTab(tab)
        tabsToClose.forEach(::closeTab)
    }

    /** Opens the last closed tab again, and moves the daily page to the day it showed. */
    fun reopenClosedTab() {
        val reopenedTab = tabsState.reopenLastClosedTab() ?: return
        reopenedTab.splitState.dailyPane?.let { dailyPane -> selectDailyDate(dailyPane.date) }
        isPeeking = false
    }

    /** Moves a tab to another place in the tab bar. */
    fun moveTab(tab: DesktopTab, newIndex: Int) = tabsState.moveTab(tab, newIndex)

    /** Finds where a dragged tab would land in the open page, or null when it can't be added there. */
    fun splitTargetFor(tab: DesktopTab, cursorInWindow: Offset): SplitDropTarget? {
        val pane = tab.splitState.focusedPane
        val canBeAdded = pane != null &&
            !tab.isEmpty &&
            !activeTab.isEmpty &&
            !tab.splitState.isSplit &&
            splitState.panes.none { openPane -> openPane.isSameScreenAs(pane) }
        return if (canBeAdded) splitState.dropTargetAt(cursorInWindow) else null
    }

    /** Finds where the tab held by the mouse would land in the page, or null when none is held over it. */
    fun dropTargetOf(dragState: DesktopTabDragState): SplitDropTarget? {
        val draggedTab = dragState.draggedTab
        if (draggedTab == null || !dragState.isDragging) return null
        return splitTargetFor(draggedTab, dragState.cursorInWindow)
    }

    /** Puts a dragged tab into the page on screen, and returns false when it was not dropped there. */
    fun dropTabIntoPage(tab: DesktopTab, cursorInWindow: Offset): Boolean {
        val target = splitTargetFor(tab, cursorInWindow) ?: return false
        return tabsState.moveIntoActiveTab(tab, target)
    }

    /** Does what a pressed tab shortcut asks for. */
    fun runTabShortcut(shortcut: TabShortcut) {
        when (shortcut) {
            TabShortcut.Close -> closeTab(activeTab)
            TabShortcut.ReopenClosed -> reopenClosedTab()
            TabShortcut.ShowNext -> tabsState.activateTabAfter(places = 1)
            TabShortcut.ShowPrevious -> tabsState.activateTabAfter(places = -1)
            TabShortcut.ShowLast -> tabsState.activateTabAt(tabs.lastIndex)
            is TabShortcut.ShowAt -> tabsState.activateTabAt(shortcut.index)
        }
    }

    /** Closes this pane in the tab on screen. */
    fun closePane(pane: DetailPane) = closePaneIn(activeTab, pane)

    /** Closes every pane that matches, in all tabs, and keeps it from being opened again. */
    fun closePanesWhere(shouldClose: (DetailPane) -> Boolean) {
        tabs.forEach { tab ->
            tab.splitState.panes.filter(shouldClose).forEach { pane -> closePaneIn(tab, pane) }
        }
        tabsState.forgetClosedPanes(shouldClose)
        val rememberedPane = paneUnderWhatsNew
        if (rememberedPane != null && shouldClose(rememberedPane)) paneUnderWhatsNew = null
    }

    /** Keeps every daily pane on the day the daily page shows. */
    fun moveDailyPanesTo(date: LocalDate) {
        tabs.forEach { tab -> tab.splitState.moveDailyPaneTo(date) }
    }

    /** Closes a pane, and its tab when it was the only pane there; without tabs, the page goes back to today. */
    private fun closePaneIn(tab: DesktopTab, pane: DetailPane) {
        val paneIndex = tab.splitState.panes.indexOf(pane)
        when {
            paneIndex < 0 -> Unit
            tab.splitState.isSplit -> tab.splitState.closePane(paneIndex)
            !areTabsOn && tab == activeTab -> showStartPage()
            else -> closeTab(tab)
        }
    }

    /** Shows today in the page, or nothing when daily notes are off. */
    private fun showStartPage() {
        if (isDailyNotesEnabled) selectDailyDate(today)
        splitState.focusedPane = startPane()
    }

    /** Closes the tabs that repeat the page, for when tabs are turned on. */
    fun closeTabsRepeatingPage() = tabsState.closeTabsRepeatingActiveTab()

    /** The screen of a tab that opens when no other tab is left. */
    private fun startPane(): DetailPane = if (isDailyNotesEnabled) DetailPane.Daily(today) else DetailPane.Empty

    /** Opens the Settings dialog on its home page or on the given sub-page. */
    fun openSettings(subPage: SettingsSubPage? = null) {
        settingsDialog.open(subPage)
        isPeeking = false
    }

    /** Closes the Settings dialog and shows What's New. */
    fun openWhatsNew() {
        settingsDialog.close()
        if (splitState.focusedPane == DetailPane.WhatsNew) return
        tabUnderWhatsNew = activeTab
        paneUnderWhatsNew = splitState.focusedPane
        openPane(DetailPane.WhatsNew)
    }

    /** Closes What's New and goes back to the tab or screen it was opened from. */
    fun closeWhatsNew() {
        if (areTabsOn) returnToTabUnderWhatsNew() else returnToPaneUnderWhatsNew()
        tabUnderWhatsNew = null
        paneUnderWhatsNew = null
    }

    /** Closes the What's New tab and shows the tab it was opened from. */
    private fun returnToTabUnderWhatsNew() {
        closePanesWhere { pane -> pane == DetailPane.WhatsNew }
        tabUnderWhatsNew?.let(tabsState::activate)
    }

    /** Shows the screen What's New replaced, or the start page when that screen is gone. */
    private fun returnToPaneUnderWhatsNew() {
        val paneToShowAgain = paneUnderWhatsNew
        if (paneToShowAgain != null && splitState.focusedPane == DetailPane.WhatsNew) {
            splitState.focusedPane = paneToShowAgain
        } else {
            closePanesWhere { pane -> pane == DetailPane.WhatsNew }
        }
    }

    /** Saves the open tabs for their space, once its tabs are loaded. */
    fun saveOpenedState() {
        val spaceId = spaceIdOfTabs ?: return
        tabsState.encodeOpenTabs()?.let { openTabs -> settingsManager.saveOpenDesktopTabs(spaceId, openTabs) }
    }

    /** Shows the first tabs after the app starts, and keeps a screen that was opened while they loaded. */
    fun showFirstTabs(spaceId: String, savedTabs: SavedTabs) {
        val paneOpenedWhileLoading = splitState.focusedPane
        tabsState.restore(savedTabs.orOneTabWith(startPane()))
        spaceIdOfTabs = spaceId
        val savedDate = tabs.firstNotNullOfOrNull { tab -> tab.splitState.dailyPane?.date }
        if (savedDate != null) selectDailyDate(savedDate)
        paneOpenedWhileLoading?.let(::openInLoadedTabs)
        openWaitingPane()
    }

    /** Swaps the open tabs for those of another space; the daily page stays on the day it shows. */
    fun switchToTabsOf(spaceId: String, savedTabs: SavedTabs, shownDailyDate: LocalDate) {
        saveOpenedState()
        tabsState.restore(savedTabs.orOneTabWith(startPane()))
        spaceIdOfTabs = spaceId
        paneUnderWhatsNew = null
        moveDailyPanesTo(shownDailyDate)
        openWaitingPane()
    }
}

/** Creates the desktop navigation and keeps it in step with the settings, the shown day and Escape. */
@Composable
internal fun rememberDesktopNavigationState(
    settingsManager: SettingsManager,
    areTabsOn: Boolean,
    isDailyNotesEnabled: Boolean,
    selectedDailyDate: LocalDate,
    today: LocalDate,
    activeSpaceId: String,
    isSidebarVisible: Boolean,
    onSelectDailyDate: (LocalDate) -> Unit
): DesktopNavigationState {
    val currentOnSelectDailyDate by rememberUpdatedState(onSelectDailyDate)
    val navigation = remember(settingsManager) {
        DesktopNavigationState(
            settingsManager = settingsManager,
            selectDailyDate = { date -> currentOnSelectDailyDate(date) },
            areTabsOn = areTabsOn,
            isDailyNotesEnabled = isDailyNotesEnabled,
            today = today,
            activeSpaceId = activeSpaceId
        )
    }
    // Passes the latest values on, for actions that run between two draws.
    SideEffect {
        navigation.areTabsOn = areTabsOn
        navigation.isDailyNotesEnabled = isDailyNotesEnabled
        navigation.today = today
        navigation.activeSpaceId = activeSpaceId
    }

    val openPanes = navigation.tabs.map { tab -> tab.splitState.panes to tab.splitState.focusedIndex }
    // Saves the tabs whenever one opens, closes, changes or comes to the screen.
    LaunchedEffect(openPanes, navigation.activeTab, navigation.spaceIdOfTabs) {
        navigation.saveOpenedState()
    }

    // Leaves only one tab for each screen when tabs are turned on.
    LaunchedEffect(areTabsOn) {
        if (areTabsOn) navigation.closeTabsRepeatingPage()
    }

    // Closes the daily panes when daily notes are turned off.
    LaunchedEffect(isDailyNotesEnabled) {
        if (!isDailyNotesEnabled) navigation.closePanesWhere { pane -> pane is DetailPane.Daily }
    }

    // Moves the daily tab along when the daily page goes to another day, such as at midnight.
    LaunchedEffect(selectedDailyDate) {
        navigation.moveDailyPanesTo(selectedDailyDate)
    }

    // Tells the AI chat which note is on screen, also when a tab with a loaded note comes back.
    LaunchedEffect(navigation.splitState.focusedPane) {
        when (val pane = navigation.splitState.focusedPane) {
            is DetailPane.Note -> AiEventBus.activeNoteId = pane.noteId
            is DetailPane.Daily -> AiEventBus.activeNoteId = pane.date.toString()
            else -> Unit
        }
    }

    // Hides the peek sidebar once the real one is visible.
    LaunchedEffect(isSidebarVisible) {
        if (isSidebarVisible) navigation.isPeeking = false
    }

    // Routes Escape to the Settings dialog first, then to What's New.
    LaunchedEffect(Unit) {
        DesktopEscapeKeyBus.presses.collect {
            when {
                navigation.settingsDialog.isOpen -> navigation.settingsDialog.goBackOrClose()
                navigation.splitState.focusedPane == DetailPane.WhatsNew -> navigation.closeWhatsNew()
            }
        }
    }

    return navigation
}
