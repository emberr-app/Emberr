// The What's New preview that turns on the In-Progress To-dos plugin and marks a to-do in progress from its checkbox menu.
package com.emberr.presentation.whatsnew

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.settings.components.SettingsGroup
import com.emberr.presentation.settings.components.SettingsToggleRow
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import com.emberr.presentation.shared.components.controls.EmberrCheckbox
import com.emberr.presentation.shared.components.menus.EmberrMenuIconSize
import com.emberr.presentation.whatsnew.shared.UPDATE_PREVIEW_POINTER_MOVE_MILLIS
import com.emberr.presentation.whatsnew.shared.UpdatePreviewFrame
import com.emberr.presentation.whatsnew.shared.UpdatePreviewLineHeight
import com.emberr.presentation.whatsnew.shared.UpdatePreviewLongPause
import com.emberr.presentation.whatsnew.shared.UpdatePreviewMenu
import com.emberr.presentation.whatsnew.shared.UpdatePreviewMenuRow
import com.emberr.presentation.whatsnew.shared.UpdatePreviewPointerPosition
import com.emberr.presentation.whatsnew.shared.UpdatePreviewScene
import com.emberr.presentation.whatsnew.shared.UpdatePreviewShortPause
import com.emberr.presentation.whatsnew.shared.UpdatePreviewStepPause
import com.emberr.presentation.whatsnew.shared.UpdatePreviewTapPoint
import com.emberr.presentation.whatsnew.shared.UpdatePreviewTargets
import com.emberr.presentation.whatsnew.shared.UpdatePreviewTodoLine
import com.emberr.presentation.whatsnew.shared.loopUpdatePreview
import com.emberr.presentation.whatsnew.shared.moveTo
import com.emberr.presentation.whatsnew.shared.updatePreviewMenuDroppedFrom
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.daily_today
import emberr.shared.generated.resources.editor_in_progress
import emberr.shared.generated.resources.editor_task_status_done
import emberr.shared.generated.resources.editor_task_status_to_do
import emberr.shared.generated.resources.settings_plugin_in_progress_todos
import emberr.shared.generated.resources.settings_plugin_in_progress_todos_footnote
import emberr.shared.generated.resources.settings_plugin_reset
import emberr.shared.generated.resources.settings_plugin_width_per_note
import emberr.shared.generated.resources.settings_plugin_width_per_note_footnote
import emberr.shared.generated.resources.settings_section_plugins
import emberr.shared.generated.resources.whatsnew_preview_inbox_bank
import emberr.shared.generated.resources.whatsnew_preview_plugins_todo
import emberr.shared.generated.resources.whatsnew_preview_priorities_gift
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

private const val SWITCH_TARGET = "switch"
private const val CHECKBOX_TARGET = "checkbox"
private const val IN_PROGRESS_ROW_TARGET = "in_progress_row"
private const val SWITCH_X_SHARE = 0.92f
private const val EXPLANATION_ALPHA = 0.55f
private const val TODO_ALPHA_BEFORE_PLUGIN = 0.4f
private val SceneTopPadding = 36.dp
private val SceneSidePadding = 24.dp
private val DesktopColumnGap = 48.dp
private val DesktopSettingsWidth = 440.dp
private val DesktopNoteWidth = 360.dp
private val PhoneGapBeforeNote = 28.dp
private val PageTitleStartPadding = 16.dp
private val CardSidePadding = 16.dp
private val ExplanationBottomPadding = if (isDesktopPlatform) 14.dp else 18.dp
private val ResetButtonBottomPadding = 16.dp
private val NoteTitleBottomPadding = 8.dp
private val StatusMenuStartInset = 20.dp
private val StatusMenuDesktopWidth = 200.dp
private val PointerStartX = 300.dp
private val PointerStartY = 400.dp

/** The rows of the to-do status menu. */
private enum class PreviewTaskStatus { TO_DO, IN_PROGRESS, DONE }

