package com.emberr.presentation.shared.editor.move

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.IconTooltip
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.editor_drag_to_move
import emberr.shared.generated.resources.editor_move_block
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import org.jetbrains.compose.resources.stringResource

private val BlockDragHandleWidth = 24.dp
private val BlockDragHandleHeight = 24.dp
private val BlockDragHandleGapBeforeContent = 4.dp
private val BlockDragHandleIconSize = 22.dp
private const val TypingPauseBeforeHandleShowsMillis = 1000L
private const val DragHandleIconAlpha = 0.4f

@Composable
internal fun dragHandleIconColor(): Color = MaterialTheme.colorScheme.onSurface.copy(alpha = DragHandleIconAlpha)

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

fun Modifier.inBlockGutter(contentStart: Dp, firstLineTop: Dp, firstLineHeight: Dp?): Modifier = offset(
    x = (contentStart - BlockDragHandleWidth - BlockDragHandleGapBeforeContent).coerceAtLeast(0.dp),
    y = firstLineTop + ((firstLineHeight ?: BlockDragHandleHeight) - BlockDragHandleHeight) / 2
)

@Composable
fun BlockDragHandle(
    blockId: String,
    state: BlockDragState,
    blockIdsToMove: () -> Set<String>,
    modifier: Modifier = Modifier
) {
    val latestBlockIdsToMove by rememberUpdatedState(blockIdsToMove)
    val handleCoordinates = remember { HandleCoordinates() }
    DisposableEffect(state, blockId) {
        onDispose { state.forgetHandle(blockId) }
    }
    Box(modifier = modifier) {
        IconTooltip(text = stringResource(Res.string.editor_drag_to_move)) {
            Box(
                modifier = Modifier
                    .size(BlockDragHandleWidth, BlockDragHandleHeight)
                    .onGloballyPositioned { coordinates ->
                        handleCoordinates.current = coordinates
                        state.rememberHandle(blockId, coordinates)
                    }
                    .pointerInput(blockId, state) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            down.consume()
                            val dragStart = awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                                ?: return@awaitEachGesture
                            val coordinates = handleCoordinates.current?.takeIf { it.isAttached } ?: return@awaitEachGesture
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
}

private class HandleCoordinates {
    var current: LayoutCoordinates? = null
}
