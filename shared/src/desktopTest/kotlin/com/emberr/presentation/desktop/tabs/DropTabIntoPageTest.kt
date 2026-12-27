// Checks that no screen gets lost when a desktop tab is dropped into a split.
package com.emberr.presentation.desktop.tabs

import com.emberr.presentation.desktop.DetailPane
import com.emberr.presentation.desktop.SplitDropTarget
import kotlin.test.Test
import kotlin.test.assertEquals

/** Tests moving one tab into the page of another. */
class DropTabIntoPageTest {

    private val noteA = DetailPane.Note("note-a")
    private val noteB = DetailPane.Note("note-b")
    private val noteC = DetailPane.Note("note-c")

    /** A screen replaced by the dropped tab takes over that tab. */
    @Test
    fun aReplacedScreenMovesToTheDroppedTab() {
        val tabsState = DesktopTabsState()
        tabsState.openTab(noteA)
        val droppedTab = tabsState.activeTab
        tabsState.openTab(noteB)
        tabsState.activeTab.splitState.addPane(noteC, shouldFocusNewPane = false)

        tabsState.moveIntoActiveTab(droppedTab, SplitDropTarget.ReplacePane(index = 1))

        assertEquals(listOf(noteB, noteA), tabsState.activeTab.splitState.panes)
        assertEquals(listOf<DetailPane>(noteC), droppedTab.splitState.panes)
    }
}