/** Loops the plugin steps: turn the switch on, hold the to-do's checkbox, pick In progress. */
@Composable
internal fun PluginsUpdatePreview() {
    val contentAlpha = remember { Animatable(0f) }
    val pointer = remember { UpdatePreviewPointerPosition() }
    val targets = remember { UpdatePreviewTargets() }
    var isPointerShown by remember { mutableStateOf(false) }
    var isPluginOn by remember { mutableStateOf(false) }
    var isStatusMenuShown by remember { mutableStateOf(false) }
    var isInProgressHighlighted by remember { mutableStateOf(false) }
    var isTodoInProgress by remember { mutableStateOf(false) }
    var checkboxTopLeft by remember { mutableStateOf(DpOffset.Zero) }
    var checkboxBottomLeft by remember { mutableStateOf(DpOffset.Zero) }

    // Replays the preview steps forever while the preview is on screen.
    LaunchedEffect(Unit) {
        loopUpdatePreview(
            contentAlpha = contentAlpha,
            reset = {
                isPluginOn = false
                isStatusMenuShown = false
                isInProgressHighlighted = false
                isTodoInProgress = false
                pointer.snapTo(PointerStartX, PointerStartY)
            },
            steps = {
                delay(UpdatePreviewStepPause)
                isPointerShown = true
                pointer.moveTo(targets.pointIn(SWITCH_TARGET, xShare = SWITCH_X_SHARE))
                delay(UpdatePreviewShortPause)
                isPluginOn = true
                delay(UpdatePreviewLongPause)
                pointer.moveTo(targets.pointIn(CHECKBOX_TARGET))
                delay(UpdatePreviewStepPause)
                checkboxTopLeft = targets.topLeftOf(CHECKBOX_TARGET)
                checkboxBottomLeft = targets.bottomLeftOf(CHECKBOX_TARGET)
                isStatusMenuShown = true
                delay(UpdatePreviewStepPause)
                pointer.moveTo(targets.pointIn(IN_PROGRESS_ROW_TARGET))
                isInProgressHighlighted = true
                delay(UpdatePreviewStepPause)
                isStatusMenuShown = false
                isTodoInProgress = true
                delay(UpdatePreviewShortPause)
                pointer.moveTo(PointerStartX, PointerStartY, UPDATE_PREVIEW_POINTER_MOVE_MILLIS)
                isPointerShown = false
            }
        )
    }

    UpdatePreviewFrame {
        UpdatePreviewScene(contentAlpha = contentAlpha, targets = targets) {
            if (isDesktopPlatform) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(DesktopColumnGap),
                    modifier = Modifier.padding(top = SceneTopPadding, start = SceneSidePadding, end = SceneSidePadding)
                ) {
                    Box(modifier = Modifier.width(DesktopSettingsWidth)) {
                        PluginSettingsPage(isPluginOn = isPluginOn, targets = targets)
                    }
                    Box(modifier = Modifier.width(DesktopNoteWidth)) {
                        PluginNote(isPluginOn = isPluginOn, isTodoInProgress = isTodoInProgress, targets = targets)
                    }
                }
            } else {
                Column(modifier = Modifier.padding(top = SceneTopPadding)) {
                    PluginSettingsPage(isPluginOn = isPluginOn, targets = targets)
                    Spacer(modifier = Modifier.height(PhoneGapBeforeNote))
                    Box(modifier = Modifier.padding(horizontal = SceneSidePadding)) {
                        PluginNote(isPluginOn = isPluginOn, isTodoInProgress = isTodoInProgress, targets = targets)
                    }
                }
            }
            StatusMenu(
                isShown = isStatusMenuShown,
                isInProgressHighlighted = isInProgressHighlighted,
                checkboxTopLeft = checkboxTopLeft,
                checkboxBottomLeft = checkboxBottomLeft,
                targets = targets
            )
            UpdatePreviewTapPoint(position = pointer, isShown = isPointerShown)
        }
    }
}

/** The Plugins page title, the In-Progress To-dos card and, on desktop, the Width per Note card below it, left off. */
@Composable
private fun PluginSettingsPage(isPluginOn: Boolean, targets: UpdatePreviewTargets) {
    Column {
        Text(
            text = stringResource(Res.string.settings_section_plugins),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(start = PageTitleStartPadding)
        )
        PluginCard(
            title = stringResource(Res.string.settings_plugin_in_progress_todos),
            explanation = stringResource(Res.string.settings_plugin_in_progress_todos_footnote),
            isOn = isPluginOn,
            switchModifier = targets.targetModifier(SWITCH_TARGET)
        )
        if (isDesktopPlatform) {
            PluginCard(
                title = stringResource(Res.string.settings_plugin_width_per_note),
                explanation = stringResource(Res.string.settings_plugin_width_per_note_footnote),
                isOn = false
            )
        }
    }
}

