// The Plugins settings page: one card per optional feature with its switch, a line explaining it and, when it saves something, a reset button.
package com.emberr.presentation.settings.plugins

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.emberr.domain.plugins.Plugin
import com.emberr.presentation.settings.components.SettingsGroup
import com.emberr.presentation.settings.components.SettingsToggleRow
import com.emberr.presentation.shared.components.buttons.EmberrButtonDanger
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import com.emberr.presentation.shared.components.dialogs.EmberrAlertDialog
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.common_cancel
import emberr.shared.generated.resources.settings_plugin_in_progress_todos
import emberr.shared.generated.resources.settings_plugin_in_progress_todos_footnote
import emberr.shared.generated.resources.settings_plugin_in_progress_todos_reset_message
import emberr.shared.generated.resources.settings_plugin_reset
import emberr.shared.generated.resources.settings_plugin_reset_dialog_title
import emberr.shared.generated.resources.settings_plugin_smart_math
import emberr.shared.generated.resources.settings_plugin_smart_math_footnote
import emberr.shared.generated.resources.settings_plugin_tabs
import emberr.shared.generated.resources.settings_plugin_tabs_footnote
import emberr.shared.generated.resources.settings_plugin_width_per_note
import emberr.shared.generated.resources.settings_plugin_width_per_note_footnote
import emberr.shared.generated.resources.settings_plugin_width_per_note_reset_message
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val ResetDialogMessageAlpha = 0.75f
private const val ExplanationAlpha = 0.55f
private val CardSidePadding = 16.dp
private val ExplanationBottomPadding = 14.dp
private val ResetButtonBottomPadding = 16.dp

/** Shows a card for every plugin and asks before resetting one. */
@Composable
internal fun PluginSettingsSection(
    enabledPlugins: Set<Plugin>,
    onPluginEnabledChange: (Plugin, Boolean) -> Unit,
    onResetPlugin: (Plugin) -> Unit
) {
    var pluginToReset by remember { mutableStateOf<Plugin?>(null) }

    for (plugin in Plugin.shownOnThisDevice()) {
        PluginCard(
            plugin = plugin,
            isEnabled = plugin in enabledPlugins,
            onEnabledChange = { isEnabled -> onPluginEnabledChange(plugin, isEnabled) },
            onResetClick = { pluginToReset = plugin }
        )
    }

    val shownPluginToReset = pluginToReset
    val resetMessage = shownPluginToReset?.resetMessageResource
    if (shownPluginToReset != null && resetMessage != null) {
        ResetPluginDialog(
            plugin = shownPluginToReset,
            message = stringResource(resetMessage),
            onDismiss = { pluginToReset = null },
            onReset = {
                pluginToReset = null
                onResetPlugin(shownPluginToReset)
            }
        )
    }
}

/** One plugin's card: its name and switch on the top row, then what it does, then its Reset button when there is something to reset. */
@Composable
private fun PluginCard(
    plugin: Plugin,
    isEnabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    onResetClick: () -> Unit
) {
    SettingsGroup(title = null) {
        SettingsToggleRow(
            title = stringResource(plugin.titleResource),
            isChecked = isEnabled,
            onCheckedChange = onEnabledChange
        )
        Text(
            text = stringResource(plugin.explanationResource),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = ExplanationAlpha),
            modifier = Modifier.padding(start = CardSidePadding, end = CardSidePadding, bottom = ExplanationBottomPadding)
        )
        if (plugin.resetMessageResource != null) {
            EmberrButtonSecondary(
                text = stringResource(Res.string.settings_plugin_reset),
                onClick = onResetClick,
                modifier = Modifier.padding(start = CardSidePadding, bottom = ResetButtonBottomPadding)
            )
        }
    }
}

/** Asks before clearing what the plugin saved, saying what goes away. */
@Composable
private fun ResetPluginDialog(plugin: Plugin, message: String, onDismiss: () -> Unit, onReset: () -> Unit) {
    EmberrAlertDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.settings_plugin_reset_dialog_title, stringResource(plugin.titleResource))
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = ResetDialogMessageAlpha)
        )
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            EmberrButtonSecondary(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )
            EmberrButtonDanger(
                text = stringResource(Res.string.settings_plugin_reset),
                onClick = onReset,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/** The plugin's name on its switch. */
internal val Plugin.titleResource: StringResource
    get() = when (this) {
        Plugin.SMART_MATH -> Res.string.settings_plugin_smart_math
        Plugin.IN_PROGRESS_TODOS -> Res.string.settings_plugin_in_progress_todos
        Plugin.WIDTH_PER_NOTE -> Res.string.settings_plugin_width_per_note
        Plugin.TABS -> Res.string.settings_plugin_tabs
    }

/** The text in the plugin's card that says what it does and how to use it. */
private val Plugin.explanationResource: StringResource
    get() = when (this) {
        Plugin.SMART_MATH -> Res.string.settings_plugin_smart_math_footnote
        Plugin.IN_PROGRESS_TODOS -> Res.string.settings_plugin_in_progress_todos_footnote
        Plugin.WIDTH_PER_NOTE -> Res.string.settings_plugin_width_per_note_footnote
        Plugin.TABS -> Res.string.settings_plugin_tabs_footnote
    }

/** What the reset dialog says the plugin's reset clears, or null when the plugin has nothing to reset. */
private val Plugin.resetMessageResource: StringResource?
    get() = when (this) {
        Plugin.IN_PROGRESS_TODOS -> Res.string.settings_plugin_in_progress_todos_reset_message
        Plugin.WIDTH_PER_NOTE -> Res.string.settings_plugin_width_per_note_reset_message
        Plugin.SMART_MATH, Plugin.TABS -> null
    }
