// Holds the sidebar's row order still while a name menu is open, so a row being renamed doesn't jump away from its menu.
package com.emberr.presentation.desktop

/** The order of the sidebar's lists when a name menu opened: tree rows by key, and favorites and recents by note id. */
internal data class SidebarRowOrder(
    val treeRowKeys: List<String>,
    val favoriteNoteIds: List<String>,
    val recentNoteIds: List<String>
)

/** Puts the items back in the held order, and an item that appeared since then at its own place; with no held order the list stays as it is. */
internal fun <T : Any> List<T>.inHeldOrder(heldKeys: List<String>?, keyOf: (T) -> String): List<T> {
    if (heldKeys == null) return this
    val itemsByKey = associateBy(keyOf)
    val heldKeySet = heldKeys.toSet()
    val orderedItems = heldKeys.mapNotNull { key -> itemsByKey[key] }.toMutableList()
    forEachIndexed { index, item ->
        if (keyOf(item) !in heldKeySet) orderedItems.add(index.coerceAtMost(orderedItems.size), item)
    }
    return orderedItems
}
