// Checks that open desktop tabs come back after a restart, also from text saved before tabs existed.
package com.emberr.presentation.desktop.tabs

import com.emberr.presentation.desktop.DetailPane
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

/** Tests writing, reading and trimming the saved tabs. */
class SavedTabsTest {

    private val today = LocalDate(2026, 10, 14)

    /** Order, splits and the tab on screen must survive a restart. */
    @Test
    fun savedTabsComeBackWithTheirSplitsAndTheActiveTab() {
        val tabsState = DesktopTabsState()
        tabsState.openTab(DetailPane.Note("note-a"))
        tabsState.openTab(DetailPane.Daily(today))
        tabsState.activeTab.splitState.addPane(DetailPane.Note("note-b"), shouldFocusNewPane = true)
        tabsState.openTab(DetailPane.Calendar)
        tabsState.closeTab(tabsState.tabs.first(), paneWhenNoTabIsLeft = DetailPane.Empty)
        tabsState.activate(tabsState.tabs[1])

        val restoredState = DesktopTabsState()
        restoredState.restore(decodeSavedTabs(tabsState.encodeOpenTabs()!!, today))

        assertEquals(
            listOf(
                listOf(DetailPane.Note("note-a")),
                listOf(DetailPane.Daily(today), DetailPane.Note("note-b")),
                listOf(DetailPane.Calendar)
            ),
            restoredState.tabs.map { tab -> tab.splitState.panes }
        )
        assertEquals(restoredState.tabs[1], restoredState.activeTab)
        assertEquals(DetailPane.Note("note-b"), restoredState.activeTab.splitState.focusedPane)
    }

    /** People updating from a version without tabs keep the screen or split they had open. */
    @Test
    fun textSavedWithoutTabsBecomesOneTab() {
        val singleScreen = decodeSavedTabs("NOTE:note-a", today)
        val split = decodeSavedTabs("SPLIT:1|0.5,0.5|NOTE:note-a|PANEL:CALENDAR", today)

        assertEquals(listOf(listOf(DetailPane.Note("note-a"))), singleScreen.layouts.map { layout -> layout.panes })
        assertEquals(
            listOf(listOf(DetailPane.Note("note-a"), DetailPane.Calendar)),
            split.layouts.map { layout -> layout.panes }
        )
        assertEquals(DetailPane.Calendar, split.layouts.single().focusedPane)
    }

    /** A file name can hold the signs that separate saved tabs and splits. */
    @Test
    fun textFileWithSeparatorsInItsNameComesBack() {
        val textFile = DetailPane.TextFile("/home/me/My notes; 100% done | é+.md")
        val tabsState = DesktopTabsState()
        tabsState.activeTab.splitState.focusedPane = textFile
        tabsState.activeTab.splitState.addPane(DetailPane.Calendar, shouldFocusNewPane = false)

        val savedTabs = decodeSavedTabs(tabsState.encodeOpenTabs()!!, today)

        assertEquals(listOf(textFile, DetailPane.Calendar), savedTabs.layouts.single().panes)
    }

    /** Removing tabs of deleted notes must not move the person to another tab. */
    @Test
    fun droppingADeletedNoteKeepsTheSameTabOnScreen() {
        val savedTabs = decodeSavedTabs("TABS:2;NOTE:gone;SPLIT:0|0.5,0.5|NOTE:gone|NOTE:note-a;PANEL:CALENDAR", today)

        val keptTabs = savedTabs.keepingOnly { pane -> pane != DetailPane.Note("gone") }

        assertEquals(
            listOf(listOf(DetailPane.Note("note-a")), listOf(DetailPane.Calendar)),
            keptTabs.layouts.map { layout -> layout.panes }
        )
        assertEquals(1, keptTabs.activeIndex)
    }
}
