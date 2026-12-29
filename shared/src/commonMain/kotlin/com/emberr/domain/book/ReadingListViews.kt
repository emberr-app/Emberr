// Reads and changes the saved views of a reading list.
package com.emberr.domain.book

import com.emberr.domain.model.ReadingListBlock
import com.emberr.domain.model.ReadingListFilterField
import com.emberr.domain.model.ReadingListViewSettings
import com.emberr.domain.model.ReadingStatus
import com.emberr.domain.model.WatchlistView
import com.emberr.domain.movie.DEFAULT_WATCHLIST_VIEW_ID
import com.emberr.domain.movie.inOrderOf
import com.emberr.domain.movie.newViewName
import com.emberr.domain.movie.openOn
import com.emberr.domain.movie.withAddedAfter
import com.emberr.domain.table.DeviceTableLayout

/** Returns the saved views, or one List view when none were saved yet. */
fun ReadingListBlock.allViews(): List<ReadingListViewSettings> =
    views.ifEmpty {
        listOf(ReadingListViewSettings(id = DEFAULT_WATCHLIST_VIEW_ID, name = WatchlistView.LIST.label, layout = WatchlistView.LIST))
    }

/** Returns the views in the order chosen on this device. */
fun ReadingListBlock.viewsInOrderOf(deviceLayout: DeviceTableLayout): List<ReadingListViewSettings> =
    allViews().inOrderOf(deviceLayout) { it.id }

/** Returns the view that is open on this device. */
fun ReadingListBlock.openViewOn(deviceLayout: DeviceTableLayout): ReadingListViewSettings =
    allViews().openOn(deviceLayout) { it.id }

/** Creates a view named after its layout, with a number when the name is taken. */
fun ReadingListBlock.newViewWithLayout(layout: WatchlistView, id: String): ReadingListViewSettings =
    ReadingListViewSettings(id = id, name = newViewName(layout, takenNames = allViews().map { it.name }), layout = layout)

/** Adds a view at the end. */
fun ReadingListBlock.withViewAdded(view: ReadingListViewSettings): ReadingListBlock = copy(views = allViews() + view)

/** Adds a view right after another one. */
fun ReadingListBlock.withViewAddedAfter(view: ReadingListViewSettings, afterViewId: String): ReadingListBlock =
    copy(views = allViews().withAddedAfter(view, afterViewId) { it.id })

/** Removes a view, but never the last one. */
fun ReadingListBlock.withViewRemoved(viewId: String): ReadingListBlock {
    val remainingViews = allViews().filter { it.id != viewId }
    return if (remainingViews.isEmpty()) this else copy(views = remainingViews)
}

/** Changes one view. */
fun ReadingListBlock.withViewChanged(viewId: String, change: (ReadingListViewSettings) -> ReadingListViewSettings): ReadingListBlock =
    copy(views = allViews().map { view -> if (view.id == viewId) change(view) else view })

/** Returns the board's columns, leaving out statuses the view filters away. */
fun ReadingListViewSettings.boardStatuses(): List<ReadingStatus> {
    val statusFilters = filters.filter { it.field == ReadingListFilterField.STATUS && it.picks.isNotEmpty() }
    return ReadingStatus.entries.filter { status -> statusFilters.all { status.name in it.picks } }
}
