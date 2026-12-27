// Knows whether the desktop Settings dialog is open and which of its pages it shows.
package com.emberr.presentation.desktop

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.emberr.domain.util.system.isDebugBuild
import com.emberr.presentation.settings.home.SettingsSubPage

/** Opens and closes the Settings dialog, and moves between its pages. */
@Stable
internal class DesktopSettingsDialogState {
    var isOpen by mutableStateOf(false)
        private set
    var subPage by mutableStateOf<SettingsSubPage?>(null)
        private set

    /** Opens the dialog on its home page or on the given sub-page. */
    fun open(subPage: SettingsSubPage? = null) {
        showSubPage(subPage)
        isOpen = true
    }

    /** Switches to a sub-page, or to the home page when null; Emberr Cloud only exists in debug builds. */
    fun showSubPage(subPage: SettingsSubPage?) {
        val isHiddenCloudPage = subPage == SettingsSubPage.EMBERR_CLOUD && !isDebugBuild
        this.subPage = if (isHiddenCloudPage) null else subPage
    }

    /** Hides the dialog. */
    fun close() {
        isOpen = false
    }

    /** Steps back to the parent of the open sub-page. */
    fun goBackFromSubPage() {
        val openSubPage = subPage ?: return
        subPage = openSubPage.parentPage
    }

    /** Steps back one sub-page, or closes the dialog on its home page. */
    fun goBackOrClose() {
        if (subPage != null) goBackFromSubPage() else close()
    }
}
