package com.emberr.presentation.shared.editor.blockViews

import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.editor.GlobalEditorState

fun Modifier.opensMenuOnRightClick(
    isEnabled: Boolean,
    letsTextHandleRightClick: () -> Boolean = { false },
    onRightClick: () -> Unit
): Modifier {
    if (!isDesktopPlatform || !isEnabled) return this
    return composed {
        val latestLetsTextHandleRightClick by rememberUpdatedState(letsTextHandleRightClick)
        val latestOnRightClick by rememberUpdatedState(onRightClick)
        pointerInput(Unit) {
            var isPointerInside = false
            try {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        when (event.type) {
                            PointerEventType.Enter -> if (!isPointerInside) {
                                isPointerInside = true
                                GlobalEditorState.rightClickMenusUnderPointer++
                            }
                            PointerEventType.Exit -> if (isPointerInside) {
                                isPointerInside = false
                                GlobalEditorState.rightClickMenusUnderPointer--
                            }
                            PointerEventType.Press -> if (event.buttons.isSecondaryPressed && !latestLetsTextHandleRightClick()) {
                                event.changes.forEach { it.consume() }
                                latestOnRightClick()
                            }
                        }
                    }
                }
            } finally {
                if (isPointerInside) GlobalEditorState.rightClickMenusUnderPointer--
            }
        }
    }
}
