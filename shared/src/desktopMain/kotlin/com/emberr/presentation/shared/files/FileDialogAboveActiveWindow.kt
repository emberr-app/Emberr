// Makes the system file dialog that the desktop file pickers open.
package com.emberr.presentation.shared.files

import java.awt.Dialog
import java.awt.FileDialog
import java.awt.Frame
import java.awt.KeyboardFocusManager

/** Returns a dialog for opening files that stays above the window in use. */
internal fun fileDialogAboveActiveWindow(title: String): FileDialog =
    when (val activeWindow = KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow) {
        is Dialog -> FileDialog(activeWindow, title, FileDialog.LOAD)
        is Frame -> FileDialog(activeWindow, title, FileDialog.LOAD)
        else -> FileDialog(null as Frame?, title, FileDialog.LOAD)
    }
