// Holds the open desktop tabs and which one is on screen; every tab keeps its own split.
package com.emberr.presentation.desktop.tabs

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.emberr.presentation.desktop.DesktopSplitState
import com.emberr.presentation.desktop.DetailPane
import com.emberr.presentation.desktop.SplitDropTarget
import com.emberr.presentation.desktop.isSameScreenAs
import java.util.UUID

private const val MOST_CLOSED_TABS_KEPT = 20

/** One tab: an id that stays the same while it is open, and the panes shown inside it. */
@Stable
internal class DesktopTab {
    val id: String = UUID.randomUUID().toString()
    val splitState = DesktopSplitState()

    /** True while the tab has no real screen, so the next opened screen can use it. */
    val isEmpty: Boolean get() = splitState.panes.all { pane -> pane == DetailPane.Empty }

    /** True when one of the panes shows this screen. */
    fun isShowingScreen(pane: DetailPane): Boolean = splitState.panes.any { openPane -> openPane.isSameScreenAs(pane) }

    /** Closes the matching panes of a split; the last pane always stays. */
    fun closePanesWhere(shouldClose: (DetailPane) -> Boolean) {
        splitState.panes.filter(shouldClose).forEach { pane -> splitState.closePane(splitState.panes.indexOf(pane)) }
    }
}

/** A closed tab with the place it had in the row. */
private class ClosedTab(val tab: DesktopTab, val index: Int)

/** The list of open tabs; there is always at least one. */
@Stable
internal class DesktopTabsState {
    var tabs by mutableStateOf(listOf(DesktopTab()))
        private set
    var activeTab by mutableStateOf(tabs.first())
        private set

    /** The tabs that can be opened again, the last closed one at the end. */
    private var closedTabs by mutableStateOf(emptyList<ClosedTab>())

    val canReopenClosedTab: Boolean get() = closedTabs.any { closedTab -> !isOpenAlready(closedTab.tab) }

    /** Returns the tab that already shows this screen, looking at the active tab first. */
    fun tabShowing(pane: DetailPane): DesktopTab? =
        (listOf(activeTab) + tabs).firstOrNull { tab -> tab.isShowingScreen(pane) }

    /** Brings a tab to the screen. */
    fun activate(tab: DesktopTab) {
        if (tab in tabs) activeTab = tab
    }

    /** Adds a tab with this screen at the end and brings it to the screen. */
    fun openTab(pane: DetailPane) {
        val newTab = tabWith(pane)
        tabs = tabs + newTab
        activeTab = newTab
    }

    /** Closes a tab and shows its neighbour, or a fresh tab with the given screen when none is left. */
    fun closeTab(tab: DesktopTab, paneWhenNoTabIsLeft: DetailPane) {
        val closedIndex = tabs.indexOf(tab)
        if (closedIndex < 0) return
        if (!tab.isEmpty) closedTabs = (closedTabs + ClosedTab(tab, closedIndex)).takeLast(MOST_CLOSED_TABS_KEPT)
        val remainingTabs = tabs - tab
        tabs = remainingTabs.ifEmpty { listOf(tabWith(paneWhenNoTabIsLeft)) }
        if (activeTab == tab) activeTab = tabs[closedIndex.coerceAtMost(tabs.lastIndex)]
    }

    /** Puts the last closed tab back in its old place and returns it; skips screens that are open again already. */
    fun reopenLastClosedTab(): DesktopTab? {
        while (closedTabs.isNotEmpty()) {
            val closedTab = closedTabs.last()
            closedTabs = closedTabs.dropLast(1)
            val tab = closedTab.tab
            if (isOpenAlready(tab)) continue
            val openTabs = tabs.filterNot { openTab -> openTab.isEmpty }
            tabs = openTabs.withTabAt(closedTab.index, tab)
            activeTab = tab
            return tab
        }
        return null
    }

    /** Removes the matching screens from the closed tabs, so they can't be opened again. */
    fun forgetClosedPanes(shouldForget: (DetailPane) -> Boolean) {
        closedTabs.forEach { closedTab -> closedTab.tab.closePanesWhere(shouldForget) }
        closedTabs = closedTabs.filter { closedTab -> closedTab.tab.splitState.panes.none(shouldForget) }
    }

    /** Moves a tab to another place in the row. */
    fun moveTab(tab: DesktopTab, newIndex: Int) {
        if (tab !in tabs || tabs.indexOf(tab) == newIndex) return
        tabs = (tabs - tab).withTabAt(newIndex, tab)
    }

    /** Closes the tabs whose screens are all in the tab on screen too. */
    fun closeTabsRepeatingActiveTab() {
        tabs = tabs.filter { tab ->
            val isRepeated = tab.splitState.panes.all { pane -> activeTab.isShowingScreen(pane) }
            tab == activeTab || !isRepeated
        }
    }

    /** Brings the tab this many places further to the screen, going around at the ends. */
    fun activateTabAfter(places: Int) {
        val index = (tabs.indexOf(activeTab) + places).mod(tabs.size)
        activeTab = tabs[index]
    }

    /** Brings the tab at this place to the screen, when there is one. */
    fun activateTabAt(index: Int) {
        tabs.getOrNull(index)?.let(::activate)
    }

    /** Moves another tab's screen into the split on screen; a screen it replaces gets that tab instead. */
    fun moveIntoActiveTab(tab: DesktopTab, target: SplitDropTarget): Boolean {
        val pane = tab.splitState.focusedPane ?: return false
        val activeSplit = activeTab.splitState
        val replacedPane = if (target is SplitDropTarget.ReplacePane) activeSplit.panes.getOrNull(target.index) else null
        activeSplit.dropPane(pane, target)
        if (!activeSplit.isShowing(pane)) return false
        val shouldKeepTab = replacedPane != null && replacedPane != DetailPane.Empty
        if (shouldKeepTab) tab.splitState.focusedPane = replacedPane else tabs = tabs - tab
        return true
    }

    /** Replaces the open tabs with the saved ones; the saved tabs must not be empty. */
    fun restore(savedTabs: SavedTabs) {
        tabs = savedTabs.layouts.map { layout ->
            DesktopTab().apply { splitState.restoreSplit(layout) }
        }
        activeTab = tabs[savedTabs.activeIndex.coerceIn(tabs.indices)]
        closedTabs = emptyList()
    }

    /** True when the only screen of a closed tab is open in another tab. */
    private fun isOpenAlready(closedTab: DesktopTab): Boolean =
        !closedTab.splitState.isSplit && closedTab.splitState.panes.all { pane -> tabShowing(pane) != null }

    /** Returns the tabs with one more at this place, or at the end when the row is shorter. */
    private fun List<DesktopTab>.withTabAt(index: Int, tab: DesktopTab): List<DesktopTab> {
        val place = index.coerceIn(0, size)
        return take(place) + tab + drop(place)
    }

    /** Creates a tab that shows only this screen. */
    private fun tabWith(pane: DetailPane): DesktopTab = DesktopTab().apply { splitState.focusedPane = pane }
}
