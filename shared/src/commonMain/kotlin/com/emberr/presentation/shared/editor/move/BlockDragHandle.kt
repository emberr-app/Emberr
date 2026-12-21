// The + and drag handle in the gutter beside a block on desktop, which add a block next to it or drag it to a new place.
package com.emberr.presentation.shared.editor.move

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.input.HintLinesTooltip
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.editor.components.DesktopCursor
import com.emberr.presentation.shared.editor.components.desktopPointerCursor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.editor_add_block_below_sentence_case
import emberr.shared.generated.resources.editor_add_block_click_hint
import emberr.shared.generated.resources.editor_add_block_shift_click_hint
import emberr.shared.generated.resources.editor_drag_to_move
import emberr.shared.generated.resources.editor_move_block
import emberr.shared.generated.resources.plus
import org.jetbrains.compose.resources.painterResource
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import org.jetbrains.compose.resources.stringResource

val DesktopDragHandleGutter = 44.dp
internal val BlockDragHandleWidth = 24.dp
internal val AddBlockButtonWidth = 24.dp
private val AddIconEmptyEdgeWidth = 6.dp
internal val BlockDragHandleHeight = 24.dp
internal val BlockDragHandleGapBeforeContent = 4.dp
internal val VisibleGutterButtonsWidth =
    AddBlockButtonWidth - AddIconEmptyEdgeWidth + BlockDragHandleWidth + BlockDragHandleGapBeforeContent
internal val BlockDragHandleIconSize = 22.dp
internal val BlockAddIconSize = 18.dp
private const val TypingPauseBeforeHandleShowsMillis = 1000L
private const val DragHandleIconAlpha = 0.4f

/** Returns the faint color of the gutter's + and drag handle icons. */
@Composable
internal fun dragHandleIconColor(): Color = MaterialTheme.colorScheme.onSurface.copy(alpha = DragHandleIconAlpha)

/** Hides the gutter buttons while keys are pressed and shows them again after a short typing pause. */
@Composable
fun Modifier.hidesDragHandleWhileTyping(state: BlockDragState): Modifier {
    val keyPresses = remember { Channel<Unit>(Channel.CONFLATED) }
    LaunchedEffect(state, keyPresses) {
        keyPresses.receiveAsFlow().collectLatest {
            delay(TypingPauseBeforeHandleShowsMillis)
            state.isHandleHiddenWhileTyping = false
        }
    }
    return onPreviewKeyEvent { event ->
        if (event.type == KeyEventType.KeyDown) {
            state.isHandleHiddenWhileTyping = true
            keyPresses.trySend(Unit)
        }
        false
    }
}

/** Places the gutter buttons just before [contentStart], centred on the first line that starts [firstLineTop] down. */
fun Modifier.inBlockGutter(contentStart: Dp, firstLineTop: Dp, firstLineHeight: Dp?): Modifier = offset(
    x = contentStart - BlockDragHandleWidth - BlockDragHandleGapBeforeContent - AddBlockButtonWidth,
    y = firstLineTop + ((firstLineHeight ?: BlockDragHandleHeight) - BlockDragHandleHeight) / 2
)

/** Shows the + that adds a block below on click, or above on Shift-click. */
@Composable
fun AddBlockButton(
    blockId: String,
    state: BlockDragState,
    onAddBlockBelow: () -> Unit,
    onAddBlockAbove: () -> Unit
) {
    val latestOnAddBlockBelow by rememberUpdatedState(onAddBlockBelow)
    val latestOnAddBlockAbove by rememberUpdatedState(onAddBlockAbove)
    DisposableEffect(state, blockId) {
        onDispose { state.layoutRegistry.forgetAddButton(blockId) }
    }
    HintLinesTooltip(
        linesWithBoldMarkedWords = listOf(
            stringResource(Res.string.editor_add_block_click_hint),
            stringResource(Res.string.editor_add_block_shift_click_hint)
        )
    ) {
        Box(
            modifier = Modifier
                .size(AddBlockButtonWidth, BlockDragHandleHeight)
                .desktopPointerCursor(DesktopCursor.HAND)
                .onGloballyPositioned { coordinates -> state.layoutRegistry.rememberAddButton(blockId, coordinates) }
                .semantics(mergeDescendants = true) {
                    role = Role.Button
                    onClick {
                        latestOnAddBlockBelow()
                        true
                    }
                }
                .pointerInput(blockId) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        if (!currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
                        down.consume()
                        val addsAbove = currentEvent.keyboardModifiers.isShiftPressed
                        val release = waitForUpOrCancellation() ?: return@awaitEachGesture
                        release.consume()
                        if (addsAbove) latestOnAddBlockAbove() else latestOnAddBlockBelow()
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(Res.drawable.plus),
                contentDescription = stringResource(Res.string.editor_add_block_below_sentence_case),
                tint = dragHandleIconColor(),
                modifier = Modifier.size(BlockAddIconSize)
            )
        }
    }
}

/** Shows the handle that drags the block, or the selected blocks, and opens the block menu on click or right-click. */
@Composable
fun BlockDragHandle(
    blockId: String,
    state: BlockDragState,
    blockIdsToMove: () -> Set<String>,
    onOpenBlockMenu: ((pointInWindow: Offset) -> Unit)?
) {
    val latestBlockIdsToMove by rememberUpdatedState(blockIdsToMove)
    val latestOnOpenBlockMenu by rememberUpdatedState(onOpenBlockMenu)
    DisposableEffect(state, blockId) {
        onDispose { state.layoutRegistry.forgetHandle(blockId) }
    }
    IconTooltip(text = stringResource(Res.string.editor_drag_to_move)) {
        Box(
            modifier = Modifier
                .size(BlockDragHandleWidth, BlockDragHandleHeight)
                .desktopPointerCursor(DesktopCursor.HAND)
                .onGloballyPositioned { coordinates -> state.layoutRegistry.rememberHandle(blockId, coordinates) }
                .pointerInput(blockId, state) {
                    fun openBlockMenuAt(positionInHandle: Offset) {
                        val handle = state.layoutRegistry.coordinatesOfHandle(blockId)?.takeIf { it.isAttached } ?: return
                        latestOnOpenBlockMenu?.invoke(handle.localToWindow(positionInHandle))
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        if (currentEvent.buttons.isSecondaryPressed) {
                            openBlockMenuAt(down.position)
                            return@awaitEachGesture
                        }
                        val dragStart = awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                        if (dragStart == null) {
                            if (currentEvent.type == PointerEventType.Release) openBlockMenuAt(down.position)
                            return@awaitEachGesture
                        }
                        val coordinates = state.layoutRegistry.coordinatesOfHandle(blockId)?.takeIf { it.isAttached }
                            ?: return@awaitEachGesture
                        dragStart.consume()
                        state.startDragging(
                            grabbedBlockId = blockId,
                            blockIdsToMove = latestBlockIdsToMove(),
                            pointerInWindow = coordinates.localToWindow(dragStart.position)
                        )
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.DragIndicator,
                contentDescription = stringResource(Res.string.editor_move_block),
                tint = dragHandleIconColor(),
                modifier = Modifier.size(BlockDragHandleIconSize)
            )
        }
    }
}
