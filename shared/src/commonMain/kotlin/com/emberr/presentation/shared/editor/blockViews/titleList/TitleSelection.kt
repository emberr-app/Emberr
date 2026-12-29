// Selecting several titles in a watchlist or reading list.
package com.emberr.presentation.shared.editor.blockViews.titleList

import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import com.emberr.presentation.shared.editor.GlobalEditorState
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.CardHighlightBorderWidth
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.controls.EmberrCheckbox
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.buttons.SmallRoundedCornerShape
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.refresh_cw
import emberr.shared.generated.resources.trash
import emberr.shared.generated.resources.x
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import emberr.shared.generated.resources.editor_remove
import emberr.shared.generated.resources.movie_watchlist_clear_selection
import emberr.shared.generated.resources.movie_watchlist_refresh
import emberr.shared.generated.resources.movie_watchlist_selected_count
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.pluralStringResource

private const val NEWLY_ADDED_HIGHLIGHT_ALPHA = 0.5f

/** Remembers which titles are selected. */
@Stable
internal class TitleSelection {
    var selectedTitleIds by mutableStateOf(emptySet<String>())
        private set
    var isSelecting by mutableStateOf(false)
        private set
    private var rangeAnchorId: String? = null

    /** Returns true when the title is selected. */
    fun isSelected(titleId: String): Boolean = titleId in selectedTitleIds

    /** Starts selecting with one title. */
    fun startWith(titleId: String) {
        selectedTitleIds = setOf(titleId)
        isSelecting = true
        rangeAnchorId = titleId
    }

    /** Selects or unselects a title. */
    fun toggle(titleId: String) {
        selectedTitleIds = if (titleId in selectedTitleIds) selectedTitleIds - titleId else selectedTitleIds + titleId
        rangeAnchorId = titleId
    }

    /** Toggles a title, starting a selection when there is none. */
    fun ctrlClick(titleId: String) {
        if (isSelecting) toggle(titleId) else startWith(titleId)
    }

    /** Selects everything between the last clicked title and this one. */
    fun shiftClick(titleId: String, titleIdsInShownOrder: List<String>) {
        val anchorIndex = rangeAnchorId?.let(titleIdsInShownOrder::indexOf)?.takeIf { it >= 0 }
        val clickedIndex = titleIdsInShownOrder.indexOf(titleId)
        if (anchorIndex == null || clickedIndex < 0) {
            startWith(titleId)
            return
        }
        val range = titleIdsInShownOrder.subList(minOf(anchorIndex, clickedIndex), maxOf(anchorIndex, clickedIndex) + 1)
        selectedTitleIds = selectedTitleIds + range
        isSelecting = true
    }

    /** Unselects titles that are no longer shown. */
    fun keepOnly(titleIds: Collection<String>) {
        val stillShown = selectedTitleIds.intersect(titleIds.toSet())
        if (stillShown.size != selectedTitleIds.size) selectedTitleIds = stillShown
    }

    /** Ends the selection. */
    fun stop() {
        selectedTitleIds = emptySet()
        isSelecting = false
        rangeAnchorId = null
    }
}

/** What one card needs to know about the selection. */
internal data class TitleCardSelection(
    val isSelecting: Boolean,
    val isSelected: Boolean,
    val onToggle: () -> Unit,
    val onStartSelecting: () -> Unit,
    val onCtrlClick: () -> Unit,
    val onShiftClick: () -> Unit
)

/** Describes the selection for one card. */
internal fun TitleSelection.forTitle(titleId: String, titleIdsInShownOrder: List<String>): TitleCardSelection =
    TitleCardSelection(
        isSelecting = isSelecting,
        isSelected = isSelected(titleId),
        onToggle = { toggle(titleId) },
        onStartSelecting = { startWith(titleId) },
        onCtrlClick = { ctrlClick(titleId) },
        onShiftClick = { shiftClick(titleId, titleIdsInShownOrder) }
    )

/** Outlines a selected card, or a card that was just added. */
@Composable
internal fun Modifier.titleCardHighlight(isSelected: Boolean, isNewlyAdded: Boolean, shape: Shape): Modifier = when {
    isSelected -> border(CardHighlightBorderWidth, MaterialTheme.colorScheme.primary, shape)
    isNewlyAdded -> border(CardHighlightBorderWidth, MaterialTheme.colorScheme.primary.copy(alpha = NEWLY_ADDED_HIGHLIGHT_ALPHA), shape)
    else -> this
}