/** One plugin card like the real Plugins page: its name and switch, what it does, then on desktop its Reset button, left out on phones to give the note room. */
@Composable
private fun PluginCard(title: String, explanation: String, isOn: Boolean, switchModifier: Modifier = Modifier) {
    SettingsGroup(title = null) {
        Box(modifier = switchModifier) {
            SettingsToggleRow(title = title, isChecked = isOn, onCheckedChange = {})
        }
        Text(
            text = explanation,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = EXPLANATION_ALPHA),
            modifier = Modifier.padding(start = CardSidePadding, end = CardSidePadding, bottom = ExplanationBottomPadding)
        )
        if (isDesktopPlatform) {
            EmberrButtonSecondary(
                text = stringResource(Res.string.settings_plugin_reset),
                onClick = {},
                modifier = Modifier.padding(start = CardSidePadding, bottom = ResetButtonBottomPadding)
            )
        }
    }
}

/** A short note of to-dos, the chosen one faded until the plugin is on. */
@Composable
private fun PluginNote(isPluginOn: Boolean, isTodoInProgress: Boolean, targets: UpdatePreviewTargets) {
    Column {
        Text(
            text = stringResource(Res.string.daily_today),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(bottom = NoteTitleBottomPadding)
        )
        Box {
            Box(modifier = Modifier.graphicsLayer { alpha = if (isPluginOn) 1f else TODO_ALPHA_BEFORE_PLUGIN }) {
                UpdatePreviewTodoLine(
                    text = stringResource(Res.string.whatsnew_preview_plugins_todo),
                    isChecked = false,
                    isInProgress = isTodoInProgress
                )
                Box(modifier = Modifier.size(UpdatePreviewLineHeight, UpdatePreviewLineHeight).then(targets.targetModifier(CHECKBOX_TARGET)))
            }
            Column(modifier = Modifier.padding(top = UpdatePreviewLineHeight)) {
                UpdatePreviewTodoLine(text = stringResource(Res.string.whatsnew_preview_inbox_bank), isChecked = true)
                UpdatePreviewTodoLine(text = stringResource(Res.string.whatsnew_preview_priorities_gift), isChecked = false)
            }
        }
    }
}

/** The to-do status menu, dropped from the held checkbox, or opened above it when there is no room below. */
@Composable
private fun StatusMenu(
    isShown: Boolean,
    isInProgressHighlighted: Boolean,
    checkboxTopLeft: DpOffset,
    checkboxBottomLeft: DpOffset,
    targets: UpdatePreviewTargets
) {
    UpdatePreviewMenu(
        isShown = isShown,
        modifier = Modifier.updatePreviewMenuDroppedFrom(
            anchorX = checkboxTopLeft.x + StatusMenuStartInset,
            belowY = checkboxBottomLeft.y,
            aboveY = checkboxTopLeft.y
        ),
        desktopWidth = StatusMenuDesktopWidth
    ) {
        PreviewTaskStatus.entries.forEach { status ->
            Box(modifier = if (status == PreviewTaskStatus.IN_PROGRESS) targets.targetModifier(IN_PROGRESS_ROW_TARGET) else Modifier) {
                UpdatePreviewMenuRow(
                    label = statusLabel(status),
                    isHighlighted = status == PreviewTaskStatus.IN_PROGRESS && isInProgressHighlighted,
                    icon = { StatusIcon(status) }
                )
            }
        }
    }
}

/** A small checkbox drawn empty, half filled or ticked to match the status. */
@Composable
private fun StatusIcon(status: PreviewTaskStatus) {
    EmberrCheckbox(
        checked = status == PreviewTaskStatus.DONE,
        onCheckedChange = null,
        checkboxSize = EmberrMenuIconSize,
        isInProgress = status == PreviewTaskStatus.IN_PROGRESS
    )
}

/** The status's name on its menu row. */
@Composable
private fun statusLabel(status: PreviewTaskStatus): String = when (status) {
    PreviewTaskStatus.TO_DO -> stringResource(Res.string.editor_task_status_to_do)
    PreviewTaskStatus.IN_PROGRESS -> stringResource(Res.string.editor_in_progress)
    PreviewTaskStatus.DONE -> stringResource(Res.string.editor_task_status_done)
}
