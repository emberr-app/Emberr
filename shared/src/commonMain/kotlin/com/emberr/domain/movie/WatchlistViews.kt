// Reads and changes the saved views of a watchlist.
package com.emberr.domain.movie

import com.emberr.domain.model.WatchStatus
import com.emberr.domain.model.WatchlistBlock
import com.emberr.domain.model.WatchlistFilterField
import com.emberr.domain.model.WatchlistView
import com.emberr.domain.model.WatchlistViewSettings
import com.emberr.domain.table.DeviceTableLayout

/** The id of the List view a list has before any view is saved. */
const val DEFAULT_WATCHLIST_VIEW_ID = "default-list"

/** Returns the saved views, or one List view when none were saved yet. */
fun WatchlistBlock.allViews(): List<WatchlistViewSettings> =
    views.ifEmpty {
        listOf(WatchlistViewSettings(id = DEFAULT_WATCHLIST_VIEW_ID, name = WatchlistView.LIST.label, layout = WatchlistView.LIST))
    }

/** Returns the views in the order chosen on this device. */
fun WatchlistBlock.viewsInOrderOf(deviceLayout: DeviceTableLayout): List<WatchlistViewSettings> =
    allViews().inOrderOf(deviceLayout) { it.id }

/** Returns the view that is open on this device. */
fun WatchlistBlock.openViewOn(deviceLayout: DeviceTableLayout): WatchlistViewSettings =
    allViews().openOn(deviceLayout) { it.id }

/** Creates a view named after its layout, with a number when the name is taken. */
fun WatchlistBlock.newViewWithLayout(layout: WatchlistView, id: String): WatchlistViewSettings =
    WatchlistViewSettings(id = id, name = newViewName(layout, takenNames = allViews().map { it.name }), layout = layout)

/** Adds a view at the end. */
fun WatchlistBlock.withViewAdded(view: WatchlistViewSettings): WatchlistBlock = copy(views = allViews() + view)

/** Adds a view right after another one. */
fun WatchlistBlock.withViewAddedAfter(view: WatchlistViewSettings, afterViewId: String): WatchlistBlock =
    copy(views = allViews().withAddedAfter(view, afterViewId) { it.id })

/** Removes a view, but never the last one. */
fun WatchlistBlock.withViewRemoved(viewId: String): WatchlistBlock {
    val remainingViews = allViews().filter { it.id != viewId }
    return if (remainingViews.isEmpty()) this else copy(views = remainingViews)
}

/** Changes one view. */
fun WatchlistBlock.withViewChanged(viewId: String, change: (WatchlistViewSettings) -> WatchlistViewSettings): WatchlistBlock =
    copy(views = allViews().map { view -> if (view.id == viewId) change(view) else view })

/** Returns the board's columns, leaving out statuses the view filters away. */
fun WatchlistViewSettings.boardStatuses(): List<WatchStatus> {
    val statusFilters = filters.filter { it.field == WatchlistFilterField.STATUS && it.picks.isNotEmpty() }
    return WatchStatus.entries.filter { status -> statusFilters.all { status.name in it.picks } }
}
