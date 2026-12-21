// Tells a real mouse back button press apart from Linux sideways scrolling, which arrives as the same button.
package com.emberr.presentation.desktop

import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.isBackPressed
import com.emberr.presentation.shared.canvas.horizontalScrollArrivesAsBackAndForwardButtons

/** True for a mouse back button press, false for a Linux two-finger sideways swipe that arrives as the same button. */
internal val PointerEvent.isMouseBackButtonPress: Boolean
    get() = buttons.isBackPressed && !horizontalScrollArrivesAsBackAndForwardButtons
