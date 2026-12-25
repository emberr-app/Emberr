// The setting that makes .md files open in Emberr.
package com.emberr.presentation.settings.editor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalWindowInfo
import com.emberr.domain.textfile.defaultMarkdownAppOrNull
import com.emberr.domain.util.system.showNativeToast
import com.emberr.presentation.settings.components.SettingsActionRow
import com.emberr.presentation.settings.components.SettingsGroup
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.settings_open_markdown_files
import emberr.shared.generated.resources.settings_open_markdown_files_default
import emberr.shared.generated.resources.settings_open_markdown_files_failed
import emberr.shared.generated.resources.settings_open_markdown_files_windows_footnote
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

/** Shows whether .md files open in Emberr and lets the user choose it; hidden where Emberr can't be the default. */
@Composable
internal fun DefaultMarkdownAppSettingsGroup() {
    val defaultMarkdownApp = remember { defaultMarkdownAppOrNull() } ?: return
    val coroutineScope = rememberCoroutineScope()
    val isWindowFocused = LocalWindowInfo.current.isWindowFocused
    var isEmberrDefault by remember { mutableStateOf(false) }

    // Checks the default app each time the window gets focus, such as after a visit to the system's settings.
    LaunchedEffect(isWindowFocused) {
        if (isWindowFocused) isEmberrDefault = defaultMarkdownApp.isEmberr()
    }

    SettingsGroup(
        title = null,
        footnote = if (defaultMarkdownApp.isPickedInSystemSettings) {
            stringResource(Res.string.settings_open_markdown_files_windows_footnote)
        } else {
            null
        }
    ) {
        SettingsActionRow(
            title = stringResource(Res.string.settings_open_markdown_files),
            trailingLabel = if (isEmberrDefault) stringResource(Res.string.settings_open_markdown_files_default) else null,
            onClick = {
                // Asks the system to open .md files in Emberr, and shows a message when it can't.
                coroutineScope.launch {
                    val wasAccepted = defaultMarkdownApp.chooseEmberr()
                    if (!wasAccepted) showNativeToast(getString(Res.string.settings_open_markdown_files_failed))
                    isEmberrDefault = defaultMarkdownApp.isEmberr()
                }
            }
        )
    }
}
