// What the shared list block needs to know about a watchlist or a reading list.
package com.emberr.presentation.shared.editor.blockViews.titleList

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.WatchlistFilterCondition
import com.emberr.domain.model.WatchlistView
import com.emberr.domain.movie.TitleFilterValues
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringResource

/** The phrases that differ between a watchlist and a reading list. */
internal class TitleListWords(
    val listName: StringResource,
    val searchPlaceholder: StringResource,
    val addTitle: StringResource,
    val deleteList: StringResource,
    val titleCount: PluralStringResource,
    val noTitlesYet: StringResource,
    val emptyHint: StringResource,
    val noMatchesForSearch: StringResource,
    val noMatchesForFilters: StringResource,
    val dropTitlesHere: StringResource
)

/** One view of a list, with its name in the app's language. */
internal class ShownListView(
    val id: String,
    val name: String,
    val layout: WatchlistView,
    val loadLimit: Int
)

/** One option of a filter: the saved value and its name in the app's language. */
internal class FilterPick(val value: String, val name: String)

/** The number field of a filter, such as minutes, pages or a rating out of ten. */
internal class FilterNumberField(val placeholder: String, val unit: String, val highestNumber: Double? = null)

/** One filter as the Filter menu and its chip show it; without a number field, ratings are picked as stars. */
internal class ShownFilter(
    val id: String,
    val fieldName: String,
    val conditions: List<WatchlistFilterCondition>,
    val values: TitleFilterValues,
    val picks: List<FilterPick>,
    val noPicksMessage: String,
    val chipText: String,
    val numberField: FilterNumberField? = null,
    val picksYears: Boolean = false
)

/** A list as the screen shows it: its views, the open view's sorting and filters, and its titles. */
internal class ShownTitleList<T : NoteBlock>(
    val blockId: String,
    val name: String,
    val views: List<ShownListView>,
    val openView: ShownListView,
    val sortNames: List<String>,
    val chosenSortIndex: Int,
    val sortsDescending: Boolean,
    val filterFieldNames: List<String>,
    val filters: List<ShownFilter>,
    val titles: List<T>?,
    val lastAddedBlockId: String?,
    val titlesMatching: (searchText: String) -> List<T>
)

/** The changes a user can make to a list; sort keys and filter fields are given by their position in the menus. */
internal interface TitleListActions {
    /** Renames the list. */
    fun rename(name: String)

    /** Opens a view on this device. */
    fun showView(viewId: String)

    /** Saves the order of the view tabs on this device. */
    fun reorderViews(viewIds: List<String>)

    /** Adds a view with the chosen layout. */
    fun addView(layout: WatchlistView)

    /** Copies a view. */
    fun duplicateView(viewId: String)

    /** Renames a view. */
    fun renameView(viewId: String, name: String)

    /** Deletes a view. */
    fun removeView(viewId: String)

    /** Sorts the open view by another key, in the direction that suits it. */
    fun sortBy(sortIndex: Int)

    /** Changes the direction the open view is sorted in. */
    fun changeSortDirection(sortsDescending: Boolean)

    /** Changes how many titles the open view loads at a time. */
    fun changeLoadLimit(loadLimit: Int)

    /** Adds an empty filter to the open view. */
    fun addFilter(fieldIndex: Int)

    /** Changes one filter of the open view. */
    fun changeFilter(filterId: String, change: (TitleFilterValues) -> TitleFilterValues)

    /** Removes one filter of the open view. */
    fun removeFilter(filterId: String)

    /** Removes every filter of the open view. */
    fun clearFilters()

    /** Removes titles from the list. */
    fun removeTitles(blockIds: Set<String>)

    /** Ends the highlight of the title added last. */
    fun forgetLastAddedTitle()
}

/** How one kind of title looks in each view and what its status is: movies in a watchlist, books in a reading list. */
@Stable
internal interface TitleListKind<T : NoteBlock, Status : Enum<Status>> {
    val words: TitleListWords
    val galleryCellMinWidth: Dp

    /** Returns the title's status. */
    fun statusOf(title: T): Status

    /** Returns when the title's status or rating last changed. */
    fun statusChangedAt(title: T): Long

    /** Gives the title a status. */
    fun changeStatus(title: T, status: Status)

    /** Moves the title to its next status. */
    fun moveToNextStatus(title: T)

    /** Downloads the title's details again. */
    fun refreshDetails(title: T)

    /** Returns the status name in the app's language. */
    @Composable
    fun statusName(status: Status): String

    /** Returns the color of the dot beside a status. */
    @Composable
    fun statusColor(status: Status): Color

    /** Shows the title as a wide card in the list view. */
    @Composable
    fun ListCard(
        title: T,
        isNewlyAdded: Boolean,
        inBlockSelectionMode: Boolean,
        onToggleBlockSelection: () -> Unit,
        onRemove: () -> Unit,
        selection: TitleCardSelection?,
        runAfterKeyboardCloses: (() -> Unit) -> Unit
    )

    /** Shows the title as a small card in a board column. */
    @Composable
    fun BoardCard(title: T, modifier: Modifier)

    /** Returns the outline of a board card, for its shadow while dragged. */
    @Composable
    fun boardCardShape(): Shape

    /** Shows the title as a tall card in the gallery. */
    @Composable
    fun GalleryCard(title: T, width: Dp, selection: TitleCardSelection?, onStatusClick: () -> Unit, clickModifier: Modifier)

    /** Shows the title's details. */
    @Composable
    fun Details(title: T, onDismiss: () -> Unit)
}
