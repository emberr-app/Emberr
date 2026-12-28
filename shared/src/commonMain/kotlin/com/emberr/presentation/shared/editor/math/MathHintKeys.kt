// The keyboard keys that accept or hide a math answer.
package com.emberr.presentation.shared.editor.math

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type

/** Accepts the shown answer on Tab or hides it on Escape, and says whether the key was used. */
internal fun handleMathHintKey(event: KeyEvent, onAccept: () -> Unit, onDismiss: () -> Unit): Boolean {
    val hasModifier = event.isShiftPressed || event.isCtrlPressed || event.isMetaPressed
    if (event.type != KeyEventType.KeyDown || hasModifier) return false
    when (event.key) {
        Key.Tab -> onAccept()
        Key.Escape -> onDismiss()
        else -> return false
    }
    return true
}
