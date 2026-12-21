// The What's New preview that ticks subtasks one by one, then ticks their parent with the rest through the Tick all menu.
package com.emberr.presentation.whatsnew

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.editor.blockViews.checkbox.SubtaskCountLabel
import com.emberr.presentation.shared.editor.blockViews.checkbox.SubtaskProgress
import com.emberr.presentation.whatsnew.shared.UPDATE_PREVIEW_POINTER_MOVE_MILLIS
import com.emberr.presentation.whatsnew.shared.UpdatePreviewCheckboxCenterX
import com.emberr.presentation.whatsnew.shared.UpdatePreviewCloseUpDrawnWidth
import com.emberr.presentation.whatsnew.shared.UpdatePreviewFrame
import com.emberr.presentation.whatsnew.shared.UpdatePreviewLineHeight
import com.emberr.presentation.whatsnew.shared.UpdatePreviewMenu
import com.emberr.presentation.whatsnew.shared.UpdatePreviewMenuRow
import com.emberr.presentation.whatsnew.shared.UpdatePreviewNote
import com.emberr.presentation.whatsnew.shared.UpdatePreviewPointerPosition
import com.emberr.presentation.whatsnew.shared.UpdatePreviewShortPause
import com.emberr.presentation.whatsnew.shared.UpdatePreviewStepPause
import com.emberr.presentation.whatsnew.shared.UpdatePreviewSubtaskIndent
import com.emberr.presentation.whatsnew.shared.UpdatePreviewTapPoint
import com.emberr.presentation.whatsnew.shared.UpdatePreviewTargets
import com.emberr.presentation.whatsnew.shared.UpdatePreviewTodoLine
import com.emberr.presentation.whatsnew.shared.loopUpdatePreview
import com.emberr.presentation.whatsnew.shared.moveTo
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.editor_tick_only_this_task
import emberr.shared.generated.resources.editor_tick_with_subtasks
import emberr.shared.generated.resources.whatsnew_preview_subtasks_glasses
import emberr.shared.generated.resources.whatsnew_preview_subtasks_pans
import emberr.shared.generated.resources.whatsnew_preview_subtasks_parent
import emberr.shared.generated.resources.whatsnew_preview_subtasks_plates
import emberr.shared.generated.resources.whatsnew_preview_subtasks_title
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private const val TICK_ALL_ROW_TARGET = "tick_all_row"
private const val TICK_ALL_POINT_SHARE = 0.3f
private const val SUBTASKS_TICKED_BY_HAND = 1
private val CountStartGap = 8.dp
private val MenuOverlapWithParentLine = 4.dp
private val PointerRestX = 220.dp
private val PointerRestY = 190.dp

