// View rules shared by watchlists and reading lists: order on this device, names, and how many titles are loaded.
package com.emberr.domain.movie

import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.WatchlistView
import com.emberr.domain.table.DeviceTableLayout

/** Returns the first titles up to the loaded count, plus any that must stay visible, such as one just added. */
fun <T : NoteBlock> List<T>.takeLoaded(loadedCount: Int, alwaysShownTitleIds: Collection<String>): List<T> =
    filterIndexed { position, title -> position < loadedCount || title.id in alwaysShownTitleIds }

/** Puts views in the order chosen on this device; views it does not know yet go last. */
internal fun <View> List<View>.inOrderOf(deviceLayout: DeviceTableLayout, idOf: (View) -> String): List<View> {
    val viewsById = associateBy(idOf)
    val viewsInSavedOrder = deviceLayout.viewOrderIds.distinct().mapNotNull { viewId -> viewsById[viewId] }
    val savedViewIds = viewsInSavedOrder.map(idOf).toSet()
    return viewsInSavedOrder + filter { view -> idOf(view) !in savedViewIds }
}

/** Returns the view last opened on this device, or the first one. */
internal fun <View> List<View>.openOn(deviceLayout: DeviceTableLayout, idOf: (View) -> String): View {
    val orderedViews = inOrderOf(deviceLayout, idOf)
    return orderedViews.firstOrNull { view -> idOf(view) == deviceLayout.activeViewId } ?: orderedViews.first()
}

/** Returns the layout's name, with the first free number after it when that name is taken. */
internal fun newViewName(layout: WatchlistView, takenNames: List<String>): String =
    generateSequence(1) { it + 1 }
        .map { number -> if (number == 1) layout.label else "${layout.label} $number" }
        .first { it !in takenNames }

/** Inserts a view after the one with the given id, or at the end when that one is gone. */
internal fun <View> List<View>.withAddedAfter(view: View, afterViewId: String, idOf: (View) -> String): List<View> {
    val afterIndex = indexOfFirst { idOf(it) == afterViewId }
    val insertAt = if (afterIndex >= 0) afterIndex + 1 else size
    return take(insertAt) + view + drop(insertAt)
}
