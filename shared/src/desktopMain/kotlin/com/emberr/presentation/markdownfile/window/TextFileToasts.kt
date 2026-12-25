// Shows the app's short messages in a text file's window.
package com.emberr.presentation.markdownfile.window

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.emberr.presentation.desktop.DesktopToastBus
import com.emberr.presentation.desktop.DesktopToastHost

/** Shows only messages that come while this window is in front, so older ones and those of other windows stay out. */
@Composable
fun TextFileToasts(isWindowFocused: Boolean) {
    val toast by DesktopToastBus.currentToast.collectAsState()
    var lastSeenToast by remember { mutableStateOf(toast) }
    var isForThisWindow by remember { mutableStateOf(false) }
    // Decides once for each new message whether it belongs to this window.
    LaunchedEffect(toast) {
        if (toast == lastSeenToast) return@LaunchedEffect
        lastSeenToast = toast
        isForThisWindow = isWindowFocused
    }
    if (isForThisWindow) DesktopToastHost()
}
