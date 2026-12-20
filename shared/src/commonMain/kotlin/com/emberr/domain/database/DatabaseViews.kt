// The views of a database block: adding, changing and ordering them, and the settings each view reads.
package com.emberr.domain.database

import com.emberr.domain.model.DEFAULT_VIEW_ID
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseCardPreview
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DatabaseView
import com.emberr.domain.model.DatabaseViewType
import com.emberr.domain.model.columnKey

private val defaultTableView = DatabaseView(id = DEFAULT_VIEW_ID, name = DatabaseViewType.TABLE.label, type = DatabaseViewType.TABLE)

fun DatabaseBlock.allViews(): List<DatabaseView> = views.ifEmpty { listOf(defaultTableView) }

/** Returns the view's card preview, or for a view saved before the choice existed, the cover image or none as its switch said. */
fun DatabaseView.shownCardPreview(): DatabaseCardPreview {
    val chosenPreview = cardPreview
    if (chosenPreview != null) return chosenPreview
    return if (showsCoverImage) DatabaseCardPreview.COVER_IMAGE else DatabaseCardPreview.NONE
}

/** Returns the view with [preview] chosen, keeping the old cover switch in step for versions that only read the switch. */
fun DatabaseView.withCardPreview(preview: DatabaseCardPreview): DatabaseView =
    copy(cardPreview = preview, showsCoverImage = preview != DatabaseCardPreview.NONE)

fun DatabaseBlock.activeView(): DatabaseView {
    val allViews = allViews()
    return allViews.firstOrNull { it.id == activeViewId } ?: allViews.first()
}

fun DatabaseBlock.newViewName(type: DatabaseViewType): String {
    val takenNames = allViews().map { it.name.lowercase() }.toSet()
    if (type.label.lowercase() !in takenNames) return type.label
    return generateSequence(2) { it + 1 }.map { "${type.label} $it" }.first { it.lowercase() !in takenNames }
}

fun DatabaseBlock.withViewAdded(view: DatabaseView): DatabaseBlock =
    copy(views = allViews() + view, activeViewId = view.id)

fun DatabaseBlock.withViewChanged(viewId: String, change: (DatabaseView) -> DatabaseView): DatabaseBlock =
    copy(views = allViews().map { if (it.id == viewId) change(it) else it })

fun DatabaseBlock.withViewMovedBefore(viewId: String, beforeViewId: String?): DatabaseBlock {
    val views = allViews()
    val view = views.firstOrNull { it.id == viewId } ?: return this
    val beforeView = views.firstOrNull { it.id == beforeViewId }
    return copy(views = views.withItemMovedBefore(view, beforeView))
}

fun DatabaseBlock.withViewDeleted(viewId: String): DatabaseBlock {
    val remainingViews = allViews().filterNot { it.id == viewId }
    if (remainingViews.isEmpty()) return this
    return copy(views = remainingViews, activeViewId = activeViewId.takeUnless { it == viewId })
}

fun DatabaseView.wrapsTextIn(column: DatabaseColumnTarget): Boolean =
    wrapsTextByColumnKey[column.columnKey] ?: wrapsCellText

fun DatabaseView.withTextWrapIn(column: DatabaseColumnTarget, wraps: Boolean): DatabaseView = copy(
    wrapsTextByColumnKey = if (wraps == wrapsCellText) {
        wrapsTextByColumnKey - column.columnKey
    } else {
        wrapsTextByColumnKey + (column.columnKey to wraps)
    }
)

fun DatabaseView.withTextWrapInEveryColumn(wraps: Boolean): DatabaseView =
    copy(wrapsCellText = wraps, wrapsTextByColumnKey = emptyMap())

fun List<DatabaseRow>.loadedRows(loadedCount: Int, alwaysShownRowIds: Collection<String> = emptySet()): List<DatabaseRow> =
    filterIndexed { position, row -> position < loadedCount || row.noteId in alwaysShownRowIds }