/** Selects with Ctrl or Shift and the mouse on desktop. */
internal fun Modifier.titleSelectionMouseClicks(selection: TitleCardSelection?): Modifier {
    if (!isDesktopPlatform || selection == null) return this
    return composed {
        val latestSelection by rememberUpdatedState(selection)
        // Tells the editor the pointer left when the card goes away.
        DisposableEffect(Unit) {
            onDispose { GlobalEditorState.isPointerOverWatchlistTitle = false }
        }
        pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    when (event.type) {
                        PointerEventType.Enter -> GlobalEditorState.isPointerOverWatchlistTitle = true
                        PointerEventType.Exit -> GlobalEditorState.isPointerOverWatchlistTitle = false
                        PointerEventType.Press -> {
                            if (!event.buttons.isPrimaryPressed) continue
                            val press = event.changes.firstOrNull() ?: continue
                            val pressedKeys = event.keyboardModifiers
                            when {
                                pressedKeys.isShiftPressed -> {
                                    press.consume()
                                    latestSelection.onShiftClick()
                                }
                                pressedKeys.isCtrlPressed || pressedKeys.isMetaPressed -> {
                                    press.consume()
                                    latestSelection.onCtrlClick()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Shows whether a card is selected. */
@Composable
internal fun TitleSelectionCheckbox(isSelected: Boolean, modifier: Modifier = Modifier) {
    Box(modifier = modifier.padding(4.dp)) {
        EmberrCheckbox(checked = isSelected, onCheckedChange = null)
    }
}

/** Shows how many titles are selected, with Refresh and Remove. */
@Composable
internal fun TitleSelectionBar(
    selectedCount: Int,
    onRefresh: () -> Unit,
    onRemove: () -> Unit,
    onClear: () -> Unit
) {
    val hasSelectedTitles = selectedCount > 0
    Row(
        modifier = Modifier
            .clip(SmallRoundedCornerShape)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = pluralStringResource(Res.plurals.movie_watchlist_selected_count, selectedCount, selectedCount),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
        Spacer(modifier = Modifier.weight(1f))
        SelectionBarButton(label = stringResource(Res.string.movie_watchlist_refresh), icon = Res.drawable.refresh_cw, isEnabled = hasSelectedTitles, onClick = onRefresh)
        SelectionBarButton(
            label = stringResource(Res.string.editor_remove),
            icon = Res.drawable.trash,
            isEnabled = hasSelectedTitles,
            isDestructive = true,
            onClick = onRemove
        )
        WatchlistCloseButton(label = stringResource(Res.string.movie_watchlist_clear_selection), touchPadding = 6.dp, onClick = onClear)
    }
}

/** Shows a small cross. */
@Composable
internal fun WatchlistCloseButton(label: String, touchPadding: Dp, onClick: () -> Unit) {
    IconTooltip(text = label) {
        Icon(
            painter = painterResource(Res.drawable.x),
            contentDescription = label,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            modifier = Modifier
                .clip(SmallRoundedCornerShape)
                .clickable(onClick = onClick)
                .padding(touchPadding)
                .size(14.dp)
        )
    }
}

/** Shows one action of the selection bar. */
@Composable
private fun SelectionBarButton(
    label: String,
    icon: DrawableResource,
    isEnabled: Boolean,
    onClick: () -> Unit,
    isDestructive: Boolean = false
) {
    val fullColor = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    val color = if (isEnabled) fullColor else fullColor.copy(alpha = 0.38f)
    Row(
        modifier = Modifier
            .clip(SmallRoundedCornerShape)
            .clickable(enabled = isEnabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(painter = painterResource(icon), contentDescription = if (isDesktopPlatform) null else label, tint = color, modifier = Modifier.size(16.dp))
        if (isDesktopPlatform) {
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = label, style = MaterialTheme.typography.bodyLarge, color = color, maxLines = 1)
        }
    }
}

/** While titles are being picked, a click on a list's card picks it; a long press starts picking. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Modifier.titleCardSelectionClicks(selection: TitleCardSelection?): Modifier {
    if (selection == null) return this
    return combinedClickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = { if (selection.isSelecting) selection.onToggle() },
        onLongClick = { if (selection.isSelecting) selection.onToggle() else selection.onStartSelecting() }
    )
}

/** Covers a card while titles are being picked, so a click anywhere on it picks it. */
@Composable
internal fun BoxScope.TitleSelectionClickArea(onToggle: () -> Unit) {
    Box(
        modifier = Modifier
            .matchParentSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onToggle
            )
    )
}
