package com.emberr.presentation.shared.editor.move

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type

enum class BlockMoveDirection { Up, Down }

fun blockMoveDirectionForShortcut(event: KeyEvent): BlockMoveDirection? {
    val isCommandPressed = event.isCtrlPressed || event.isMetaPressed
    if (event.type != KeyEventType.KeyDown || !isCommandPressed || !event.isShiftPressed || event.isAltPressed) return null
    return when (event.key) {
        Key.DirectionUp -> BlockMoveDirection.Up
        Key.DirectionDown -> BlockMoveDirection.Down
        else -> null
    }
}