/** Loops the subtask steps: tick one subtask, tick the parent, pick Tick all. */
@Composable
internal fun SubtasksUpdatePreview() {
    val subtaskTexts = listOf(
        stringResource(Res.string.whatsnew_preview_subtasks_plates),
        stringResource(Res.string.whatsnew_preview_subtasks_glasses),
        stringResource(Res.string.whatsnew_preview_subtasks_pans)
    )
    val contentAlpha = remember { Animatable(0f) }
    val pointer = remember { UpdatePreviewPointerPosition() }
    val targets = remember { UpdatePreviewTargets() }
    val subtaskTicks = remember { List(subtaskTexts.size) { false }.toMutableStateList() }
    var isParentTicked by remember { mutableStateOf(false) }
    var isPointerShown by remember { mutableStateOf(false) }
    var isTickMenuShown by remember { mutableStateOf(false) }
    var isTickAllHighlighted by remember { mutableStateOf(false) }

    /** The center of a subtask's checkbox, counted from the top of the to-do lines. */
    fun subtaskCheckboxY(subtaskIndex: Int) = UpdatePreviewLineHeight * (subtaskIndex + 1) + UpdatePreviewLineHeight / 2

    // Replays the preview steps forever while the preview is on screen.
    LaunchedEffect(Unit) {
        loopUpdatePreview(
            contentAlpha = contentAlpha,
            reset = {
                subtaskTicks.indices.forEach { subtaskIndex -> subtaskTicks[subtaskIndex] = false }
                isParentTicked = false
                isTickMenuShown = false
                isTickAllHighlighted = false
                pointer.snapTo(PointerRestX, PointerRestY)
            },
            steps = {
                delay(UpdatePreviewStepPause)
                isPointerShown = true
                repeat(SUBTASKS_TICKED_BY_HAND) { subtaskIndex ->
                    pointer.moveTo(UpdatePreviewSubtaskIndent + UpdatePreviewCheckboxCenterX, subtaskCheckboxY(subtaskIndex), UPDATE_PREVIEW_POINTER_MOVE_MILLIS)
                    delay(UpdatePreviewShortPause)
                    subtaskTicks[subtaskIndex] = true
                    delay(UpdatePreviewStepPause)
                }
                pointer.moveTo(UpdatePreviewCheckboxCenterX, UpdatePreviewLineHeight / 2, UPDATE_PREVIEW_POINTER_MOVE_MILLIS)
                delay(UpdatePreviewShortPause)
                isTickMenuShown = true
                delay(UpdatePreviewStepPause)
                pointer.moveTo(targets.pointIn(TICK_ALL_ROW_TARGET, xShare = TICK_ALL_POINT_SHARE))
                isTickAllHighlighted = true
                delay(UpdatePreviewStepPause)
                isTickMenuShown = false
                isParentTicked = true
                subtaskTicks.indices.forEach { subtaskIndex -> subtaskTicks[subtaskIndex] = true }
                delay(UpdatePreviewShortPause)
                pointer.moveTo(PointerRestX, PointerRestY, UPDATE_PREVIEW_POINTER_MOVE_MILLIS)
                isPointerShown = false
            }
        )
    }

    val openSubtaskCount = subtaskTicks.count { isTicked -> !isTicked }
    val menuSubtaskCount = openSubtaskCount.coerceAtLeast(1)
    val progress = SubtaskProgress(doneCount = subtaskTicks.size - openSubtaskCount, totalCount = subtaskTicks.size)

    UpdatePreviewFrame(desktopDrawnWidth = UpdatePreviewCloseUpDrawnWidth) {
        Box(modifier = Modifier.graphicsLayer { alpha = contentAlpha.value }) {
            UpdatePreviewNote(title = stringResource(Res.string.whatsnew_preview_subtasks_title)) {
                Box(modifier = targets.sceneModifier()) {
                    Column {
                        UpdatePreviewTodoLine(
                            text = stringResource(Res.string.whatsnew_preview_subtasks_parent),
                            isChecked = isParentTicked,
                            trailing = { SubtaskCountLabel(progress = progress, modifier = Modifier.padding(start = CountStartGap)) }
                        )
                        subtaskTexts.forEachIndexed { subtaskIndex, subtaskText ->
                            UpdatePreviewTodoLine(text = subtaskText, isChecked = subtaskTicks[subtaskIndex], indentLevel = 1)
                        }
                    }
                    UpdatePreviewMenu(
                        isShown = isTickMenuShown,
                        modifier = Modifier.offset(y = UpdatePreviewLineHeight - MenuOverlapWithParentLine)
                    ) {
                        Box(modifier = targets.targetModifier(TICK_ALL_ROW_TARGET)) {
                            UpdatePreviewMenuRow(
                                label = pluralStringResource(Res.plurals.editor_tick_with_subtasks, menuSubtaskCount, menuSubtaskCount),
                                isHighlighted = isTickAllHighlighted
                            )
                        }
                        UpdatePreviewMenuRow(label = stringResource(Res.string.editor_tick_only_this_task), isHighlighted = false)
                    }
                    UpdatePreviewTapPoint(position = pointer, isShown = isPointerShown)
                }
            }
        }
    }
}
