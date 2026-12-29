// Works out how wide the desktop tabs are and where each one sits in the row.
package com.emberr.presentation.desktop.tabs

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal val WIDEST_TAB = 190.dp
private val NARROWEST_TAB = 92.dp
private val NARROWEST_ACTIVE_TAB = 150.dp

/** The width of the tab on screen and of all the others. */
internal class TabWidths(val active: Dp, val inactive: Dp)

/** Shares the space between the tabs, down to a smallest width after which the row scrolls. */
internal fun tabWidthsFor(tabCount: Int, availableWidth: Dp): TabWidths {
    val equalWidth = availableWidth / tabCount
    if (equalWidth >= NARROWEST_ACTIVE_TAB || tabCount == 1) {
        val sharedWidth = equalWidth.coerceIn(NARROWEST_ACTIVE_TAB, WIDEST_TAB)
        return TabWidths(active = sharedWidth, inactive = sharedWidth)
    }
    val widthLeftForOthers = (availableWidth - NARROWEST_ACTIVE_TAB) / (tabCount - 1)
    return TabWidths(active = NARROWEST_ACTIVE_TAB, inactive = widthLeftForOthers.coerceAtLeast(NARROWEST_TAB))
}

/** Finds places in the row of tabs; every distance is in pixels from the start of the first tab. */
internal class TabRowLayout(
    private val tabs: List<DesktopTab>,
    private val activeTab: DesktopTab,
    private val activeWidth: Float,
    private val inactiveWidth: Float
) {
    /** Where the left edge of a tab is while nothing is dragged. */
    fun leftOf(tab: DesktopTab): Float = totalWidthOf(tabs.takeWhile { openTab -> openTab != tab })

    /** Moves the left edge of a dragged tab back into the row when it is outside. */
    fun leftInsideRow(draggedTab: DesktopTab, left: Float): Float {
        val furthestLeft = totalWidthOf(othersThan(draggedTab))
        return left.coerceIn(0f, furthestLeft)
    }

    /** The place in the row for a tab dragged to this position: after every tab it covers by half. */
    fun placeFor(draggedTab: DesktopTab, left: Float): Int {
        var otherTabLeft = 0f
        var place = 0
        for (otherTab in othersThan(draggedTab)) {
            val otherTabWidth = widthOf(otherTab)
            if (left < otherTabLeft + otherTabWidth / 2) break
            otherTabLeft += otherTabWidth
            place += 1
        }
        return place
    }

    /** All open tabs without this one. */
    private fun othersThan(tab: DesktopTab): List<DesktopTab> = tabs.filter { openTab -> openTab != tab }

    /** How wide a tab is drawn. */
    private fun widthOf(tab: DesktopTab): Float = if (tab == activeTab) activeWidth else inactiveWidth

    /** How wide these tabs are together. */
    private fun totalWidthOf(someTabs: List<DesktopTab>): Float = someTabs.map { tab -> widthOf(tab) }.sum()
}
