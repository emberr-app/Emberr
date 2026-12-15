package com.emberr.presentation.shared.components.input

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable

@Composable
actual fun KmpBackHandler(
    enabled: Boolean,
    onBack: () -> Unit
) {
    BackHandler(enabled = enabled, onBack = onBack)
}