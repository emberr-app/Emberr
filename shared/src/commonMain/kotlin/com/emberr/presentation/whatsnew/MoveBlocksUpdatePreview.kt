package com.emberr.presentation.whatsnew

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.format.decimalText
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.controls.EmberrCheckbox
import com.emberr.presentation.shared.editor.move.VisibleGutterButtonsWidth
import com.emberr.ui.theme.LocalAppIsDark
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.whatsnew_preview_move_block_1
import emberr.shared.generated.resources.whatsnew_preview_move_block_2
import emberr.shared.generated.resources.whatsnew_preview_move_block_3
import emberr.shared.generated.resources.whatsnew_preview_move_block_4
import emberr.shared.generated.resources.whatsnew_preview_move_block_5
import emberr.shared.generated.resources.whatsnew_preview_move_title
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

private val MovePreviewBlockTexts = listOf(
    Res.string.whatsnew_preview_move_block_1,
    Res.string.whatsnew_preview_move_block_2,
    Res.string.whatsnew_preview_move_block_3,
    Res.string.whatsnew_preview_move_block_4,
    Res.string.whatsnew_preview_move_block_5
)
private val StartingBlockOrder = listOf(0, 1, 2, 3, 4)
private const val DESKTOP_DRAGGED_BLOCK = 3
private val DesktopOrderAfterDrop = listOf(0, 3, 1, 2, 4)
private const val DESKTOP_SHORTCUT_BLOCK = 0
private val DesktopOrderAfterShortcut = listOf(3, 0, 1, 2, 4)
private const val PHONE_FIRST_SELECTED_BLOCK = 3
private const val PHONE_HELD_BLOCK = 4
private val PhoneOrderAfterDrop = listOf(0, 3, 4, 1, 2)
private const val DROP_TARGET_SLOT = 1
private val ShortcutKeys = listOf("Ctrl", "Shift", "↓")
private val DesktopRowHeight = 36.dp
private val PhoneRowHeight = 40.dp
private val DesktopListStart = 40.dp
private val PhoneListStart = 24.dp
private val DesktopListTextWidth = 440.dp
private val SelectedBackgroundSideRoom = 8.dp
private const val MOVED_BLOCK_FADE_MILLIS = 150
private const val BLOCK_SHIFT_MILLIS = 220
private const val POINTER_FADE_MILLIS = 200
private const val SELECTED_BACKGROUND_FADE_MILLIS = 150

@Composable
internal fun MoveBlocksUpdatePreview() {
    val rowHeight = if (isDesktopPlatform) DesktopRowHeight else PhoneRowHeight
    val gutterWidth = if (isDesktopPlatform) VisibleGutterButtonsWidth else 0.dp
    val listStart = if (isDesktopPlatform) DesktopListStart else PhoneListStart
    val blockTexts = MovePreviewBlockTexts.map { stringResource(it) }
    val contentAlpha = remember { Animatable(0f) }
    val state = remember { MovePreviewState() }

    LaunchedEffect(Unit) {
        while (true) {
            state.reset()
            delay(250.milliseconds)
            contentAlpha.animateTo(1f, tween(350))
            delay(500.milliseconds)

            if (isDesktopPlatform) {
                state.playDesktopSteps()
            } else {
                state.playPhoneSteps()
            }

            contentAlpha.animateTo(0f, tween(350))
        }
    }

    val movingIndexes = state.movingBlocks.map { state.blockOrder.indexOf(it) }
    val noMoveSlots = if (movingIndexes.isEmpty()) IntRange.EMPTY else movingIndexes.min()..movingIndexes.max() + 1
    val copyCenterSlot = ((state.copyTop.value.dp + rowHeight / 2) / rowHeight).roundToInt()
    val dropLineSlot = copyCenterSlot.takeIf { state.draggedBlock != null && it !in noMoveSlots }

    UpdatePreviewFrame {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = UpdatePreviewNoteTopPadding)
                .graphicsLayer { alpha = contentAlpha.value }
        ) {
            UpdatePreviewNoteTopButtons(modifier = Modifier.padding(horizontal = 16.dp))
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = stringResource(Res.string.whatsnew_preview_move_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(start = listStart + gutterWidth, end = 24.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .padding(start = listStart, end = if (isDesktopPlatform) 0.dp else PhoneListStart)
                    .then(if (isDesktopPlatform) Modifier.width(gutterWidth + DesktopListTextWidth) else Modifier.fillMaxWidth())
                    .height(rowHeight * StartingBlockOrder.size)
            ) {
                StartingBlockOrder.forEach { block ->
                    key(block) {
                        val rowTop by animateDpAsState(
                            targetValue = rowHeight * state.blockOrder.indexOf(block),
                            animationSpec = if (block in state.snappingBlocks) snap() else tween(BLOCK_SHIFT_MILLIS, easing = FastOutSlowInEasing)
                        )
                        val rowAlpha by animateFloatAsState(
                            targetValue = if (block in state.movingBlocks) UPDATE_PREVIEW_MOVED_BLOCK_ALPHA else 1f,
                            animationSpec = tween(MOVED_BLOCK_FADE_MILLIS)
                        )
                        MovePreviewBlockRow(
                            text = blockTexts[block],
                            rowHeight = rowHeight,
                            gutterWidth = gutterWidth,
                            isGutterShown = state.hoveredBlock == block,
                            isSelected = block in state.selectedBlocks,
                            showsCaret = state.caretBlock == block,
                            modifier = Modifier
                                .offset(y = rowTop)
                                .graphicsLayer { alpha = rowAlpha }
                        )
                    }
                }
                if (dropLineSlot != null) {
                    Box(
                        modifier = Modifier
                            .offset(y = rowHeight * dropLineSlot - UpdatePreviewDropLineThickness / 2)
                            .padding(start = gutterWidth)
                            .fillMaxWidth()
                            .height(UpdatePreviewDropLineThickness)
                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                    )
                }
                state.draggedBlock?.let { block ->
                    Box(
                        modifier = Modifier
                            .offset(y = state.copyTop.value.dp)
                            .graphicsLayer { alpha = UPDATE_PREVIEW_DRAGGED_COPY_ALPHA }
                    ) {
                        MovePreviewBlockRow(
                            text = blockTexts[block],
                            rowHeight = rowHeight,
                            gutterWidth = gutterWidth,
                            isGutterShown = false,
                            isSelected = block in state.selectedBlocks,
                            showsCaret = false
                        )
                        if (state.movingBlocks.size > 1) {
                            Text(
                                text = decimalText(state.movingBlocks.size.toDouble(), minimumFractionDigits = 0, maximumFractionDigits = 0),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 8.dp, end = 16.dp)
                            )
                        }
                    }
                }
                if (isDesktopPlatform) {
                    UpdatePreviewDesktopPointer(position = state.pointer, isShown = state.isPointerShown)
                } else {
                    MovePreviewTouchDot(position = state.pointer, isShown = state.isPointerShown)
                }
            }
        }
        if (isDesktopPlatform) {
            UpdatePreviewCornerKeyCaps(keys = ShortcutKeys, isShown = state.areKeysShown)
        }
    }
}

