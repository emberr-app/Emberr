package com.emberr.presentation.shared.editor.formatting

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type

fun formatForShortcut(event: KeyEvent): String? {
    val isCommandPressed = event.isCtrlPressed || event.isMetaPressed
    if (event.type != KeyEventType.KeyDown || !isCommandPressed || event.isAltPressed) return null
    return when (event.key) {
        Key.B -> "bold".takeUnless { event.isShiftPressed }
        Key.I -> "italic".takeUnless { event.isShiftPressed }
        Key.U -> "underline".takeUnless { event.isShiftPressed }
        Key.S -> "strike".takeIf { event.isShiftPressed }
        Key.H -> "highlight".takeIf { event.isShiftPressed }
        else -> null
    }
}

fun shortcutHintForFormat(format: String): String? = when (format) {
    "bold" -> "Ctrl+B"
    "italic" -> "Ctrl+I"
    "underline" -> "Ctrl+U"
    "strike" -> "Ctrl+Shift+S"
    "highlight" -> "Ctrl+Shift+H"
    else -> null
}
