// Settings for the desktop window: linked notes, scrollbar, panel border and title bar.
package com.emberr.presentation.settings.layout

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.emberr.data.local.prefs.SyncConstants
import com.emberr.domain.util.system.isWindowsDesktop
import com.emberr.domain.util.system.restartApplication
import com.emberr.presentation.shared.editor.ActiveEditorRegistry
import kotlinx.coroutines.launch
import com.emberr.presentation.shared.components.controls.EmberrSlider
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.buttons.SmallRoundedCornerShape
import com.emberr.presentation.shared.components.controls.emberrControlContainerColor
import com.emberr.presentation.shared.components.text.shrinkToFitOneLine
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.settings_auto_hide_title_bar
import emberr.shared.generated.resources.settings_auto_hide_title_bar_hint
import emberr.shared.generated.resources.settings_custom_title_bar
import emberr.shared.generated.resources.settings_panel_border
import emberr.shared.generated.resources.settings_panel_border_width
import emberr.shared.generated.resources.settings_restart_now
import emberr.shared.generated.resources.settings_show_scrollbar
import emberr.shared.generated.resources.settings_subnote_opening
import emberr.shared.generated.resources.settings_toolbar_reset_to_default
import emberr.shared.generated.resources.undo_circle
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import com.emberr.presentation.settings.components.SettingsChoice
import com.emberr.presentation.settings.components.SettingsChoiceRow
import com.emberr.presentation.settings.components.SettingsDivider
import com.emberr.presentation.settings.components.SettingsGroup
import com.emberr.presentation.settings.components.SettingsToggleRow
import com.emberr.presentation.settings.components.settingsRowSize

private val PanelBorderWidthRange = 0f..16f

/** Shows the Window page of Settings; Windows has no title bar options, because it draws its own buttons. */
@Composable
internal fun WindowSettingsSection(
    subNoteOpenModeLabel: String,
    subNoteOpenModeChoices: List<SettingsChoice>,
    showScrollbar: Boolean,
    customWindowFrameEnabled: Boolean,
    autoHideTitleBar: Boolean,
    panelBorderEnabled: Boolean,
    panelBorderWidth: Float,
    onShowScrollbarChange: (Boolean) -> Unit,
    onCustomWindowFrameChange: (Boolean) -> Unit,
    onAutoHideTitleBarChange: (Boolean) -> Unit,
    onPanelBorderEnabledChange: (Boolean) -> Unit,
    onPanelBorderWidthChange: (Float) -> Unit
) {
    SettingsGroup(title = null) {
        SettingsChoiceRow(
            title = stringResource(Res.string.settings_subnote_opening),
            value = subNoteOpenModeLabel,
            choices = subNoteOpenModeChoices
        )
        SettingsDivider()
        SettingsToggleRow(
            title = stringResource(Res.string.settings_show_scrollbar),
            isChecked = showScrollbar,
            onCheckedChange = onShowScrollbarChange
        )
    }

    SettingsGroup(title = null) {
        SettingsToggleRow(
            title = stringResource(Res.string.settings_panel_border),
            isChecked = panelBorderEnabled,
            onCheckedChange = onPanelBorderEnabledChange
        )
        if (panelBorderEnabled) {
            SettingsDivider()
            Column(modifier = Modifier.fillMaxWidth().settingsRowSize()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(Res.string.settings_panel_border_width),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (panelBorderWidth != SyncConstants.DEFAULT_PANEL_BORDER_WIDTH) {
                        Spacer(Modifier.width(6.dp))
                        val resetLabel = stringResource(Res.string.settings_toolbar_reset_to_default)
                        IconTooltip(text = resetLabel) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .clickable { onPanelBorderWidthChange(SyncConstants.DEFAULT_PANEL_BORDER_WIDTH) }
                            ) {
                                Icon(
                                    painter = painterResource(Res.drawable.undo_circle),
                                    contentDescription = resetLabel,
                                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
                EmberrSlider(
                    value = panelBorderWidth,
                    onValueChange = onPanelBorderWidthChange,
                    valueRange = PanelBorderWidthRange
                )
            }
        }
    }

    if (!isWindowsDesktop) {
        TitleBarSettingsGroup(
            customWindowFrameEnabled = customWindowFrameEnabled,
            autoHideTitleBar = autoHideTitleBar,
            onCustomWindowFrameChange = onCustomWindowFrameChange,
            onAutoHideTitleBarChange = onAutoHideTitleBarChange
        )
    }
}

/** The switches for Emberr's own window frame and its hiding title bar. */
@Composable
private fun TitleBarSettingsGroup(
    customWindowFrameEnabled: Boolean,
    autoHideTitleBar: Boolean,
    onCustomWindowFrameChange: (Boolean) -> Unit,
    onAutoHideTitleBarChange: (Boolean) -> Unit
) {
    val customWindowFrameWhenOpened by rememberSaveable { mutableStateOf(customWindowFrameEnabled) }
    SettingsGroup(
        title = null,
        footnote = if (customWindowFrameEnabled) stringResource(Res.string.settings_auto_hide_title_bar_hint) else null
    ) {
        SettingsToggleRow(
            title = stringResource(Res.string.settings_custom_title_bar),
            isChecked = customWindowFrameEnabled,
            trailingAction = if (customWindowFrameEnabled != customWindowFrameWhenOpened) {
                { RestartNowChip() }
            } else {
                null
            },
            onCheckedChange = onCustomWindowFrameChange
        )
        if (customWindowFrameEnabled) {
            SettingsDivider()
            SettingsToggleRow(
                title = stringResource(Res.string.settings_auto_hide_title_bar),
                isChecked = autoHideTitleBar,
                onCheckedChange = onAutoHideTitleBarChange
            )
        }
    }
}

/** The button that restarts Emberr, so the window frame switch takes effect. */
@Composable
private fun RestartNowChip() {
    val coroutineScope = rememberCoroutineScope()

    Text(
        text = stringResource(Res.string.settings_restart_now),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        autoSize = shrinkToFitOneLine(MaterialTheme.typography.labelSmall),
        modifier = Modifier
            .clip(SmallRoundedCornerShape)
            .background(emberrControlContainerColor())
            .clickable {
                // Saves unfinished edits before the restart.
                coroutineScope.launch {
                    ActiveEditorRegistry.flushAllPending()
                    restartApplication()
                }
            }
            .padding(horizontal = 10.dp, vertical = 5.dp)
    )
}
