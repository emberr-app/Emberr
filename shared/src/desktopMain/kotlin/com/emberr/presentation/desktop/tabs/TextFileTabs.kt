// Opens text files from the computer in tabs, and saves and closes them when their tab goes away.
package com.emberr.presentation.desktop.tabs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import com.emberr.presentation.desktop.DesktopNavigationState
import com.emberr.presentation.desktop.DetailPane
import com.emberr.presentation.markdownfile.page.OpenTextFiles
import kotlinx.coroutines.flow.first

/** Keeps the open text files and the tabs in step. */
@Composable
internal fun ConnectTextFilesToTabs(
    openTextFiles: OpenTextFiles,
    navigation: DesktopNavigationState,
    closeScreensOnTop: () -> Unit
) {
    val latestCloseScreensOnTop by rememberUpdatedState(closeScreensOnTop)
    // Shows each requested file in its tab, once the tabs of this space are loaded.
    LaunchedEffect(openTextFiles, navigation) {
        openTextFiles.requestedPaths.collect { path ->
            snapshotFlow { navigation.areTabsReady }.first { isReady -> isReady }
            latestCloseScreensOnTop()
            navigation.openPane(DetailPane.TextFile(path))
        }
    }

    // Saves and closes the files whose tab was closed or belongs to a space that was left.
    LaunchedEffect(navigation.textFilePathsInTabs, navigation.areTabsReady) {
        if (!navigation.areTabsReady) return@LaunchedEffect
        openTextFiles.closeFilesWithoutTab { path -> path in navigation.textFilePathsInTabs }
    }
}
