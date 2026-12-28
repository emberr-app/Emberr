// Tells full-window content how much space the window buttons cover at the top.
package com.emberr.presentation.shared.components.layout

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.dp

/** The height of the window buttons that stay on top of the content; zero when they sit in a title bar of their own. */
val LocalWindowButtonsHeight = compositionLocalOf { 0.dp }
