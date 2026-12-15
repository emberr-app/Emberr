package com.emberr.presentation.shared.components.drag

import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange

internal suspend fun AwaitPointerEventScope.waitForReleaseOrMove(
    down: PointerInputChange,
    pass: PointerEventPass = PointerEventPass.Main
) {
    while (true) {
        val change = awaitPointerEvent(pass).changes.firstOrNull { it.id == down.id } ?: return
        if (!change.pressed || change.isConsumed) return
        if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) return
    }
}
