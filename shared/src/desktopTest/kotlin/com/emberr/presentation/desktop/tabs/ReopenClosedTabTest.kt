// Checks which tabs come back when a closed desktop tab is opened again.
package com.emberr.presentation.desktop.tabs

import com.emberr.presentation.desktop.DetailPane
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Tests reopening closed tabs. */
class ReopenClosedTabTest {

    private val noteA = DetailPane.Note("note-a")
    private val noteB = DetailPane.Note("note-b")

    /** Opens both notes and the calendar, each in its own tab. */
    private fun threeOpenTabs(): DesktopTabsState = DesktopTabsState().apply {
        openTab(noteA)
        openTab(noteB)
        openTab(DetailPane.Calendar)
        closeTab(tabs.first(), paneWhenNoTabIsLeft = DetailPane.Empty)
    }

    /** A closed tab returns to its old place, and comes to the screen. */
    @Test
    fun aClosedTabReturnsToItsOldPlace() {
        val tabsState = threeOpenTabs()
        tabsState.closeTab(tabsState.tabs[1], paneWhenNoTabIsLeft = DetailPane.Empty)

        tabsState.reopenLastClosedTab()

        assertEquals(
            listOf(listOf(noteA), listOf(noteB), listOf(DetailPane.Calendar)),
            tabsState.tabs.map { tab -> tab.splitState.panes }
        )
        assertEquals(tabsState.tabs[1], tabsState.activeTab)
    }

    /** A note moved to the trash must not come back as a tab. */
    @Test
    fun aTrashedNoteDoesNotComeBack() {
        val tabsState = threeOpenTabs()
        tabsState.closeTab(tabsState.tabs[1], paneWhenNoTabIsLeft = DetailPane.Empty)

        tabsState.forgetClosedPanes { pane -> pane == noteB }

        assertNull(tabsState.reopenLastClosedTab())
    }
}
