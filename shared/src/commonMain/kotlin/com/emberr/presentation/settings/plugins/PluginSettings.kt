// The Plugins settings page: one card per optional feature with its switch and a reset, each with a line explaining it.
package com.emberr.presentation.settings.plugins

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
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
import com.emberr.presentation.settings.components.SettingsActionRow
import com.emberr.presentation.settings.components.SettingsDivider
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
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val ResetDialogMessageAlpha = 0.75f

/** Shows a card for every plugin with its on or off switch and a reset, with its explanation under the card. */
@Composable
internal fun PluginSettingsSection(
    enabledPlugins: Set<Plugin>,
    onPluginEnabledChange: (Plugin, Boolean) -> Unit,
    onResetPlugin: (Plugin) -> Unit
) {
    var pluginToReset by remember { mutableStateOf<Plugin?>(null) }

    for (plugin in Plugin.entries) {
        SettingsGroup(
            title = null,
            footnote = stringResource(plugin.footnoteResource)
        ) {
            SettingsToggleRow(
                title = stringResource(plugin.titleResource),
                isChecked = plugin in enabledPlugins,
                onCheckedChange = { isEnabled -> onPluginEnabledChange(plugin, isEnabled) }
            )
            SettingsDivider()
            SettingsActionRow(
                title = stringResource(Res.string.settings_plugin_reset),
                isDestructive = true,
                onClick = { pluginToReset = plugin }
            )
        }
    }

    val shownPluginToReset = pluginToReset
    if (shownPluginToReset != null) {
        ResetPluginDialog(
            plugin = shownPluginToReset,
            onDismiss = { pluginToReset = null },
            onReset = {
                pluginToReset = null
                onResetPlugin(shownPluginToReset)
            }
        )
    }
}

/** Asks before clearing what the plugin saved, saying what goes away on every device. */
@Composable
private fun ResetPluginDialog(plugin: Plugin, onDismiss: () -> Unit, onReset: () -> Unit) {
    EmberrAlertDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.settings_plugin_reset_dialog_title, stringResource(plugin.titleResource))
    ) {
        Text(
            text = stringResource(plugin.resetMessageResource),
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
        Plugin.IN_PROGRESS_TODOS -> Res.string.settings_plugin_in_progress_todos
    }

/** The line under the plugin's switch that says what it does and how to use it. */
private val Plugin.footnoteResource: StringResource
    get() = when (this) {
        Plugin.IN_PROGRESS_TODOS -> Res.string.settings_plugin_in_progress_todos_footnote
    }

/** What the reset dialog says the plugin's reset clears. */
private val Plugin.resetMessageResource: StringResource
    get() = when (this) {
        Plugin.IN_PROGRESS_TODOS -> Res.string.settings_plugin_in_progress_todos_reset_message
    }
