package com.emberr.presentation.shared.canvas

import androidx.compose.ui.input.pointer.PointerIcon

/** Returns the platform mouse cursor icon to show when hovering a resize edge or corner of a canvas box. */
expect fun canvasResizePointerIcon(edges: CanvasResizeEdges): PointerIcon

expect val horizontalScrollArrivesAsBackAndForwardButtons: Boolean
