package com.emberr.presentation.settings.layout

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.restartApplication
import com.emberr.presentation.shared.editor.ActiveEditorRegistry
import kotlinx.coroutines.launch
import com.emberr.presentation.shared.components.SmallRoundedCornerShape
import com.emberr.presentation.shared.components.emberrControlContainerColor
import com.emberr.presentation.shared.components.shrinkToFitOneLine
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.settings_auto_hide_title_bar
import emberr.shared.generated.resources.settings_auto_hide_title_bar_hint
import emberr.shared.generated.resources.settings_custom_title_bar
import emberr.shared.generated.resources.settings_restart_now
import emberr.shared.generated.resources.settings_show_scrollbar
import emberr.shared.generated.resources.settings_subnote_opening
import org.jetbrains.compose.resources.stringResource
import com.emberr.presentation.settings.components.SettingsChoice
import com.emberr.presentation.settings.components.SettingsChoiceRow
import com.emberr.presentation.settings.components.SettingsDivider
import com.emberr.presentation.settings.components.SettingsGroup
import com.emberr.presentation.settings.components.SettingsToggleRow

@Composable
internal fun WindowSettingsSection(
    subNoteOpenModeLabel: String,
    subNoteOpenModeChoices: List<SettingsChoice>,
    showScrollbar: Boolean,
    customWindowFrameEnabled: Boolean,
    autoHideTitleBar: Boolean,
    onShowScrollbarChange: (Boolean) -> Unit,
    onCustomWindowFrameChange: (Boolean) -> Unit,
    onAutoHideTitleBarChange: (Boolean) -> Unit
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
                coroutineScope.launch {
                    ActiveEditorRegistry.flushAllPending()
                    restartApplication()
                }
            }
            .padding(horizontal = 10.dp, vertical = 5.dp)
    )
}
