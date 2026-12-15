package com.emberr.presentation.shared.components.input

import androidx.compose.runtime.Composable

/**
 * Intercepts platform-specific back navigation events (like hardware buttons or back gestures).
 */
@Composable
expect fun KmpBackHandler(
    enabled: Boolean = true,
    onBack: () -> Unit
)