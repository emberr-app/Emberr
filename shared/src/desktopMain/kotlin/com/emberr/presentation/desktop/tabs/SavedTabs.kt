// Turns the open tabs into the text kept in the settings file, and back.
package com.emberr.presentation.desktop.tabs

import com.emberr.presentation.desktop.DetailPane
import com.emberr.presentation.desktop.SavedSplitLayout
import com.emberr.presentation.desktop.decodeDetailPane
import com.emberr.presentation.desktop.decodeSavedSplitLayout
import com.emberr.presentation.desktop.textFilePaths
import kotlinx.datetime.LocalDate

private const val SAVED_TABS_PREFIX = "TABS:"
private const val SAVED_TAB_SEPARATOR = ";"

/** The tabs read from the settings file, in order, with the one that was on screen. */
internal data class SavedTabs(val layouts: List<SavedSplitLayout>, val activeIndex: Int) {

    /** The ids of all notes open in the saved tabs. */
    val noteIds: Set<String>
        get() = layouts.flatMap { layout -> layout.panes }
            .filterIsInstance<DetailPane.Note>()
            .mapTo(HashSet()) { pane -> pane.noteId }

    /** The paths of all text files open in the saved tabs. */
    val textFilePaths: Set<String>
        get() = layouts.flatMap { layout -> layout.panes }.textFilePaths()

    /** Drops the screens that can't be shown, and the tabs left without any screen. */
    fun keepingOnly(canShow: (DetailPane) -> Boolean): SavedTabs {
        val keptLayouts = mutableListOf<SavedSplitLayout>()
        var keptActiveIndex = 0
        layouts.forEachIndexed { layoutIndex, layout ->
            val keptPanes = layout.panes.filter(canShow)
            if (keptPanes.isEmpty()) return@forEachIndexed
            if (layoutIndex == activeIndex) keptActiveIndex = keptLayouts.size
            keptLayouts += layout.keepingOnly(keptPanes)
        }
        return SavedTabs(keptLayouts, keptActiveIndex)
    }

    /** Returns one tab with the given screen when there are no saved tabs. */
    fun orOneTabWith(pane: DetailPane): SavedTabs =
        if (layouts.isEmpty()) SavedTabs(listOf(singlePaneLayout(pane)), activeIndex = 0) else this
}

/** Writes the open tabs as text, or returns null while a tab has no screen yet. */
internal fun DesktopTabsState.encodeOpenTabs(): String? {
    val encodedTabs = tabs.map { tab -> tab.splitState.encodeOpenedState() ?: return null }
    val activeIndex = tabs.indexOf(activeTab)
    return SAVED_TABS_PREFIX + (listOf(activeIndex.toString()) + encodedTabs).joinToString(SAVED_TAB_SEPARATOR)
}

/** Reads the saved tabs; text saved without tabs becomes one tab. */
internal fun decodeSavedTabs(raw: String, today: LocalDate): SavedTabs {
    if (!raw.startsWith(SAVED_TABS_PREFIX)) {
        return SavedTabs(layouts = listOf(decodeSavedTab(raw, today)), activeIndex = 0)
    }
    val parts = raw.removePrefix(SAVED_TABS_PREFIX).split(SAVED_TAB_SEPARATOR)
    return SavedTabs(
        layouts = parts.drop(1).map { encodedTab -> decodeSavedTab(encodedTab, today) },
        activeIndex = parts.first().toIntOrNull() ?: 0
    )
}

/** Reads one tab, which is either a split or a single screen. */
private fun decodeSavedTab(raw: String, today: LocalDate): SavedSplitLayout =
    decodeSavedSplitLayout(raw, today) ?: singlePaneLayout(decodeDetailPane(raw, today))

/** A tab layout with one screen. */
private fun singlePaneLayout(pane: DetailPane): SavedSplitLayout =
    SavedSplitLayout(panes = listOf(pane), focusedIndex = 0, widthFractions = listOf(1f))