@Composable
private fun MovePreviewBlockRow(
    text: String,
    rowHeight: Dp,
    gutterWidth: Dp,
    isGutterShown: Boolean,
    isSelected: Boolean,
    showsCaret: Boolean,
    modifier: Modifier = Modifier
) {
    val selectedColor = MaterialTheme.colorScheme.primary.copy(alpha = if (LocalAppIsDark.current) 0.15f else 0.1f)
    val backgroundColor by animateColorAsState(
        targetValue = if (isSelected) selectedColor else selectedColor.copy(alpha = 0f),
        animationSpec = tween(SELECTED_BACKGROUND_FADE_MILLIS)
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(rowHeight)
    ) {
        if (gutterWidth > 0.dp) {
            UpdatePreviewBlockGutterButtons(isShown = isGutterShown, modifier = Modifier.align(Alignment.CenterStart))
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(start = gutterWidth)
                .fillMaxSize()
                .drawBehind {
                    val sideRoom = SelectedBackgroundSideRoom.toPx()
                    drawRect(
                        color = backgroundColor,
                        topLeft = Offset(-sideRoom, 0f),
                        size = Size(size.width + sideRoom * 2, size.height)
                    )
                }
        ) {
            Box(
                modifier = Modifier
                    .padding(end = 4.dp)
                    .size(24.dp),
                contentAlignment = Alignment.Center
            ) {
                EmberrCheckbox(checked = false, onCheckedChange = null)
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (showsCaret) {
                UpdatePreviewCaret(height = 22.dp)
            }
        }
    }
}

@Composable
private fun MovePreviewTouchDot(position: UpdatePreviewPointerPosition, isShown: Boolean) {
    val touchAlpha by animateFloatAsState(if (isShown) 1f else 0f, tween(POINTER_FADE_MILLIS))

    UpdatePreviewTouchDot(
        modifier = Modifier
            .offset(
                x = position.x.value.dp - UpdatePreviewTouchDotSize / 2,
                y = position.y.value.dp - UpdatePreviewTouchDotSize / 2
            )
            .graphicsLayer { alpha = touchAlpha }
    )
}

private class MovePreviewState {
    val pointer = UpdatePreviewPointerPosition()
    val copyTop = Animatable(0f)
    var blockOrder by mutableStateOf(StartingBlockOrder)
    var hoveredBlock by mutableStateOf<Int?>(null)
    var caretBlock by mutableStateOf<Int?>(null)
    var selectedBlocks by mutableStateOf(emptySet<Int>())
    var movingBlocks by mutableStateOf(emptySet<Int>())
    var snappingBlocks by mutableStateOf(emptySet<Int>())
    var draggedBlock by mutableStateOf<Int?>(null)
    var isPointerShown by mutableStateOf(false)
    var areKeysShown by mutableStateOf(false)

    fun reset() {
        blockOrder = StartingBlockOrder
        hoveredBlock = null
        caretBlock = null
        selectedBlocks = emptySet()
        movingBlocks = emptySet()
        snappingBlocks = emptySet()
        draggedBlock = null
        isPointerShown = false
        areKeysShown = false
    }

    suspend fun dragCopyTo(slot: Int, rowHeight: Dp, pointerX: Dp, pointerOffsetInCopy: Dp, durationMillis: Int) {
        val copyTarget = rowHeight * slot - rowHeight / 2
        coroutineScope {
            launch { copyTop.animateTo(copyTarget.value, tween(durationMillis, easing = FastOutSlowInEasing)) }
            launch { pointer.moveTo(pointerX, copyTarget + pointerOffsetInCopy, durationMillis) }
        }
    }
}

private suspend fun MovePreviewState.playDesktopSteps() {
    val rowHeight = DesktopRowHeight
    val gutterWidth = VisibleGutterButtonsWidth
    val handleX = UpdatePreviewHandleCenterX
    val pointerOffsetInCopy = rowHeight / 2
    pointer.snapTo(gutterWidth + 260.dp, rowHeight * 5 + 30.dp)
    isPointerShown = true
    pointer.moveTo(gutterWidth + 150.dp, rowHeight * DESKTOP_DRAGGED_BLOCK + pointerOffsetInCopy, 700)
    hoveredBlock = DESKTOP_DRAGGED_BLOCK
    delay(400.milliseconds)
    pointer.moveTo(handleX, rowHeight * DESKTOP_DRAGGED_BLOCK + pointerOffsetInCopy, 550)
    delay(300.milliseconds)
    copyTop.snapTo((rowHeight * DESKTOP_DRAGGED_BLOCK).value)
    draggedBlock = DESKTOP_DRAGGED_BLOCK
    selectedBlocks = setOf(DESKTOP_DRAGGED_BLOCK)
    movingBlocks = setOf(DESKTOP_DRAGGED_BLOCK)
    hoveredBlock = null
    delay(200.milliseconds)
    dragCopyTo(DROP_TARGET_SLOT, rowHeight, handleX, pointerOffsetInCopy, 1000)
    delay(350.milliseconds)
    snappingBlocks = setOf(DESKTOP_DRAGGED_BLOCK)
    blockOrder = DesktopOrderAfterDrop
    draggedBlock = null
    movingBlocks = emptySet()
    hoveredBlock = DESKTOP_DRAGGED_BLOCK
    delay(700.milliseconds)
    selectedBlocks = emptySet()
    snappingBlocks = emptySet()
    pointer.moveTo(gutterWidth + 70.dp, rowHeight / 2, 600)
    hoveredBlock = DESKTOP_SHORTCUT_BLOCK
    delay(250.milliseconds)
    caretBlock = DESKTOP_SHORTCUT_BLOCK
    delay(450.milliseconds)
    isPointerShown = false
    hoveredBlock = null
    delay(600.milliseconds)
    areKeysShown = true
    delay(200.milliseconds)
    blockOrder = DesktopOrderAfterShortcut
    delay(250.milliseconds)
    areKeysShown = false
    delay(2200.milliseconds)
}

private suspend fun MovePreviewState.playPhoneSteps() {
    val rowHeight = PhoneRowHeight
    val pointerOffsetInCopy = rowHeight / 2
    pointer.snapTo(170.dp, rowHeight * PHONE_FIRST_SELECTED_BLOCK + pointerOffsetInCopy)
    isPointerShown = true
    delay(550.milliseconds)
    selectedBlocks = setOf(PHONE_FIRST_SELECTED_BLOCK)
    delay(250.milliseconds)
    isPointerShown = false
    delay(500.milliseconds)
    pointer.snapTo(140.dp, rowHeight * PHONE_HELD_BLOCK + pointerOffsetInCopy)
    isPointerShown = true
    delay(150.milliseconds)
    selectedBlocks = setOf(PHONE_FIRST_SELECTED_BLOCK, PHONE_HELD_BLOCK)
    delay(150.milliseconds)
    isPointerShown = false
    delay(500.milliseconds)
    pointer.snapTo(190.dp, rowHeight * PHONE_HELD_BLOCK + pointerOffsetInCopy)
    isPointerShown = true
    delay(500.milliseconds)
    copyTop.snapTo((rowHeight * PHONE_HELD_BLOCK).value)
    draggedBlock = PHONE_HELD_BLOCK
    movingBlocks = setOf(PHONE_FIRST_SELECTED_BLOCK, PHONE_HELD_BLOCK)
    delay(350.milliseconds)
    dragCopyTo(DROP_TARGET_SLOT, rowHeight, 190.dp, pointerOffsetInCopy, 1100)
    delay(350.milliseconds)
    snappingBlocks = movingBlocks
    blockOrder = PhoneOrderAfterDrop
    draggedBlock = null
    movingBlocks = emptySet()
    isPointerShown = false
    delay(1000.milliseconds)
    selectedBlocks = emptySet()
    snappingBlocks = emptySet()
    delay(1400.milliseconds)
}
