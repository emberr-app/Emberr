// The gallery view of a watchlist or reading list: a grid of tall cards.
package com.emberr.presentation.shared.editor.blockViews.movie

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.NoteBlock
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleCardSelection
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleListKind
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleSelection
import com.emberr.presentation.shared.editor.blockViews.titleList.forTitle
import com.emberr.presentation.shared.editor.blockViews.titleList.titleSelectionMouseClicks

private val GalleryColumnGap = 16.dp
private val GalleryRowGap = 20.dp

/** Shows the titles in as many columns as fit. */
@Composable
internal fun <T : NoteBlock, Status : Enum<Status>> TitleListGallery(
    titles: List<T>,
    kind: TitleListKind<T, Status>,
    inSelectionMode: Boolean,
    onToggleSelection: () -> Unit,
    titleSelection: TitleSelection
) {
    val titleIdsInShownOrder = titles.map { it.id }
    MovieAdaptiveGrid(
        items = titles,
        minimumCellWidth = kind.galleryCellMinWidth,
        columnGap = GalleryColumnGap,
        rowGap = GalleryRowGap,
        itemKey = { title -> title.id }
    ) { title, cellWidth ->
        TitleListGalleryCell(
            title = title,
            width = cellWidth,
            kind = kind,
            inSelectionMode = inSelectionMode,
            onToggleSelection = onToggleSelection,
            selection = if (inSelectionMode) null else titleSelection.forTitle(title.id, titleIdsInShownOrder)
        )
    }
}

/** Shows one card; clicking it opens its details, or selects it while selecting. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun <T : NoteBlock, Status : Enum<Status>> TitleListGalleryCell(
    title: T,
    width: Dp,
    kind: TitleListKind<T, Status>,
    inSelectionMode: Boolean,
    onToggleSelection: () -> Unit,
    selection: TitleCardSelection?
) {
    var isDetailsOpen by remember(title.id) { mutableStateOf(false) }

    if (isDetailsOpen) {
        kind.Details(title = title, onDismiss = { isDetailsOpen = false })
    }

    val clickModifier = Modifier
        .titleSelectionMouseClicks(selection)
        .combinedClickable(
            onClick = {
                when {
                    inSelectionMode -> onToggleSelection()
                    selection?.isSelecting == true -> selection.onToggle()
                    else -> isDetailsOpen = true
                }
            },
            onLongClick = selection?.let { { if (it.isSelecting) it.onToggle() else it.onStartSelecting() } }
        )

    kind.GalleryCard(
        title = title,
        width = width,
        selection = selection,
        onStatusClick = {
            when {
                inSelectionMode -> onToggleSelection()
                selection?.isSelecting == true -> selection.onToggle()
                else -> kind.moveToNextStatus(title)
            }
        },
        clickModifier = clickModifier
    )
}
