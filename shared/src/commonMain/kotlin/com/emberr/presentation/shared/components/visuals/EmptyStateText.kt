// Shared colour for the centred message a screen shows when its list has nothing in it.
package com.emberr.presentation.shared.components.visuals

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private const val EMPTY_STATE_TEXT_ALPHA = 0.6f

/** Muted text colour for empty-list messages, such as the inbox and overview screens. */
val EmptyStateTextColor: Color
    @Composable get() = MaterialTheme.colorScheme.onSurface.copy(alpha = EMPTY_STATE_TEXT_ALPHA)
