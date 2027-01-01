// Knows whether the desktop Settings dialog is open and which of its pages it shows.
package com.emberr.presentation.desktop

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.emberr.presentation.settings.home.SettingsSubPage

/** Opens and closes the Settings dialog, and moves between its pages. */
@Stable
internal class DesktopSettingsDialogState {
    var isOpen by mutableStateOf(false)
        private set
    var subPage by mutableStateOf<SettingsSubPage?>(null)
        private set

    /** How often the dialog was opened, which tells one opening from the next. */
    var openCount by mutableIntStateOf(0)
        private set

    /** Steps back inside the open page, or null when the page has no step to go back to. */
    var goBackInsidePage: (() -> Unit)? = null

    private var wasOpenedOnSubPage = false

    /** Opens the dialog on its home page or on the given sub-page. */
    fun open(subPage: SettingsSubPage? = null) {
        showSubPage(subPage)
        wasOpenedOnSubPage = subPage != null
        if (!isOpen) openCount++
        isOpen = true
    }

    /** Switches to a sub-page, or to the home page when null. */
    fun showSubPage(subPage: SettingsSubPage?) {
        this.subPage = subPage
        wasOpenedOnSubPage = false
    }

    /** Hides the dialog. */
    fun close() {
        isOpen = false
    }

    /** Closes the dialog when it opened straight on the sub-page, and shows the home page otherwise. */
    fun leaveSubPage() {
        if (wasOpenedOnSubPage) close() else showSubPage(null)
    }

    /** Steps back inside the open sub-page, or to its parent. */
    fun goBackFromSubPage() {
        val openSubPage = subPage ?: return
        val goBackInside = goBackInsidePage
        if (goBackInside != null) {
            goBackInside()
            return
        }
        subPage = openSubPage.parentPage
    }

    /** Steps back one sub-page, or closes the dialog on its home page. */
    fun goBackOrClose() {
        if (subPage != null) goBackFromSubPage() else close()
    }
}
